# SRS and SDP check per iteration (updated 19/12/2026 for Iteration 3)

Every requirement of the SRS (file `SRS_python_v2.1.pdf`, document version 2.0) and every iteration goal of `SDP_python.pdf` (section 5.2.1) checked
against the code. Iteration 1 and 2 rows were checked on 14/12/2026 (branch `feature/iteration2-review-fixes`) and
updated on 19/12/2026 where Iteration 3 (branch `feature/iteration3`) closed a gap, after an internal review of
the Iteration 3 code and documents (findings fixed: FR-1.3, FR-1.7, FR-3.6, FR-4.4, FR-4.6, FR-5.3, FR-6.3, FR-8.3, FR-8.4, FR-8.5, FR-10.3, FR-10.4,
FR-11.3, FR-12.1, FR-12.2, NFR-06, NFR-08, SRS 3.1.1 Pause).
✅ done · ⚠️ done differently from the SRS wording · ❌ not done.

## Iteration 1 (Exercise 4: 2–15 Nov; SDP plan 2–22 Nov): menu, setup, board, dice, legal moves, first turn rules — ✅ delivered

| SRS | Requirement | Status | Where / note |
|---|---|---|---|
| FR-1.1 | 2–4 players, human or computer | ✅ | 2–4 enforced (`Game.Builder`); at least one person: Start stays disabled (Iteration 3, Iteration3ViewTest) |
| FR-1.2 | Name 1–20 chars, no commas/quotes/line breaks, unique ignoring case | ✅ | All enforced on the Setup screen (Start disabled) and again in `Game.Builder`; computer seats are named "Computer-&lt;Colour&gt;" and cannot be renamed (Iteration 3, Iteration3ViewTest) |
| FR-1.3 | Different colours; profile colour by default, first free colour on a conflict | ✅ | A profile's preferred colour is chosen when its name is typed; if another seat uses it, the first free colour (Iteration 3, aColourConflictGivesTheFirstFreeColour) |
| FR-1.4 | Easy/Medium/Hard, default Easy, fixed in game | ✅ | `SetupPanel` |
| FR-1.6 | First player chosen at random, then clockwise | ✅ | `Game.Builder.randomFirstPlayer` (Iteration 3, Iteration3RulesTest: every seat can start) |
| SRS 3.1.1 Pause | Pause on the board screen (F11 "Pause → Save and exit") | ✅ | Pause button: the clock and pending computer steps stop; Continue, or Save and exit (Iteration 3, `GameController.pause`, theGameScreenHasAPauseButton, DialogDisplayCheck "Pause on the game screen") |
| FR-1.7 | Start disabled while a field is invalid or the question bank is invalid | ✅ | Start disabled with the reason shown, also for a comma or quotation mark in a name (startIsDisabledWhileTheSetupIsInvalid) and while the bank has fewer than 30 questions or fewer than 10 of a level (`QuestionService.bankProblem`, checked each time the Setup screen opens; startIsDisabledWhileTheBankIsTooSmall, aBankThatIsTooSmallIsReportedBeforeAGameStarts). A bank changed outside the game is caught at start-up (seal check) |
| FR-2.1–2.3 | Rings, counts, dice, random special squares, own arrows | ✅ | `BoardFactory`, BoardFactoryTest, BoardInvariantTest |
| FR-2.4 | Board checked before it opens | ✅ | `BoardFactory` checks, BoardInvariantTest |
| FR-3.1–3.5 | Dice, D×(N−1), leave castle with 6, exact finish, extra roll / third 6 | ✅ | GameRulesTest |
| FR-3.6 | "No legal move" shown ≥ 1.5 s | ✅ | `GamePanel` status and a line in the game log; since Iteration 3 the controller waits 1.5 s before the next roll (`GameController.NO_MOVE_DELAY`) |
| FR-3.7 | Current player shown; Roll only for the current human | ✅ | Iteration1CasesTest case 7 |
| FR-4.1–4.5 | Highlight legal tokens, capture, Double Block, stop before block, entering | ✅ | GameRulesTest, ReviewRegressionTest. Since Iteration 3 the stop before a block is offered next to the full moves of other tokens (aBlockedTokenCanStopBeforeTheBlockNextToAFullMove) |
| FR-4.6 | Moves animated at 4–8 squares per second, effects finish before next roll | ✅ | Since Iteration 3 one square per 150 ms (6.7 squares/s; it was 20/s), drawn smoothly at 60 fps (3D snakes: 6.6 squares/s, SnakeWorldTest); `GameController.next` waits for the animation (piecesWalkAtFourToEightSquaresPerSecond) |
| NFR-03/09/10 | MVC, reproducible build, verifiable | ✅ | `build.bat` (replaces the JAR only after every test passes), 361 JUnit tests |

## Iteration 2 (Exercise 5: 16 Nov–6 Dec; SDP plan 23 Nov–13 Dec): full rules, questions, surprises, save/resume, history CSV, JUnit ≥ 80 % — ✅ delivered; the gaps were closed in Iteration 3

| SRS | Requirement | Status | Where / note |
|---|---|---|---|
| FR-5.1 | ≥ 30 questions, ≥ 10 per level, 4 answers, 1 correct | ✅ | Iteration 3: 76 questions (23 easy, 29 medium, 24 hard); Iteration 2 had 42 |
| FR-5.2 | Random question of the square's level | ✅ | `QuestionService.draw` (no repeat until all used; Iteration 3: the asked ids are kept in the save file, so a resumed game does not repeat them - GameSnapshotTest JU-M-13 to 15) |
| FR-5.3 | Submit only after one answer is selected; cannot be closed; shows correct/incorrect, the correct answer and the resulting move | ✅ | `QuestionDialog` (DO_NOTHING_ON_CLOSE). Since Iteration 3: select, then Submit; the real move is shown (`Game.squaresForAnswer`, theRealMoveOfAnAnswerIsKnownBeforeAnswering) |
| FR-5.4–5.6 | ±1/2/3 not multiplied, capture first, never behind the # | ✅ | GameRulesTest |
| FR-5.7 | Chained effects; same square at most once per roll | ⚠️ | Chains work; once-per-roll guard in `Game.land` (Iteration 3, theSameSquareIsTriggeredOnlyOncePerRoll). Team decision from Iteration 1 (defect D2): an *opponent* token pushed back by a Surprise can capture but does not trigger its new square, so no player answers a question during another player's turn (aPieceMovedBackBySabotageDoesNotTriggerItsNewSquare) |
| FR-6.1–6.4, 6.6 | Surprise odds and effects | ✅ | GameRulesTest, SquareAndCellTest |
| FR-6.3 | Push back an opponent token outside home and home lanes; the computer picks the one closest to home | ✅ | Tokens in a home lane are not offered (Iteration 3, surpriseMoveOpponentNeverOffersATokenInItsHomeLane); `ComputerPlayer.chooseOpponentPiece` (furthest ahead) |
| FR-6.5 | Miss the next turn; several misses accumulate | ✅ | Counter in `Player` and in the save (Iteration 3, Iteration3RulesTest) |
| FR-8.1–8.4 | Places, end condition, results screen (and whether the result was saved), active play time only | ✅ | GameRulesTest, GameSnapshotTest; the results screen says "Saved to the game history", "kept for later" or "NOT saved" (Iteration 3, HistoryOutcomeTest); the clock pauses while the Quit or Rules dialog is open (pausedTimeIsNotPlayTime) |
| FR-8.5 | History newest first with gameID, level, date and time, places, duration; filter by level and player name | ✅ | Game ID column and Player field on the History screen (Iteration 3, BB-A1, historyShowsTheGameId) |
| FR-9.1–9.3 | One record per finished game, exact header, next gameID | ⚠️ | PersistenceTest, CsvHistoryBranchTest. A new file is started from the lecturer's course CSV (exact header + one sample game) instead of the header alone (team decision, Iteration 1 defect D3); Statistics leaves the sample game out |
| FR-9.4–9.5 | Write failure → Retry / keep in `history_pending.csv` | ✅ | `Dialogs.retryHistory`, `PendingHistoryRepository`, no duplicates (Iteration 3, PendingHistoryRepositoryTest) |
| FR-11.1–11.2 | Save only while waiting for a roll; exact resume | ✅ | GameSnapshotTest |
| FR-11.3 | At least 10 saves, newest first, delete with confirmation | ✅ | `SaveFolder` (one file per game); the list is shown for one save too; a damaged save is shown as "Cannot be loaded" and kept unchanged; the list is ordered by the last save, so a re-saved game is first (Iteration 3, SavedGamesListTest, DialogDisplayCheck) |
| FR-11.4 | Save deleted when the resumed game is recorded | ✅ | AppControllerTest; kept when the result could be neither written nor kept for later (Iteration 3) |
| NFR-06 | Every write via a temporary file | ✅ | `history.csv` too since Iteration 3 (fault-injection test anInterruptedWriteLeavesTheOldFileWhole); `history_pending.csv` is rewritten through a temporary file and one move. Only the append-only `error.log` is written directly |
| NFR-10 | Rule logic ≥ 80 % line coverage | ✅ | Iteration 3: see `test-results/iteration3-coverage.txt` (93.9% of lines, 90.6% of branches; Iteration 2: 95.6 %) |

## Iteration 3 (Exercise 6: 7–20 Dec; SDP plan 14 Dec–10 Jan): delivered on 19/12/2026

Evidence: all JUnit tests pass (`test-results/iteration3-junit-tests.txt`), Swing and dialog checks pass
(`test-results/iteration3-ui-checks.txt`), measurements in `test-results/iteration3-measurements.txt`.

| SRS / SDP / Exercise 6 | Requirement | Status | Where / evidence |
|---|---|---|---|
| Exercise 6 | Questions in a database | ✅ | SQLite `eduludo.db` (`SqliteQuestionRepository`), encrypted answer keys, tamper check; SqliteQuestionRepositoryTest (14), AppStartupTest, DialogDisplayCheck |
| Exercise 6 | 40 original questions (methods, requirements, reviews, architecture, testing, maintenance) | ✅ | `docs/questions/questions_python.xlsx`; bank of 76 (23 / 29 / 24) |
| Exercise 6 | 8 white-box + 8 black-box tests, 4 unit-test classes of ≥ 10 tests | ✅ | `docs/iteration3/python_tests_3iteration.pdf`; Iteration3DocumentedTestsTest (16); GameSnapshotTest (15), StatisticsReportTest (11), CsvHistoryBranchTest (11), SqliteQuestionRepositoryTest (14) |
| Exercise 6 | Report and Scrum report continued | ✅ | `docs/iteration3/python_report_3iteration.pdf`, `python_scrumReport_3iteration.xlsx` |
| FR-7.1 | Computer plays its turn alone, 0.5–1.5 s pause | ✅ | Since Iteration 1 |
| FR-1.5, FR-7.2–7.5, FR-5.8 | AI level Easy / Medium / Hard, 50 / 70 / 90 % correct answers, Hard wins ≥ 60 % of 200 games | ✅ | `AiLevel`, `ComputerPlayer`; the level box is enabled only with a computer seat; AiLevelTest, ComputerPlayerTest, Iteration3ViewTest; measured 182 / 200 = 91 % |
| FR-10.1, 10.3 | Admin login, 5 wrong → 60 s lock | ✅ | SecurityTest; a wrong current password in Change password counts toward the same lockout (wrongCurrentPasswordsCountTowardTheLockout) |
| FR-10.2 | Password 8–64 characters | ✅ | AdminRulesIteration3Test (7, 8, 64, 65) |
| FR-10.3 | Session ends after 5 min without activity | ✅ | Sliding 5-minute idle timeout (15-minute safety cap); the wizard closes itself and hides the answers without a click (`AdminController.checkIdle`, afterFiveIdleMinutesTheWizardClosesWithoutAClick) |
| FR-10.4 | Level, topic, text 1–1,000 chars, answers 1–300 and all different; invalid fields marked | ✅ | `Question` limits, topic required (`QuestionService`), red border on invalid fields in the editor; AdminRulesIteration3Test, aNewQuestionNeedsATopic |
| FR-10.5 | Refuse leaving < 30 questions or < 10 at a level | ✅ | `QuestionService.checkLevelsStillCovered`; aLevelCannotGoBelowTenQuestions, aLevelAlreadyBelowTenCanStillBeEditedAndGrow, WB-K1 |
| FR-10.6 | List with search, filter by level and topic | ✅ | Topic filter in `AdminPanel`; Iteration3ViewTest |
| FR-12.1 | Player profiles (name, preferred colour) | ✅ | "Player profiles" on the main menu and Profiles on the Setup screen: create, change colour, delete with confirmation; SQLite `profiles.db`; the history is never changed (Iteration 3, ProfileServiceTest, theMainMenuOpensTheProfiles) |
| FR-12.2 | Statistics per name: games, wins, win rate, average place; level filter; sortable; skipped rows counted; "No games played yet" | ✅ | PlayerStandingsReport since Iteration 2; in Iteration 3 header-click sorting by value (9% < 33% < 100%, dates by time, IDs as numbers; also on the History screen, `TableSorting`, TableSortingTest), the empty message and the skipped-row count (statisticsAreSortableAndSayWhenEmpty, statisticsCountSkippedRows) |
| SDP | Strategy, Observer, Factory patterns documented | ✅ | In the code since Iteration 1 (ARCHITECTURE.md) |
| SDP | User manual, release notes, tagged GitHub release | ❌ | Due with the final release (10/01/2027); README and How to play exist |
| NFR-01 | Main menu within 5 s | ✅ | 10/10, see `test-results/iteration3-measurements.txt` (after fixing an 8 s start-up found by this measurement) |
| NFR-02 | ≤ 512 MB in a complete game | ✅ | 10/10 (`PerformanceCheck`, numbers in the measurements file) |
| NFR-03 | Board ≤ 2 s; response ≤ 0.2 s | ✅ | 10/10 (measurements file) |
| NFR-04 | History and Statistics ≤ 2 s with 10,000 records | ✅ | 10/10 (measurements file) |
| NFR-05 | 50 complete games without an unhandled error | ✅ | ReliabilityTest: 50 games, 17 / 17 / 16 per level, 2–4 seats, every Surprise |
| NFR-07 | 5 first-time users start a game in 2 min | ❌ | Not in this iteration: planned for the final release (Scrum T3.13; test sheet `docs/iteration3/usability-test.md`) |
| NFR-08 | Letters R/G/Y/B and E/M/H on the board | ✅ | Start squares and question squares (`BoardCanvas.cornerLetter`) and every token ("R1", "G2", … `BoardCanvas.tokenBadge`); screenshot in the report |
| NFR-09 | No question management without a session; no secrets in history, logs or screens | ✅ | SecurityTest, AdminBindingTest |
| NFR-11 / SDP 7.2 | Runs on two computers (Windows 10 and 11) | ❌ (Iteration 3) | The submitted ZIP was extracted into an empty folder and built, and the JAR and EXE started (computer 1, Windows 11). Iteration 1 ran on a second computer (08/11/2026, `test-results/second-computer-run.txt`); the Iteration 3 ZIP was run on computer 1 only. Open: Scrum T3.16 |

## Note on the SDP

The SDP's story list uses its own FR numbers, which do not match the SRS numbers (for example SDP "FR-1.x =
main menu", SRS FR-1.1 = number of players; SDP "FR-7.x" is used for both questions and computer players).
The tables above use the SRS numbers.
