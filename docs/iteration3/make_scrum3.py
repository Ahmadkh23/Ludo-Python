"""Builds python_scrumReport_3iteration.xlsx from the Iteration 2 Scrum workbook (same layout and styles).

Usage: python make_scrum3.py <iteration2_scrumReport_python.xlsx> <python_scrumReport_3iteration.xlsx>
"""
import math
import re
import sys
import zipfile
from xml.sax.saxutils import escape

SRC, DST = sys.argv[1], sys.argv[2]

SUBTITLE = ("Group python  •  Iteration 3: 7 Dec – 20 Dec 2026 (Exercise 6)  •  Status checked against the repository "
            "(branch feature/iteration3: 361/361 JUnit tests, 13/13 Swing checks, 10/10 dialog checks, JaCoCo 93.9% "
            "of the logic) on 19 Dec 2026. Roles from SDP 4.2: Product Owner Omar Ahmad, Scrum Master Mohamad Amara.")

BACKLOG = [
    ("T3.1", "Keep the questions in a database instead of a file (Exercise 6), with the answer key protected and "
     "changes outside the game detected.", "High", "Kasem Hilf", "UI / Frontend Developer — data",
     "Exercise 6; FR-10.x; NFR-09",
     "DONE — SQLite file eduludo.db; Iteration 2 questions.dat moved in on the first start.",
     "persistence/SqliteQuestionRepository.java; App.questionRepository; lib/sqlite-jdbc-3.55.0.0.jar in the JAR; "
     "SqliteQuestionRepositoryTest (14, JU-K-01…14), AppStartupTest, DialogDisplayCheck",
     "Answer key AES-GCM encrypted; seal over the whole bank. A changed file is kept as a backup and the built-in "
     "bank restored after confirmation. Reviewer: Ahmad Khawalid."),
    ("T3.2", "Write 40 original questions on development methods, requirements, reviews, architecture, testing and "
     "maintenance, and add the new ones to the game.", "High", "All", "Whole team; PO accepts", "Exercise 6; FR-4.x",
     "DONE — questions_python.xlsx (40 questions); the bank has 76 questions (23 easy, 29 medium, 24 hard).",
     "docs/questions/new_questions_iteration3.py, make_questions.py; questions-default.json",
     "Answer letters balanced; each level keeps at least 10 questions. Accepted by PO Omar Ahmad."),
    ("T3.3", "Computer levels Easy, Medium and Hard; Hard beats Easy in at least 60% of 200 games.", "High",
     "Ahmad Khawalid", "Core Backend Developer", "FR-7.1–7.5",
     "DONE — Easy random, Medium priority order, Hard scoring; answer accuracy 50/70/90%.",
     "Model/ai/AiLevel.java, ComputerPlayer.java; AiLevelTest (5), ComputerPlayerTest (2)",
     "Measured: Hard won 182 of 200 games against Easy (91%). Reviewer: Mohamad Amara."),
    ("T3.4", "Saves: keep at least 10, newest first, confirmed delete, damaged save shown and kept; the save holds "
     "the AI level and missed turns.", "Medium", "Mohamad Amara", "Scrum Master / Lead Developer",
     "FR-11.1–11.4", "DONE — Resume opens the list of saves when there is more than one.",
     "persistence/SaveSlots.java, SaveFolder.java; GameSnapshot (aiLevel, turnsToMiss); Dialogs.chooseSave; "
     "GameSnapshotTest (15, JU-M-01…15), SavedGamesListTest (8), Iteration3RulesTest",
     "The Iteration 2 saved-game.json is moved into the list. Reviewer: Kasem Hilf."),
    ("T3.5", "History: filter by player name; a result that cannot be written is kept and written later, never "
     "twice; every write goes through a temporary file.", "Medium", "Omar Ahmad", "Product Owner + Developer — data",
     "FR-8.5, FR-9.4, FR-9.5, NFR-06",
     "DONE — Player field on the History screen; Retry / Keep for later; history_pending.csv; atomic replace.",
     "View/HistoryPanel; persistence/PendingHistoryRepository, CsvHistoryRepository; "
     "CsvHistoryBranchTest (11, JU-O-01…11), PendingHistoryRepositoryTest (5)",
     "Fault-injection test: an interrupted write leaves history.csv whole. Iteration 2 open point T2.15 (export): "
     "history.csv is the export file. Reviewer: Ahmad Khawalid."),
    ("T3.6", "Question manager limits: password 8–64, 5-minute idle timeout, text 1000 / answer 300 characters, "
     "at least 10 questions per level; topic filter.", "Medium", "Kasem Hilf", "UI / Frontend Developer",
     "FR-10.1–10.6, NFR-09", "DONE",
     "security/AuthService; Model/Question; service/QuestionService; View/AdminPanel; AdminRulesIteration3Test (4), "
     "QuestionServiceTest, Iteration3ViewTest", "Reviewer: Omar Ahmad."),
    ("T3.7", "Setup screen: Start disabled while a field is invalid, Computer-<Colour> names, Computer level box; "
     "board letters R/G/Y/B and E/M/H.", "Medium", "Kasem Hilf", "UI / Frontend Developer", "FR-1.1–1.7, NFR-08",
     "DONE", "View/SetupPanel, View/BoardCanvas; Iteration3ViewTest, Iteration1Check",
     "Screenshots in the system report. Reviewer: Mohamad Amara."),
    ("T3.8", "Game rules: random first player, missed turns add up, a special square works once per roll per "
     "token.", "High", "Ahmad Khawalid", "Core Backend Developer", "FR-1.6, FR-5.7, FR-6.x",
     "DONE", "Model/Game.java, Player.java; Iteration3RulesTest (6)", "Old saves still load. Reviewer: Omar Ahmad."),
    ("T3.9", "Tests document: 8 white-box tests with control-flow graphs, 8 black-box tests with equivalence "
     "classes, a unit-test class of at least 10 tests per member.", "High", "All (two cases each)",
     "Whole team", "Exercise 6 (tests)",
     "DONE — python_tests_3iteration.pdf; every case is also a JUnit test.",
     "docs/iteration3/make_tests_doc.py, tests.html; Iteration3DocumentedTestsTest (29: the 16 documented cases plus the further white-box cases and the inputs of the other black-box classes)",
     "WB-O2 found an unreachable branch in nextGameId (documented). Each member checks their own two cases."),
    ("T3.10", "Measure the performance targets and reliability; fix what fails.", "Medium", "Mohamad Amara",
     "Scrum Master / Lead Developer", "NFR-01–05, NFR-10",
     "DONE — all targets met (10/10 measurements each); 50 complete games without an error.",
     "PerformanceCheck, ReliabilityTest, CryptoBoxTest (4); security/CryptoBox",
     "Found: start-up 8 s after the database change; fixed to 1.7–2.2 s (key derived once per salt)."),
    ("T3.11", "Statistics per player name: games, wins, win rate, average place; filter by level; sortable.",
     "Low", "Ahmad Khawalid", "Core Backend Developer", "FR-12.2",
     "DONE — from Iteration 2 (Player standings report).",
     "service/stats/PlayerStandingsReport; StatisticsReportTest (11, JU-A-01…11)", "Reviewer: Kasem Hilf."),
    ("T3.12", "Submission package: code + JAR/EXE, system report, tests document, Scrum report, questions file.",
     "High", "All (Scrum Master: Mohamad Amara)", "Whole team; PO accepts", "Exercise 6 deliverables",
     "DONE — the ZIP was extracted into an empty folder: build.bat passed there, and the JAR and the EXE opened "
     "the main window with a new data folder.",
     "python_3iteration.zip, python_report_3iteration.pdf, python_tests_3iteration.pdf, "
     "python_scrumReport_3iteration.xlsx, questions_python.xlsx; test-results/iteration3-clean-extraction-build.txt",
     "build.bat replaces dist/EduLudo.jar only after every test passes, so a failed build never removes the JAR."),
    ("T3.13", "Usability test: 5 first-time students each start a 2-player easy game within 2 minutes.", "Low",
     "Omar Ahmad", "Product Owner", "NFR-07", "NOT IN THIS ITERATION — planned for the final release.",
     "Test sheet: docs/iteration3/usability-test.md",
     "SDP 7.2 lists first-time-user walkthroughs as release validation; SDP 5.1 plans the release for 10 Jan 2027."),
    ("T3.14", "Player profiles: create (unique name, preferred colour), change colour, delete after confirmation; "
     "the setup takes a profile's colour.", "Low", "Mohamad Amara", "Scrum Master / Lead Developer", "FR-12.1",
     "DONE — Profiles button on the Setup screen; SQLite file profiles.db.",
     "Model/Profile; persistence/SqliteProfileRepository; service/ProfileService; View/ProfilesPanel; "
     "ProfileServiceTest (4), Iteration3ViewTest, AppControllerTest", "The game history is never changed. "
     "Reviewer: Kasem Hilf."),
    ("T3.15", "Fix the findings of the Iteration 3 reviews: gameID column in History, real save result on the "
     "results screen, push-back only outside home lanes, names with commas or quotes, stop before a block, "
     "required topic, idle logout without a click, letters on tokens, safe build, walking speed, Submit step "
     "and real move in the question dialog, 1.5 s \"No legal move\", paused time, first free colour, delete a "
     "single save, sortable Statistics; then Pause, value sorting, bank check before a game, Profiles on the main "
     "menu, safe pending file; then (second review panel) the change-password lockout, re-saved games first in the "
     "list, Computer level enabled only with a computer seat, rewritten wrong answers in the questions file, "
     "observed values in the tests document and no repeated questions after a saved game is resumed.", "High", "All",
     "Whole team; PO accepts", "FR-1.3, FR-1.5, FR-1.7, FR-3.6, FR-4.4, FR-4.6, FR-5.2, FR-5.3, FR-6.3, FR-8.3, FR-8.4, FR-8.5, FR-10.1, FR-10.3, FR-10.4, FR-11.3, FR-12.1, FR-12.2, NFR-06, NFR-08, SRS 3.1.1",
     "DONE — every finding fixed and covered by a test.",
     "HistoryPanel, Dialogs.gameOver, GameController.HistoryOutcome, Game.surpriseRequestOpponent, "
     "Game.computeOptions, SetupPanel.validateInput, QuestionService, AdminController.checkIdle, BoardCanvas.tokenBadge, "
     "QuestionDialog, Game.squaresForAnswer, Game.askedQuestionIds, GameSnapshot.askedQuestionIds, Game.pauseClock, StatisticsPanel; HistoryOutcomeTest, Iteration3ViewTest, "
     "GameSnapshotTest (JU-M-13 to 15), SavedGamesListTest, Iteration3RulesTest, SecurityTest, Iteration3DocumentedTestsTest, Observed; "
     "build.bat", "Reviewer: Omar Ahmad."),
    ("T3.16", "Run the Iteration 3 package on a second computer (Windows 10 or another Windows 11 PC): extract the ZIP, "
     "run build.bat, start the JAR and the EXE.", "Medium", "Omar Ahmad", "Product Owner", "NFR-11, SDP 7.2",
     "NOT IN THIS ITERATION — run on computer 1 only; planned with T3.13 for the final release.",
     "test-results/iteration3-clean-extraction-build.txt (computer 1); test-results/second-computer-run.txt (Iteration 1)",
     "The Iteration 1 JAR ran on a second computer on 08/11/2026."),
]

ROLES = [
    ("Omar Ahmad", "Product Owner",
     "History CSV: name filter, pending results, safe writes; accepts the increment; usability test",
     "T3.5, T3.13; JU-O-01…11; WB-O1, WB-O2, BB-O1, BB-O2"),
    ("Mohamad Amara", "Scrum Master / Lead Developer",
     "Save list and save contents; performance and reliability; system report; Scrum report",
     "T3.4, T3.10, T3.12; JU-M-01…15; WB-M1, WB-M2, BB-M1, BB-M2"),
    ("Ahmad Khawalid", "Core Backend Developer",
     "Computer levels; game rules; statistics", "T3.3, T3.8, T3.11; JU-A-01…11; WB-A1, WB-A2, BB-A1, BB-A2"),
    ("Kasem Hilf", "UI / Frontend Developer",
     "Question database; question manager limits and topic filter; setup screen and board letters",
     "T3.1, T3.6, T3.7; JU-K-01…14; WB-K1, WB-K2, BB-K1, BB-K2"),
]

NOTE = ("Roles rotated as planned in SDP 4.2 (Iteration 2: Product Owner Ahmad Khawalid, Scrum Master Omar Ahmad). "
        "Every member also wrote two white-box and two black-box tests and one unit-test class for their own feature.")

WIDTHS1 = [10, 36, 11, 21, 25, 23, 24, 45, 52]
WIDTHS2 = [28, 62, 62, 62]


def cell(ref, style, text):
    return f'<c r="{ref}" s="{style}" t="inlineStr"><is><t xml:space="preserve">{escape(text)}</t></is></c>'


def height(values, widths, minimum):
    lines = max(math.ceil(len(v) * 1.0 /max(w - 2, 1)) for v, w in zip(values, widths))
    return max(minimum, 15 * lines + 8)


def row(r, values, widths, minimum):
    style = 5 if r % 2 else 6
    cells = "".join(cell(f"{chr(65 + i)}{r}", style, v) for i, v in enumerate(values))
    return f'<row r="{r}" ht="{height(values, widths, minimum)}" customHeight="1">{cells}</row>'



with zipfile.ZipFile(SRC) as z:
    files = {n: z.read(n) for n in z.namelist()}

s1 = files["xl/worksheets/sheet1.xml"].decode("utf-8")
s1 = s1.replace("ITERATION 2 SCRUM BACKLOG", "ITERATION 3 SCRUM BACKLOG").replace("Iteration 2 story", "Iteration 3 story")
s1 = re.sub(r'(<c r="A2"[^>]*><is><t)[^>]*>.*?(</t>)', lambda m: m.group(1) + ">" + escape(SUBTITLE) + m.group(2),
            s1, count=1, flags=re.S)
head, rest = s1.split('<row r="5"', 1)
tail = rest[rest.index("</sheetData>"):]
last = 4 + len(BACKLOG)
s1 = head + "".join(row(5 + i, v, WIDTHS1, 34) for i, v in enumerate(BACKLOG)) + tail
s1 = re.sub(r'<dimension ref="[^"]+"', f'<dimension ref="A1:I{last}"', s1)
s1 = re.sub(r'<autoFilter ref="[^"]+"', f'<autoFilter ref="A4:I{last}"', s1)
files["xl/worksheets/sheet1.xml"] = s1.encode("utf-8")

s2 = files["xl/worksheets/sheet2.xml"].decode("utf-8").replace("ITERATION 2", "ITERATION 3")
head, rest = s2.split('<row r="4"', 1)
tail = rest[rest.index("</sheetData>"):]
body = "".join(row(4 + i, v, WIDTHS2, 38) for i, v in enumerate(ROLES))
body += '<row r="8" ht="20" customHeight="1" /><row r="9" ht="20" customHeight="1" />'
body += f'<row r="10" ht="52" customHeight="1">{cell("A10", 6, NOTE)}</row>'
files["xl/worksheets/sheet2.xml"] = (head + body + tail).encode("utf-8")

wb = files["xl/workbook.xml"].decode("utf-8").replace("Iteration 2 Backlog", "Iteration 3 Backlog")
files["xl/workbook.xml"] = wb.encode("utf-8")

with zipfile.ZipFile(DST, "w", zipfile.ZIP_DEFLATED) as z:
    for name, data in files.items():
        z.writestr(name, data)
print("backlog rows 5 to", last)
