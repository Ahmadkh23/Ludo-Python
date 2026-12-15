# SRS and SDP check per iteration (14/12/2026)

Every requirement of `SRS_python_v2.1.pdf` and every iteration goal of `SDP_python.pdf` (section 5.2.1) checked
against the code on branch `feature/iteration2-review-fixes`.
✅ done · ⚠️ done differently from the SRS wording · ❌ not done.

## Iteration 1 (2–22 Nov): menu, setup, board, dice, legal moves, first turn rules — ✅ delivered

| SRS | Requirement | Status | Where / note |
|---|---|---|---|
| FR-1.1 | 2–4 players, human or computer | ⚠️ | 2–4 enforced (`Game.Builder`); **"at least one human" is not checked** |
| FR-1.2 | Name 1–20 chars, no commas/quotes/line breaks, unique ignoring case | ⚠️ | All enforced; **computer seats are not auto-named "Computer-&lt;Colour&gt;"** |
| FR-1.3 | Different colours | ✅ | profile default colour belongs to FR-12.1 (Iteration 3) |
| FR-1.4 | Easy/Medium/Hard, default Easy, fixed in game | ✅ | `SetupPanel` |
| FR-1.6 | First player chosen at random, then clockwise | ⚠️ | **Red always starts** (team decision in REQUIREMENTS.md "Turn order") |
| FR-1.7 | Start disabled while a field is invalid | ⚠️ | Start stays enabled; pressing it shows the error and does not start |
| FR-2.1–2.3 | Rings, counts, dice, random special squares, own arrows | ✅ | `BoardFactory`, BoardFactoryTest, BoardInvariantTest |
| FR-2.4 | Board checked before it opens | ✅ | `BoardFactory` checks, BoardInvariantTest |
| FR-3.1–3.5 | Dice, D×(N−1), leave castle with 6, exact finish, extra roll / third 6 | ✅ | GameRulesTest |
| FR-3.6 | "No legal move" shown ≥ 1.5 s | ✅ | `GamePanel` "No legal move - passing" |
| FR-3.7 | Current player shown; Roll only for the current human | ✅ | Iteration1CasesTest case 7 |
| FR-4.1–4.5 | Highlight legal tokens, capture, Double Block, stop before block, entering | ✅ | GameRulesTest, ReviewRegressionTest |
| FR-4.6 | Animated moves, effects finish before next roll | ✅ | `BoardCanvas` (60 fps), `GameController.next` waits for the animation |
| NFR-03/09/10 | MVC, reproducible build, verifiable | ✅ | `build.bat`, 227 JUnit tests |

## Iteration 2 (23 Nov–13 Dec): full rules, questions, surprises, save/resume, history CSV, JUnit ≥ 80 % — ✅ delivered, with gaps

| SRS | Requirement | Status | Where / note |
|---|---|---|---|
| FR-5.1 | ≥ 30 questions, ≥ 10 per level, 4 answers, 1 correct | ✅ | 42 questions: 13 easy, 15 medium, 14 hard |
| FR-5.2 | Random question of the square's level | ✅ | `QuestionService.draw` (no repeat until all used) |
| FR-5.3 | One answer required, dialog cannot be closed, shows the result | ✅ | `QuestionDialog` (DO_NOTHING_ON_CLOSE) |
| FR-5.4–5.6 | ±1/2/3 not multiplied, capture first, never behind the # | ✅ | GameRulesTest |
| FR-5.7 | Chained effects; **same square at most once per roll** | ⚠️ | Chains work; the "once per roll" loop guard is not coded (games always end: GameInvariantTest) |
| FR-6.1–6.4, 6.6 | Surprise odds and effects | ✅ | GameRulesTest, SquareAndCellTest |
| FR-6.3 | Computer pushes back the opponent **closest to home** | ✅ | `ComputerPlayer.chooseOpponentPiece` (furthest ahead) |
| FR-6.5 | Miss the next turn; **several misses accumulate** | ⚠️ | A miss is a yes/no flag, so two misses count as one |
| FR-8.1–8.4 | Places, end condition, results screen, play time only | ✅ | GameRulesTest, GameSnapshotTest |
| FR-8.5 | History newest first, **filter by level and player name** | ⚠️ | Level filter only, no name filter |
| FR-9.1–9.3 | One record per finished game, exact header, next gameID | ✅ | PersistenceTest, CsvHistoryBranchTest |
| FR-9.4–9.5 | Write failure → Retry / keep in `history_pending.csv` | ❌ | An error is shown; the record is not kept for later |
| FR-11.1–11.2 | Save only while waiting for a roll; exact resume | ✅ | GameSnapshotTest |
| FR-11.3 | **At least 10 saves**, newest first, delete with confirmation | ⚠️ | One save slot; a damaged save is reported and kept or deleted on request |
| FR-11.4 | Save deleted when the resumed game is recorded | ✅ | AppControllerTest |
| NFR-06 | Every write via a temporary file | ⚠️ | Saves and question bank yes; `history.csv` is appended in place |
| NFR-10 | Rule logic ≥ 80 % line coverage | ✅ | 95.6 % lines, 91.8 % branches |

## Iteration 3 (14 Dec–10 Jan): what is left

| SRS / SDP | Requirement | Status | Note |
|---|---|---|---|
| FR-7.1 | Computer plays its turn alone, 0.5–1.5 s pause | ✅ | Already done (bonus in Iteration 1) |
| FR-1.5, FR-7.2–7.5, FR-5.8 | **AI level Easy/Medium/Hard** (random / priority list / scores), 50/70/90 % correct answers, Hard wins ≥ 60 % of 200 games | ❌ | One AI strategy only; answer accuracy depends on the question level, not on an AI level |
| FR-10.1, 10.3 | Admin login, 5 wrong → 60 s lock | ✅ | SecurityTest |
| FR-10.2 | Password 8–64 characters | ⚠️ | Minimum 8 checked, maximum 64 not |
| FR-10.3 | Session ends after **5 min without activity** | ⚠️ | Session lasts 15 min from login |
| FR-10.4 | Text 1–1,000 chars, answers 1–300 and all different | ⚠️ | Answers checked; length limits not |
| FR-10.5 | Refuse leaving < 30 questions **or < 10 at a level** | ⚠️ | 30 total checked; per level only "at least 1" |
| FR-10.6 | List with search, filter by level **and topic** | ⚠️ | Search and level filter; no topic filter |
| FR-12.1 | **Player profiles** (name, preferred colour) | ❌ | Not done |
| FR-12.2 | Statistics per name: games, wins, win rate, average place | ✅ | Already done in Iteration 2 |
| SDP | Strategy, Observer, Factory patterns documented | ✅ | Already in the code since Iteration 1 (ARCHITECTURE.md) |
| SDP | User manual, release notes, tagged GitHub release | ❌ | README and How to play exist; no manual or release notes yet |
| NFR-01–04 | Timing and memory measured 10× | ❌ | Not measured (board frame time only) |
| NFR-05 | 50 complete games without a crash | ✅ | computerOnlyGamesAlwaysFinishOnEveryLevel, GameInvariantTest |
| NFR-07 | 5 first-time users start a game in 2 min | ❌ | User test not done |
| NFR-08 | Colour letters R/G/Y/B and level letters E/M/H on the board | ❌ | Colours and "?" only |
| NFR-11 / SDP 7.2 | Runs on two computers (Windows 10 and 11) | ⚠️ | Iteration 1 done (macOS); Iteration 2 still to do |

## Note on the SDP

The SDP's story list uses its own FR numbers, which do not match the SRS v2.1 numbers (for example SDP "FR-1.x =
main menu", SRS FR-1.1 = number of players; SDP "FR-7.x" is used for both questions and computer players).
The tables above use the SRS numbers.
