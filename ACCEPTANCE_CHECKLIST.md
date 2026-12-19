# Acceptance checklist - Iteration 1, group python

## Automated verification
- [x] Clean build from the extracted ZIP; 134/134 automated tests pass.
- [x] 9/9 Swing interaction checks pass (`sh verify-ui.sh`).
- [x] Submitted JAR matches the source build.

## Second computer (required by Exercise 4)
- [x] The first `dist/EduLudo.jar` (built on computer 1, JDK 25) run on a second computer with a fresh data folder.
- [x] Main menu opens; "Start a new game" opens the setup screen.
- [x] Data folder is created and written (questions.dat in Iteration 1; eduludo.db since Iteration 3).
- [x] Later rebuilds (after review fixes) made and re-verified on the second computer: clean build, tests, UI checks, native launch.

Tester / date / OS / Java / result: second machine, 08/11/2026, macOS 26.6.2 arm64, Java 21.0.7, **PASS**. Details: `test-results/second-computer-run.txt`.

## Team walkthrough (before submission)
- [ ] Run the final `dist/EduLudo.jar` on another team computer (ideally Windows, `run.bat`).
- [ ] Launch the JAR, configure players, reject blank/duplicate names and duplicate colours.
- [ ] Start an Easy game, roll, choose a highlighted piece, check the board and current player.
- [ ] Check menu/setup/back/quit navigation.
- [ ] Finish a match, open history and inspect the saved CSV.
- [ ] Reviewers listed in docs/TASK_TRACEABILITY.md confirm their tasks.
- [ ] Product Owner accepts the increment; Scrum Master updates T1.13 in the Scrum report.

# Acceptance checklist - Iteration 2, group python

## Automated verification (computer 1, Windows 11, Java 21.0.11)
- [x] `build.bat`: 227/227 JUnit 5 tests pass; 13/13 Swing interaction checks; 8/8 real-dialog checks.
- [x] JaCoCo coverage: 95.6% of the lines (91.8% of the branches) of model, services, persistence and security (SDP target 80%); 79.6% of all code.
- [x] Findings of the independent review (BUG-01 to BUG-07, R-1, controller coverage) fixed and covered by tests.
- [x] `dist/EduLudo/EduLudo.exe` built with `build.bat exe` and launched on computer 1.

## Not recorded / accepted
- [ ] Extract the submitted ZIP on a second computer and run `EduLudo.exe` (not recorded for Iteration 2).
- [x] Product Owner (Ahmad Khawalid) accepted F1-F4 and the review fixes (Scrum report, Iteration02 rows).

# Acceptance checklist - Iteration 3, group python

## Automated verification (computer 1, Windows 11, Java 21.0.11, 19/12/2026)
- [x] `build.bat exe`: all JUnit 5 tests pass (`test-results/iteration3-junit-tests.txt`); 13/13 Swing interaction checks; 8/8 real-dialog checks.
- [x] JaCoCo: logic coverage above the 80% target (`test-results/iteration3-coverage.txt`).
- [x] SRS 3.3 measurements, 10 runs each, all within target (`test-results/iteration3-measurements.txt`).
- [x] The submitted ZIP extracted into an empty folder: `build.bat` passes, the JAR and the EXE open the main window
      (`test-results/iteration3-clean-extraction-build.txt`).
- [x] Findings of the team's Iteration 3 review fixed and covered by tests (system report, defects table).

## Team actions before the final release (planned, not done in Iteration 3)
- [ ] NFR-11: run the submitted ZIP on a second computer (Windows 10): game, save/resume, history, question manager.
- [ ] NFR-07: usability test with 5 first-time students (`docs/iteration3/usability-test.md`).
- [x] Product Owner (Omar Ahmad) accepted the Iteration 3 increment (Scrum report, Iteration03 rows).
