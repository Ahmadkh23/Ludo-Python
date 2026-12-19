# Security design – Question manager and question data

The assignment says the question management wizard is for system admins and exposes the answer bank,
so it must be protected from regular players. The team has to choose how, justify the choice, and implement it in code.
This document is that justification.

## 1. Threat model

| Who | What they might try | Protection |
|---|---|---|
| A player at the same computer | Open the question manager to see the answers | Admin password (§2) |
| A player at the same computer | Open the question database (`eduludo.db`) with an SQLite tool to read the answers or change them | Encrypted answer key + seal over the bank (§3) |
| A player at the same computer | Guess the admin password | Lockout after 5 wrong attempts (§2) |
| Admin walks away from the screen | Someone else uses the open wizard | Session expiry, Log out clears the screen (§2) |
| A bug or a shortcut in the UI | Reach admin functions without logging in | The check is in the service layer, not only in the UI (§4) |

**Out of scope:** someone with the source code and a debugger, or an administrator of the operating system.
A desktop application cannot protect data from the owner of the machine; that would need a server.
This is stated honestly here rather than claiming more than the design gives.

## 2. Admin authentication – `security/AuthService.java`

- **No default password.** On the first visit to the question manager the admin *creates* the password, so no
  shared password like `admin/admin` exists that every student knows.
- **Password rules:** 8 to 64 characters, as SRS FR-10.2 requires (`AuthService.validateNewPassword`).
- **Storage:** only a **salted PBKDF2-HMAC-SHA256 hash** (120,000 iterations, random 16-byte salt) is saved in
  `admin.properties`. The plain password is never written to disk (`PasswordHasher`). Password arrays are
  cleared from memory after use.
- **Constant-time comparison** (`MessageDigest.isEqual`) so the check does not leak timing information.
- **Brute-force protection:** 5 wrong passwords lock the login for 60 seconds. The count of wrong attempts and the
  lockout time are stored in `admin.properties`, so closing and restarting the game does not give new attempts.
- **Password bound to the question bank:** when the password is created, a random admin id is stored in
  `admin.properties` and, encrypted, in table `bank_meta` of `eduludo.db` (`security/BankOwner`). If `admin.properties`
  is deleted, a new password cannot simply be created for the existing bank: the game first asks to reset the bank to
  the 76 built-in questions (the old file is kept as `eduludo.db.before-reset-<time>`). A password file that belongs to a
  different bank is refused at login. Setups from before this change are linked at their first successful login.
- **Sessions:** a successful login returns an `AdminSession` with a random 192-bit token. The session ends after
  **5 minutes without activity** (SRS FR-10.3) and, as an extra safety limit, 15 minutes after the login. The
  question manager checks every 10 seconds and closes itself when the session has ended, so the answers leave the
  screen without a click (`AdminController.checkIdle`). *Log out* does the same at once.
- **Changing the password** requires a valid session *and* the current password.

**Why a password and not, for example, a hidden key combination or a command-line flag?**
A hidden shortcut is "security through obscurity": once one student finds it, everybody knows it.
A personal password that each admin sets, stored as a salted slow hash, is the standard, testable solution
and needs no extra infrastructure.

## 3. Protecting the question database – `security/CryptoBox.java`, `persistence/SqliteQuestionRepository.java`

- Since Iteration 3 the questions are in the SQLite database `eduludo.db` (table `questions`). The question text and
  the four answers are readable, but the **correct answer of every row is stored encrypted** with **AES-256-GCM**
  (column `answer_key`, random IV per value), so an SQLite tool does not show which answer is right.
- GCM is **authenticated encryption**, and table `bank_meta` keeps an encrypted **seal** over the list of question
  ids. A changed answer key, a changed question or an added or removed row is detected at start-up: the game says the
  bank was changed outside the game and offers to restore the built-in questions (the changed file is kept as
  `eduludo.db.damaged-<time>`) instead of using manipulated data.
- Every admin change is written in **one transaction** (rolled back on an error), so a crash can't leave a half-written bank.
- The Iteration 2 file `questions.dat` (fully encrypted) is moved into the database on the first start.
- The built-in questions that fill a new database are in `questions-default.json` inside the JAR. Anyone who opens
  the JAR as a ZIP file can read them; they are the same for every installation and are the course's practice
  questions. Questions the admin adds or changes exist only in the database, with an encrypted answer key.

**Limitation (honest):** the encryption key is derived from a value inside the application, because the game must
read questions during play without asking for the admin password. This stops casual reading and editing, which
is the realistic risk in a classroom. It does not stop someone who reverse-engineers the program. The real fix for
that is a server, which is outside the scope of this offline desktop project.

## 4. Enforcement in the logic layer – `service/QuestionService.java`

The UI hides the wizard, but the **service** is what enforces the rule:

| Operation | Who may call it |
|---|---|
| `draw(level)` – one random question during play | the game (players) |
| `countByLevel()` – numbers only, no answers | the start screen |
| `listAll`, `add`, `update`, `delete` | only with a valid `AdminSession` (`auth.requireValid(session)` on every call) |

The game engine only sees the narrow `QuestionProvider` interface (`draw`), never the full bank.
An `AdminSession` can only be created by `AuthService` (package-private constructor).
Even if a future screen forgot to ask for the password, the service would refuse the operation.

## 5. Data integrity rules

- The bank must keep **at least 30 questions** and **at least 10 questions per level** (SRS FR-10.5); the service
  refuses changes that would break this (`QuestionService.delete/update`).
- Every question must have a topic, a text of 1–1,000 characters, exactly 4 **different** answers of 1–300 characters
  and one correct answer (`Question` record, `QuestionService.add/update`, SRS FR-10.4).

## 6. Tests

`src/test/java/com/eduludo/security/SecurityTest.java` and `service/QuestionServiceTest.java` check:
the hash-only storage, right and wrong passwords, weak-password rejection, one-time setup, the lockout and its
expiry, session expiry, password change, encryption round-trip (including Hebrew text), tamper detection, a wrong key,
and that every admin operation is refused without a valid session. `security/AdminBindingTest.java` checks the
binding to the bank, the refused re-creation after a deleted password file and that the lockout survives a restart;
`Controller/AdminControllerTest.java` checks the same through the question manager.

