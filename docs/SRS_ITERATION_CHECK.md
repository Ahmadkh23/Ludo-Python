# SRS and SDP check per iteration (updated 15/12/2026 for Iteration 3)

Every requirement of `SRS_python_v2.1.pdf` and every iteration goal of `SDP_python.pdf` (section 5.2.1) checked
against the code. Iteration 1 and 2 rows were checked on 14/12/2026 (branch `feature/iteration2-review-fixes`) and
updated on 15/12/2026 where Iteration 3 (branch `feature/iteration3`) closed a gap.
✅ done · ⚠️ done differently from the SRS wording · ❌ not done.

## Iteration 1 (2–22 Nov): menu, setup, board, dice, legal moves, first turn rules — ✅ delivered

| SRS | Requirement | Status | Where / note |
|---|---|---|---|
| FR-1.1 | 2–4 players, human or computer | ✅ | 2–4 enforced (`Game.Builder`); at least one person: Start stays disabled (Iteration 3, Iteration3ViewTest) |
| FR-1.2 | Name 1–20 chars, no commas/quotes/line breaks, unique ignoring case | ✅ | All enforced; computer seats are named "Computer-&lt;Colour&gt;" and cannot be renamed (Iteration 3, Iteration3ViewTest) |
| FR-1.3 | Different colours | ✅ | profile default colour belongs to FR-12.1 (Iteration 3) |
| FR-1.4 | Easy/Medium/Hard, default Easy, fixed in game | ✅ | `SetupPanel` |
| FR-1.6 | First player chosen at random, then clockwise | ✅ | `Game.Builder.randomFirstPlayer` (Iteration 3, Iteration3RulesTest: every seat can start) |
| FR-1.7 | Start disabled while a field is invalid | ✅ | Start disabled with the reason shown (Iteration 3, startIsDisabledWhileTheSetupIsInvalid) |
| FR-2.1–2.3 | Rings, counts, dice, random special squares, own arrows | ✅ | `BoardFactory`, BoardFactoryTest, BoardInvariantTest |
| FR-2.4 | Board checked before it opens | ✅ | `BoardFactory` checks, BoardInvariantTest |
| FR-3.1–3.5 | Dice, D×(N−1), leave castle with 6, exact finish, extra roll / third 6 | ✅ | GameRulesTest |
| FR-3.6 | "No legal move" shown ≥ 1.5 s | ✅ | `GamePanel` "No legal move - passing" |
| FR-3.7 | Current player shown; Roll only for the current human | ✅ | Iteration1CasesTest case 7 |
| FR-4.1–4.5 | Highlight legal tokens, capture, Double Block, stop before block, entering | ✅ | GameRulesTest, ReviewRegressionTest |
| FR-4.6 | Animated moves, effects finish before next roll | ✅ | `BoardCanvas` (60 fps), `GameController.next` waits for the animation |
| NFR-03/09/10 | MVC, reproducible build, verifiable | ✅ | `build.bat`, 308 JUnit tests |

## Iteration 2 (23 Nov–13 Dec): full rules, questions, surprises, save/resume, history CSV, JUnit ≥ 80 % — ✅ delivered; the gaps were closed in Iteration 3

| SRS | Requirement | Status | Where / note |
|---|---|---|---|
| FR-5.1 | ≥ 30 questions, ≥ 10 per level, 4 answers, 1 correct | ✅ | 42 questions: 13 easy, 15 medium, 14 hard |
| FR-5.2 | Random question of the square's level | ✅ | `QuestionService.draw` (no repeat until all used) |
| FR-5.3 | One answer required, dialog cannot be closed, shows the result | ✅ | `QuestionDialog` (DO_NOTHING_ON_CLOSE) |
| FR-5.4–5.6 | ±1/2/3 not multiplied, capture first, never behind the # | ✅ | GameRulesTest |
| FR-5.7 | Chained effects; same square at most once per roll | ✅ | Chains work; once-per-roll guard in `Game.land` (Iteration 3, theSameSquareIsTriggeredOnlyOncePerRoll) |
| FR-6.1–6.4, 6.6 | Surprise odds and effects | ✅ | GameRulesTest, SquareAndCellTest |
| FR-6.3 | Computer pushes back the opponent **closest to home** | ✅ | `ComputerPlayer.chooseOpponentPiece` (furthest ahead) |
| FR-6.5 | Miss the next turn; several misses accumulate | ✅ | Counter in `Player` and in the save (Iteration 3, Iteration3RulesTest) |
| FR-8.1–8.4 | Places, end condition, results screen, play time only | ✅ | GameRulesTest, GameSnapshotTest |
| FR-8.5 | History newest first, filter by level and player name | ✅ | Player field on the History screen (Iteration 3, BB-A1, Iteration3ViewTest) |
| FR-9.1–9.3 | One record per finished game, exact header, next gameID | ✅ | PersistenceTest, CsvHistoryBranchTest |
| FR-9.4–9.5 | Write failure → Retry / keep in `history_pending.csv` | ✅ | `Dialogs.retryHistory`, `PendingHistoryRepository`, no duplicates (Iteration 3, PendingHistoryRepositoryTest) |
| FR-11.1–11.2 | Save only while waiting for a roll; exact resume | ✅ | GameSnapshotTest |
| FR-11.3 | At least 10 saves, newest first, delete with confirmation | ✅ | `SaveFolder` (one file per game), list dialog, damaged save shown as "Cannot be loaded" and kept (Iteration 3, SavedGamesListTest) |
| FR-11.4 | Save deleted when the resumed game is recorded | ✅ | AppControllerTest |
| NFR-06 | Every write via a temporary file | ✅ | `history.csv` too since Iteration 3; fault-injection test anInterruptedWriteLeavesTheOldFileWhole |
| NFR-10 | Rule logic ≥ 80 % line coverage | ✅ | Iteration 3: 94.4 % lines, 91.1 % branches (Iteration 2: 95.6 %) |

## Iteration 3 (14 Dec–10 Jan): delivered on 15/12/2026

Evidence: 308 JUnit tests pass (`test-results/iteration3-junit-tests.txt`), Swing and dialog checks pass
(`test-results/iteration3-ui-checks.txt`), measurements in `test-results/iteration3-measurements.txt`.

| SRS / SDP / Exercise 6 | Requirement | Status | Where / evidence |
|---|---|---|---|
| Exercise 6 | Questions in a database | ✅ | SQLite `eduludo.db` (`SqliteQuestionRepository`), encrypted answer keys, tamper check; SqliteQuestionRepositoryTest (14), AppStartupTest, DialogDisplayCheck |
| Exercise 6 | 40 original questions (methods, requirements, reviews, architecture, testing, maintenance) | ✅ | `docs/questions/questions_python.xlsx`; bank of 76 (23 / 29 / 24) |
| Exercise 6 | 8 white-box + 8 black-box tests, 4 unit-test classes of ≥ 10 tests | ✅ | `docs/iteration3/iteration3_tests_python.pdf`; Iteration3DocumentedTestsTest (16); GameSnapshotTest (12), StatisticsReportTest (11), CsvHistoryBranchTest (11), SqliteQuestionRepositoryTest (14) |
| Exercise 6 | Report and Scrum report continued | ✅ | `docs/iteration3/iteration3_report_python.pdf`, `iteration3_scrumReport_python.xlsx` |
| FR-7.1 | Computer plays its turn alone, 0.5–1.5 s pause | ✅ | Since Iteration 1 |
| FR-1.5, FR-7.2–7.5, FR-5.8 | AI level Easy / Medium / Hard, 50 / 70 / 90 % correct answers, Hard wins ≥ 60 % of 200 games | ✅ | `AiLevel`, `ComputerPlayer`; AiLevelTest, ComputerPlayerTest; measured 182 / 200 = 91 % |
| FR-10.1, 10.3 | Admin login, 5 wrong → 60 s lock | ✅ | SecurityTest |
| FR-10.2 | Password 8–64 characters | ✅ | AdminRulesIteration3Test (7, 8, 64, 65) |
| FR-10.3 | Session ends after 5 min without activity | ✅ | Sliding 5-minute idle timeout, 15-minute cap; AdminRulesIteration3Test |
| FR-10.4 | Text 1–1,000 chars, answers 1–300 and all different | ✅ | `Question` limits; AdminRulesIteration3Test |
| FR-10.5 | Refuse leaving < 30 questions or < 10 at a level | ✅ | `QuestionService.checkLevelsStillCovered`; aLevelCannotGoBelowTenQuestions, BB-K |
| FR-10.6 | List with search, filter by level and topic | ✅ | Topic filter in `AdminPanel`; Iteration3ViewTest |
| FR-12.1 | Player profiles (name, preferred colour) | ❌ | Not done — priority 1 (Low); the SRS says guest names also work. In the Scrum backlog as T3.14 |
| FR-12.2 | Statistics per name: games, wins, win rate, average place | ✅ | Since Iteration 2 (PlayerStandingsReport) |
| SDP | Strategy, Observer, Factory patterns documented | ✅ | In the code since Iteration 1 (ARCHITECTURE.md) |
| SDP | User manual, release notes, tagged GitHub release | ❌ | Due with the final release (10/01/2027); README and How to play exist |
| NFR-01 | Main menu within 5 s | ✅ | 1.7–2.3 s, 10/10 (after fixing an 8 s start-up found by this measurement) |
| NFR-02 | ≤ 512 MB in a complete game | ✅ | ≤ 23 MB, 10/10 (`PerformanceCheck`) |
| NFR-03 | Board ≤ 2 s; response ≤ 0.2 s | ✅ | ≤ 93 ms and ≤ 43 ms, 10/10 |
| NFR-04 | History and Statistics ≤ 2 s with 10,000 records | ✅ | ≤ 1.4 s and ≤ 0.8 s, 10/10 |
| NFR-05 | 50 complete games without an unhandled error | ✅ | ReliabilityTest: 50 games, 17 / 17 / 16 per level, 2–4 seats, every Surprise |
| NFR-07 | 5 first-time users start a game in 2 min | ❌ | User test still to do (needs 5 students; Scrum T3.13) |
| NFR-08 | Letters R/G/Y/B and E/M/H on the board | ✅ | `BoardCanvas.cornerLetter`; screenshot in the report |
| NFR-09 | No question management without a session; no secrets in history, logs or screens | ✅ | SecurityTest, AdminBindingTest |
| NFR-11 / SDP 7.2 | Runs on two computers (Windows 10 and 11) | ⚠️ | The submitted ZIP was extracted and the JAR and EXE started on computer 1; the second computer is still to do |

## Note on the SDP

The SDP's story list uses its own FR numbers, which do not match the SRS v2.1 numbers (for example SDP "FR-1.x =
main menu", SRS FR-1.1 = number of players; SDP "FR-7.x" is used for both questions and computer players).
The tables above use the SRS numbers.
