# Task traceability - SDP tasks (Iteration 1 and Iteration 2)

Requirement IDs follow the submitted SDP. Each task has an executor and an independent reviewer.

| Task | SRS | Scope | Executor | Reviewer | Implementation | Evidence |
|---|---|---|---|---|---|---|
| T1.1 | FR-1.1, FR-1.2, NFR-03 | Entry point / MVC / menu | Ahmad Khawalid | Kasem Hilf | App.java; Controller/AppController; View/StartPanel | Iteration1Check menu callbacks; native launch on second computer |
| T1.2 | FR-2.1, FR-2.2 | Setup validation and handoff | Kasem Hilf | Mohamad Amara | Model/Game.Builder; View/SetupPanel | GameRulesTest.setupRulesAreEnforced; CombinedValidationTest; Iteration1Check setup validation |
| T1.3 | FR-3.1, FR-3.2, NFR-01 | Board/cell/token model and initial state | Mohamad Amara | Omar Ahmad | Model/Board, BoardFactory, Cell, Player, Piece | BoardFactoryTest and GameRulesTest initial-state scenarios |
| T1.4 | FR-3.1, FR-3.2, NFR-03 | Game screen / player and turn indicators | Omar Ahmad | Ahmad Khawalid | View/GamePanel, BoardCanvas | Iteration1Check screen indicators and refresh; screenshots at both resolutions |
| T1.5 | FR-4.1, FR-4.2 | Dice operation and roll-phase restriction | Ahmad Khawalid | Omar Ahmad | Model/Game.roll | GameRulesTest.actionsAreRejectedInTheWrongPhase; Iteration1Check double-roll and controller-roll checks |
| T1.6 | FR-5.1, FR-5.2 | Legal token selection and movement | Mohamad Amara | Kasem Hilf | Model/Game.choose/options; BoardCanvas | GameRulesTest block/entry/movement cases; Iteration1Check controller piece selection |
| T1.7 | FR-6.1, FR-6.2 | Initial rules and turn transitions | Kasem Hilf | Ahmad Khawalid | Model/Game phase/turn transitions | GameRulesTest entry, extra-turn and third-six scenarios; Iteration1Check turn advancement |
| T1.8 | FR-1.1, FR-2.1, NFR-03 | Menu/setup/board navigation | Omar Ahmad | Mohamad Amara | Controller/AppController; panel action interfaces | Iteration1Check menu/setup callbacks; native menu-to-setup switch |
| T1.9 | FR-5.1, FR-6.1, NFR-10 | Focused automated checks | Ahmad Khawalid | Kasem Hilf | GameRulesTest / Iteration1RegressionTest; Iteration1Check; testing/TestRunner (replaced by JUnit 5 in Iteration 2, T2.5) | 134 tests passed; custom runner; no coverage percentage claim |
| T1.10 | FR-3.1, FR-5.1, NFR-03 | Controller-driven view refresh | Omar Ahmad | Mohamad Amara | Controller/GameController; GamePanel.refresh | Iteration1Check controller selection and view update; screenshot state |
| T1.11 | FR-1.2, NFR-09, NFR-10 | Build/run and repository workflow | Kasem Hilf | Ahmad Khawalid | build.sh/build.bat; README | Clean build from the extracted ZIP on computer 2 (first JAR built on computer 1); test-results/second-computer-run.txt |
| T1.12 | FR-3.1, FR-5.1, FR-6.2, NFR-10 | Cross-layer integration and defect record | Mohamad Amara | Omar Ahmad | GameController; Iteration1Check | Cross-layer roll/selection tests passed |
| T1.13 | FR-1.1, FR-2.1, FR-3.1, NFR-10 | Acceptance walkthrough and DoD evidence | Omar Ahmad | Ahmad Khawalid | ACCEPTANCE_CHECKLIST.md; this matrix | Second-computer run done; team walkthrough and sign-off in progress |

## Iteration 2 (16/11/2026 – 06/12/2026)

Roles in Iteration 2 (SDP section 5.2.1): Ahmad Khawalid – Product Owner + developer; Omar Ahmad – Scrum Master +
developer; Kasem Hilf – backend developer; Mohamad Amara – frontend developer.

| Task | Scope | Executor | Reviewer | Implementation | Evidence |
|---|---|---|---|---|---|
| T2.1 (F1) | Save and resume an interrupted game – **Memento** | Mohamad Amara | Kasem Hilf | Model/GameSnapshot; Game.createSnapshot/restore; BoardFactory.restore; persistence/SavedGameRepository, JsonSavedGameRepository; Dialogs.leaveGame; StartPanel "Resume saved game"; AppController.resumeGame | GameSnapshotTest (8), JsonSavedGameRepositoryTest (4); Iteration2Check T2.1 (2); on-screen run: save, resume, quit without saving |
| T2.2 (F2) | Player statistics service – **Template Method** | Ahmad Khawalid | Omar Ahmad | service/stats/StatisticsReport, PlayerStandingsReport, LevelSummaryReport, MonthlyActivityReport, StatisticsService | StatisticsReportTest (7) |
| T2.3 (F3) | Statistics screen – **Adapter** | Omar Ahmad | Mohamad Amara | View/ReportTableAdapter, View/StatisticsPanel; AppController.statistics/levelChanged | ReportTableAdapterTest (3); Iteration2Check T2.2/T2.3 |
| T2.4 (F4) | Undo/redo in the question manager – **Command** | Kasem Hilf | Ahmad Khawalid | service/command/*; QuestionService.restore/find; AdminPanel Undo/Redo (Ctrl+Z/Ctrl+Y); AdminController | QuestionCommandTest (7); Iteration2Check T2.4 |
| T2.5 | JUnit 5 migration and JaCoCo line coverage (SDP risk R6) | Mohamad Amara | Omar Ahmad | lib/ (JUnit 5.11.4, JaCoCo 0.8.12); build.bat/build.sh; tools/CoverageSummary | 227/227 tests; coverage 95.6% (logic layers), 79.6% (all code), Controller 74.7% |
| T2.6 | 3D block characters: idle actions, speech bubbles, knockout and trash talk | Mohamad Amara | Ahmad Khawalid | View/PiecePainter, View/BoardCanvas (PR #12) | Build and all checks green; knockout demo recording |
| T2.7 | Day/night switch on every screen; pieces drawn as characters | Omar Ahmad | Mohamad Amara | View/ThemeToggle, Theme (PR #11) | Screens checked in both themes |
| T2.8 | Board UI redesign, dark mode, setup dropdown fix | Ahmad Khawalid | Kasem Hilf | View/BoardCanvas, Theme, SetupPanel (PR #9, #10) | Iteration1Check screens |
| T2.9 | Main menu redesign with the Team Python mascot; HTML demo styling | Kasem Hilf | Omar Ahmad | View/StartPanel; eduludo-showcase.html (PR #5, #8) | Menu screens (Iteration1Check, Iteration2Check) |
| T2.10 | JSON nesting limit and property-based model invariant tests | Omar Ahmad | Ahmad Khawalid | persistence/MiniJson; BoardInvariantTest, GameInvariantTest (PR #6, #7) | MiniJsonTest, invariant tests |
| T2.16 | Fixes from the independent review: dialog owner crash (BUG-01), save validation (BUG-02), template rows in statistics (BUG-03), admin password bound to the bank (BUG-04), persistent lockout (BUG-05), player names ignoring case (BUG-06), skipped history rows reported (BUG-07), save kept while resumed (R-1), controller tests | All | Product Owner: Ahmad Khawalid | View/Theme.windowOf, Prompter, AppWindow; Game.restore, BoardFactory.restore; CsvHistoryRepository.findPlayed; AuthService, BankOwner, EncryptedQuestionRepository owner; PlayerStandingsReport; AppController, AdminController, GameController | AppControllerTest (12), AdminControllerTest (10), SnapshotValidationTest (5), AdminBindingTest (5), HistoryAndBankFilesTest (4), AppStartupTest (2), PlayerNamesTest (1), DialogDisplayCheck (8) |
| T2.17 | Smooth and faster board drawing: cached board image at screen scale, 60 fps movement between squares | Mohamad Amara | Ahmad Khawalid | View/BoardCanvas | Frame time 19.4 ms → 3.5 ms (100% scale), 50.4 ms → 9.7 ms (150%); on-screen run |
| T2.18 | Recorded voice clips for the characters' lines (one speaker at a time, active team only); How to play button fix | Kasem Hilf | Mohamad Amara | View/SpeechAudio, View/BoardCanvas, assets/speech (PR #14); Dialogs.rules (PR #13) | Merged into Iteration 2; 227/227 tests, all checks green |
| T2.11 | Design patterns document, system report, Scrum report, executable | All (Scrum Master: Omar Ahmad) | Product Owner: Ahmad Khawalid | iteration2_dp_python, iteration2_report_python, iteration2_scrumReport_python, dist/EduLudo/EduLudo.exe | Submission package |
