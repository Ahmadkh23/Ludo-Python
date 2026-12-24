# EduLudo – Educational Ludo for Software Engineering Students

EduLudo is classic Ludo combined with multiple-choice questions from the course material
(Agile, Scrum, MVC, Design Patterns, QA, software design, version control).
It is written in **Java 17+ with Swing** and needs **no internet**. Since Iteration 3 the questions are kept in an
**SQLite database**; the driver (`lib/sqlite-jdbc-3.55.0.0.jar`) is packed into `EduLudo.jar`. The other files in
`lib/` (JUnit 5 and JaCoCo) are test tools used by the build.

| Document | What it covers |
|---|---|
| [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) | Every requirement of the assignment, where it is implemented, and the test that checks it |
| [docs/ALL_RULES_AND_FEATURES.md](docs/ALL_RULES_AND_FEATURES.md) | One simple list: every rule, requirement and bonus, and how it was checked |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | MVC layers, design patterns, class diagram, turn flow |
| [SECURITY.md](SECURITY.md) | How the question manager and the answers are protected, and why |
| [docs/TEAM_PLAN.md](docs/TEAM_PLAN.md) | Work split for 4 members, sprint plan, GitHub workflow |
| [docs/TASK_TRACEABILITY.md](docs/TASK_TRACEABILITY.md) | Iteration 1 and 2 tasks, owners, reviewers and evidence |
| [docs/iteration3/](docs/iteration3) | Iteration 3 report, tests document, Scrum report and the scripts that build them |
| [docs/start-page/](docs/start-page) | How the 3D pictures and films of the game were made |
| [Visual asset credits](src/main/resources/com/eduludo/assets/ASSET_CREDITS.txt) | CC0 sources for the tabletop texture and board-game icons |

---

## Run the game

**Option 1: Windows, no Java needed.** Run `build.bat exe` once, then copy the whole `dist\EduLudo` folder to any
Windows PC and double-click `EduLudo.exe`. Java is bundled inside the folder.

**Option 2: any PC with Java 17 or newer (Windows, macOS, Linux).**

```bash
java -jar dist/EduLudo.jar
```

On Windows you can also double-click `EduLudo.jar`, or run `run.bat`.

> Check your Java version with `java -version`. It must be 17 or higher.

## Build from source

You only need a JDK 17+ (it includes `javac`, `jar` and `jpackage`). No Maven or Gradle download is required.

| Command | Result |
|---|---|
| `build.bat` (Windows) / `./build.sh` (macOS, Linux, Git Bash) | compiles, runs **all JUnit 5 tests** and the Swing interaction checks with **JaCoCo coverage**, creates `dist/EduLudo.jar` |
| `build.bat exe` | the above + `dist/EduLudo/EduLudo.exe` with a bundled Java runtime |
| `verify-ui.bat` / `./verify-ui.sh` | only the Swing interaction checks (Iteration 1 and 2), screens saved to `test-results/ui` |

The build stops and **no JAR is produced if any test fails**, so a broken version can't be submitted by mistake.
After a build, the coverage report is in `build/coverage/index.html` and its summary in `build/coverage/summary.txt`.

| Test tool | Version | File |
|---|---|---|
| JUnit 5 (Jupiter + Platform console launcher) | 5.11.4 / 1.11.4 | `lib/junit-platform-console-standalone-1.11.4.jar` |
| JaCoCo (coverage agent + command line) | 0.8.12 | `lib/org.jacoco.agent-0.8.12-runtime.jar`, `lib/org.jacoco.cli-0.8.12-nodeps.jar` |

## How to play (short)

1. **New game** → choose 2–4 players, a level (Easy / Medium / Hard), a name and a unique colour for each player.
   A seat can optionally be played by the computer.
2. On your turn press **Roll dice**, then click one of your highlighted pieces.
3. A piece leaves the castle only with a **6**. A 6 gives another roll; the third 6 in a row is cancelled.
4. Land on a single opponent piece on an unprotected square to send it home. Two of your pieces on one square
   form a **Double Block** that nobody can pass.
5. **?** squares ask a course question (+1/+2/+3 for a right answer, −1/−2/−3 for a wrong one).
   **Gift** squares are surprises. **Arrows** in your colour lead you to the next inner track.
6. The game ends when all players but one have finished. The ranking, the time and the level are saved to the
   **Game history**.
7. **Quit game** offers **Save and quit** (between turns). **Resume saved game** on the main menu continues it
   exactly where it stopped: same board, same pieces, same player to roll, and the timer goes on.
8. **Statistics** shows wins, win rate and average place per player, a summary per level and per month,
   and a chart of the wins, for all levels or one level.

The full rules are in the game under **How to play**.

On the board, Surprise squares show a gift. Every piece has a small badge with its colour letter
and number (for example R1, G3), so the colours are never the only cue; stacked pieces are shown with offset positions.

**Bonus features**

- **Why?** After every answered question the game explains the correct answer (all 76 built-in questions; a question
  that was changed or added in the Question manager has no explanation).
- **50:50** Every person may remove two wrong answers from one question per game. Can be switched off on the Setup screen.
- **Question timer** 30, 60 or 90 seconds, chosen on the Setup screen. The default is no time limit, as in the course
  rules. If the time runs out, the selected answer is submitted; with nothing selected the question counts as wrong.
- **Learning report** (main menu) Correct answers per person and course topic, and what to practise next. Only answers
  of people are kept, not those of computer players.
- **Sounds** for dice, captures, questions, answers and the win. The speaker button or **Ctrl+M** switches all sound off.
- **Start page** The Team Python mascot comes in, passes behind the letters and looks over them; a click or a key skips
  this. All buttons of the main menu are on the page, for day and night (`docs/start-page/README.md`).
- **3D board with snakes** The pieces are little snakes that glide over the squares. The big python beside the board
  changes its place, welcomes the players and comments on the game. Setup, questions and results show the same world.
- **Voices** Every team has its own natural voice for all lines of its snakes, and the big python has one too (`docs/voices/make_voices.py`).
- **Results screen** with a podium and confetti.

**Profiles** (on the Setup screen) keep a player name with a preferred colour. Typing a profile's name on the Setup
screen gives that seat the profile's colour, if no other seat uses it. Deleting a profile asks first and never
changes the game history.

## Question manager (admin)

The **Question manager** shows the answers, so it is protected by an admin password.
The **first time** it is opened, the admin creates the password (8 to 64 characters).
After that it asks for the password. 5 wrong attempts lock the login for 60 seconds. After 5 minutes without
activity the manager closes itself and the password is needed again. See [SECURITY.md](SECURITY.md).
Every add, edit and delete can be taken back with **Undo** (Ctrl+Z) and carried out again with **Redo** (Ctrl+Y)
while the admin is logged in.

## Where the data is saved

All data is saved in `<your home folder>/.eduludo/` (always writable, also when the game is installed in Program Files):

| File | Content |
|---|---|
| `eduludo.db` | question database (SQLite): table `questions`, answer keys encrypted with AES-GCM, created from the 76 built-in questions on first start. An Iteration 2 `questions.dat` is moved in. |
| `history.csv` | finished games in the course CSV format (opens in Excel). Started from the lecturer's CSV on first run. Written through a temporary file. |
| `history_pending.csv` | results that could not be written to the history yet; written automatically later |
| `profiles.db` | player profiles (SQLite): name and preferred colour |
| `learning.db` | answers for the learning report (SQLite): player name, topic, level, correct or not, time |
| `admin.properties` | salted PBKDF2 hash of the admin password (never the password itself) |
| `saves/save-<time>.json` | one file per saved game ("Save and quit"); "Resume saved game" lists them newest first |
| `error.log` | written only if an unexpected error happens |

To use another folder: `java -Deduludo.data=C:\some\folder -jar EduLudo.jar`.

## Project structure

```
src/main/java/com/eduludo/
  App.java              entry point – wires everything together
  Model/                game rules (Model): Game, Board, BoardFactory, Piece, Player, Surprise, dice/, ai/
  Model/GameSnapshot    a saved game (Memento)
  Controller/           AppController, GameController, AdminController (Controller)
  View/                 Swing screens and dialogs (View), incl. StatisticsPanel + ReportTableAdapter (Adapter)
  service/              QuestionService – the only gateway to the question bank
  service/              LearningService (learning report), ExplanationBook (why an answer is correct)
  service/stats/        StatisticsService and the reports (Template Method)
  service/command/      add / edit / delete commands with undo and redo (Command)
  security/             AuthService, PasswordHasher, CryptoBox, AdminSession
  persistence/          repositories (DAO): SQLite questions, CSV history (+ pending results), saved games (JSON)
src/main/resources/     the 76 default questions + the lecturer's history CSV
src/test/java/          395 JUnit 5 tests + Iteration1Check / Iteration2Check (Swing interaction checks) + DialogDisplayCheck / BonusCheck / BonusPlayCheck (real windows)
lib/                    sqlite-jdbc (packed into the JAR); JUnit 5 and JaCoCo (test tools only)
```

## Credits

Written by the team for the course project. The game uses no third-party code or libraries; the snakes, the
boards and the films are our own 3D scenes (sources in `docs/start-page`). The tests use JUnit 5 and the coverage
report uses JaCoCo (both Eclipse Public License 2.0).

---

## הוראות הרצה (עברית)

- **הרצה ללא התקנת Java (Windows):** להריץ פעם אחת `build.bat exe`, להעתיק את כל התיקייה `dist\EduLudo`
  ולהפעיל את `EduLudo.exe`.
- **הרצה עם Java 17 ומעלה:** `java -jar dist/EduLudo.jar` (או לחיצה כפולה על הקובץ).
- **בנייה מהקוד:** `build.bat` – מקמפל, מריץ את כל בדיקות ה-JUnit 5 ובדיקות הממשק עם מדידת כיסוי (JaCoCo), ויוצר את קובץ ה-JAR.
  אם בדיקה נכשלת, קובץ ההרצה לא נוצר.
- **אשף ניהול השאלות** מוגן בסיסמת מנהל שנוצרת בכניסה הראשונה. נימוק בחירת האבטחה: [SECURITY.md](SECURITY.md).
