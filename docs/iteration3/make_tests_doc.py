"""Builds docs/iteration3/tests.html (the Iteration 3 tests document) from the source code and the JUnit results.

    python docs/iteration3/make_tests_doc.py

Code segments are copied from the Java files (found by their first line, so line numbers are always current); the
unit-test tables take each test's result from build/test-reports/TEST-junit-jupiter.xml (run build.bat first).
"""
import html
import math
import os
import re
import xml.etree.ElementTree as ET

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SRC = os.path.join(ROOT, "src", "main", "java", "com", "eduludo")
TEST = os.path.join(ROOT, "src", "test", "java", "com", "eduludo")
XML = os.path.join(ROOT, "build", "test-reports", "TEST-junit-jupiter.xml")
OUT = os.path.join(os.path.dirname(__file__), "tests.html")
OBSERVED = os.path.join(ROOT, "build", "observed-values.tsv")

MOHAMAD, AHMAD, OMAR, KASEM = "Mohamad Amara", "Ahmad Khawalid", "Omar Ahmad", "Kasem Hilf"


def esc(s):
    return html.escape(s, quote=False)


def segment(rel, first, last):
    """Lines of a source file from the line containing `first` to the next line containing `last` (inclusive)."""
    path = os.path.join(SRC, *rel.split("/"))
    lines = open(path, encoding="utf-8").read().splitlines()
    start = next(i for i, l in enumerate(lines) if first in l)
    end = next(i for i in range(start, len(lines)) if last in lines[i])
    width = len(str(end + 1))
    body = "\n".join(f"{str(i + 1).rjust(width)}  {lines[i]}" for i in range(start, end + 1))
    return rel.split("/")[-1], start + 1, end + 1, body


# ------------------------------------------------------------------ control-flow graphs (SVG)

def cfg(nodes, edges, width=420, height=None):
    """nodes: {id: (x, y)}; edges: (from, to, label, covered, bend). Covered edges are drawn solid and coloured."""
    r = 15
    h = height or max(y for x, y in nodes.values()) + 40
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{h}" viewBox="0 0 {width} {h}" '
           'font-family="Segoe UI, Arial" font-size="11">',
           '<defs><marker id="a1" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">'
           '<path d="M0,0 L8,4 L0,8 z" fill="#1f6fd1"/></marker>'
           '<marker id="a0" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">'
           '<path d="M0,0 L8,4 L0,8 z" fill="#9aa6bd"/></marker></defs>']
    for n, (a, b, label, covered, bend) in enumerate(edges, 1):
        x1, y1 = nodes[a]
        x2, y2 = nodes[b]
        colour = "#1f6fd1" if covered else "#9aa6bd"
        dash = "" if covered else ' stroke-dasharray="4 3"'
        widthpx = 2.2 if covered else 1.3
        mid_x, mid_y = (x1 + x2) / 2, (y1 + y2) / 2
        dx, dy = x2 - x1, y2 - y1
        length = math.hypot(dx, dy) or 1
        if bend:
            # quadratic curve, control point pushed sideways by `bend` pixels
            cx, cy = mid_x - dy / length * bend, mid_y + dx / length * bend
            sx, sy = x1 + (cx - x1) / math.hypot(cx - x1, cy - y1) * r, y1 + (cy - y1) / math.hypot(cx - x1, cy - y1) * r
            ex, ey = x2 + (cx - x2) / math.hypot(cx - x2, cy - y2) * r, y2 + (cy - y2) / math.hypot(cx - x2, cy - y2) * r
            out.append(f'<path d="M{sx:.1f},{sy:.1f} Q{cx:.1f},{cy:.1f} {ex:.1f},{ey:.1f}" fill="none" '
                       f'stroke="{colour}" stroke-width="{widthpx}"{dash} marker-end="url(#a{int(covered)})"/>')
            lx, ly = (sx + 2 * cx + ex) / 4, (sy + 2 * cy + ey) / 4
        else:
            sx, sy = x1 + dx / length * r, y1 + dy / length * r
            ex, ey = x2 - dx / length * r, y2 - dy / length * r
            out.append(f'<line x1="{sx:.1f}" y1="{sy:.1f}" x2="{ex:.1f}" y2="{ey:.1f}" stroke="{colour}" '
                       f'stroke-width="{widthpx}"{dash} marker-end="url(#a{int(covered)})"/>')
            lx, ly = mid_x, mid_y
        text = f"e{n}" + (f" {label}" if label else "")
        out.append(f'<rect x="{lx - 3.3 * len(text) - 3:.1f}" y="{ly - 8:.1f}" width="{6.6 * len(text) + 6:.1f}" '
                   f'height="14" rx="3" fill="#ffffff" opacity="0.9"/>')
        out.append(f'<text x="{lx:.1f}" y="{ly + 3:.1f}" text-anchor="middle" fill="{colour}" '
                   f'font-weight="{600 if covered else 400}">{esc(text)}</text>')
    for nid, (x, y) in nodes.items():
        out.append(f'<circle cx="{x}" cy="{y}" r="{r}" fill="#eef4ff" stroke="#2448a8" stroke-width="1.6"/>')
        out.append(f'<text x="{x}" y="{y + 4}" text-anchor="middle" font-weight="700" fill="#1d2a44">{nid}</text>')
    out.append("</svg>")
    return "\n".join(out)


def edge_list(edges):
    return ", ".join(f"e{n} ({a}→{b}{' ' + label if label else ''})" for n, (a, b, label, c, _) in
                     enumerate(edges, 1))


def covered(edges):
    return ", ".join(f"e{n}" for n, e in enumerate(edges, 1) if e[3])


def not_covered(edges):
    return ", ".join(f"e{n}" for n, e in enumerate(edges, 1) if not e[3]) or "none"


# ------------------------------------------------------------------ the 8 white-box tests

WB = []

e = [("1", "2", "T", False, 0), ("1", "3", "F", True, 0), ("3", "4", "T", True, 0), ("3", "5", "F", False, 0),
     ("4", "5", "", True, 0), ("5", "E", "", True, 0), ("2", "E", "", False, -60)]
WB.append(dict(
    id="WB-M1", dev=MOHAMAD, title="A saved seat with the old yes/no flag misses exactly one turn",
    desc="The compact constructor of <code>GameSnapshot.PlayerState</code> (Iteration 3, missed turns add up). A save "
         "written before Iteration 3 only has the flag <code>skipNextTurn</code>; the constructor must turn it into "
         "one turn to miss.",
    seg=segment("Model/GameSnapshot.java", "public PlayerState {", "skipNextTurn = turnsToMiss > 0;"),
    nodes={"1": (170, 30), "2": (60, 105), "3": (170, 110), "4": (280, 185), "5": (170, 260), "E": (170, 335)},
    edges=e,
    legend=[("1", "if (turnsToMiss &lt; 0)"), ("2", "throw new IllegalArgumentException(…)"),
            ("3", "if (skipNextTurn &amp;&amp; turnsToMiss == 0)"), ("4", "turnsToMiss = 1;"),
            ("5", "skipNextTurn = turnsToMiss &gt; 0;"), ("E", "end of the checked part (or exception)")],
    coverage="Branch coverage. The segment has 2 decisions with 4 branches (e1, e2, e3, e4). Logical "
             "operations: 3 (the two <code>if</code> and the <code>&amp;&amp;</code>).",
    case=("<code>new PlayerState(\"Dana\", RED, false, <b>skipNextTurn = true</b>, [-1,-1,-1,-1], "
          "<b>turnsToMiss = 0</b>)</code>",
          "turnsToMiss = 1, skipNextTurn = true (no exception)",
          "1 → 3 → 4 → 5 → E"),
    junit="Iteration3DocumentedTestsTest.wbM1"))

e = [("1", "2", "", True, 0), ("2", "3", "T", True, 0), ("2", "8", "F", False, 0), ("3", "4", "", True, 0),
     ("4", "2", "T continue", False, 70), ("4", "5", "F", True, 0), ("5", "6", "T", True, 0),
     ("6", "2", "continue", True, 150), ("5", "7", "F", True, 0), ("7", "E", "", True, 0), ("8", "E", "", False, 0)]
WB.append(dict(
    id="WB-M2", dev=MOHAMAD, title="Passing the turn skips a player who must miss a turn",
    desc="The end of <code>Game.nextPlayer()</code> (called when a turn is over): it walks around the table and skips finished players and players "
         "who still have a turn to miss (SRS FR-6.5). The loop limit grows with the number of turns still to miss.",
    seg=segment("Model/Game.java", "int bound = n * (2 +", 'throw new IllegalStateException("No player can take a turn");'),
    nodes={"1": (190, 30), "2": (190, 95), "8": (55, 165), "3": (190, 165), "4": (190, 235), "5": (190, 305),
           "6": (330, 375), "7": (120, 375), "E": (120, 445)},
    edges=e, width=470,
    legend=[("1", "int bound = …; for (int i = 0; …)"), ("2", "i &lt; bound (the loop; i++ belongs to this node)"),
            ("3", "idx = (idx + 1) % n; candidate = players.get(idx);"), ("4", "if (candidate.hasFinished())"),
            ("5", "if (candidate.isSkipNextTurn())"), ("6", "candidate.missTurn(); fire(TURN_SKIPPED, text ? \"(N more to miss)\" : \".\"); continue;"),
            ("7", "currentIndex = idx; phase = WAITING_FOR_ROLL; fire(TURN_CHANGED…); return;"),
            ("8", "throw new IllegalStateException(\"No player can take a turn\")"), ("E", "exit")],
    coverage="Branch coverage of the decisions: node 2 (loop), node 4 and node 5 (4 logical operations: the loop, the two <code>if</code> and the <code>?:</code> inside node 6; that "
             "<code>?:</code> only chooses the text of the log line, so it is not drawn as a separate decision). The test case covers both branches "
             "of node 5 (e7, e9) and the true branch of the loop (e2) in one run; case 2 below adds e5 (a finished "
             "player).",
    case=("Easy board; players Red (RED, person) and Green (GREEN, person); the normal die gives 2, 2; every "
          "token in its castle. Red rolls 2 (no move → Green's turn). Red gets one turn to miss "
          "(<code>surpriseLoseNextTurn(Red)</code>). Green rolls 2 (no move) → <code>nextPlayer()</code>.",
          "Red is skipped: current player = Green, Red's turns to miss = 0",
          "1 → 2 → 3 → 4 → 5 → 6 → 2 → 3 → 4 → 5 → 7 → E"),
    junit="Iteration3DocumentedTestsTest.wbM2"))

e = [("1", "2", "", True, 0), ("2", "4", "T", False, 0), ("2", "3", "F", True, 0), ("3", "4", "T", False, 0),
     ("3", "5", "F", True, 0), ("5", "6", "T", True, 0), ("5", "7", "F", False, 0), ("4", "8", "", False, 0),
     ("6", "8", "", True, 0), ("7", "8", "", False, 0)]
WB.append(dict(
    id="WB-A1", dev=AHMAD, title="The top player of the statistics overview",
    desc="<code>StatisticsService.overview()</code> builds the \"top player\" text of the Statistics screen: \"-\" "
         "when nobody won, otherwise the name with \"1 win\" or \"N wins\".",
    seg=segment("service/stats/StatisticsService.java", "String top = standings.isEmpty()", ': " wins)");'),
    nodes={"1": (190, 30), "2": (190, 100), "3": (270, 170), "4": (90, 250), "5": (310, 250), "6": (250, 330),
           "7": (380, 330), "8": (190, 410)},
    edges=e,
    legend=[("1", "entry: standings = PlayerStandingsReport(level).build(selected) (line 44)"),
            ("2", "standings.isEmpty()"), ("3", "standings.get(0).wins() == 0"), ("4", "top = \"-\""),
            ("5", "standings.get(0).wins() == 1"), ("6", "top = player + \" (1 win)\""),
            ("7", "top = player + \" (N wins)\""), ("8", "top is assigned (exit of the segment)")],
    coverage="Branch coverage: 3 decisions, 6 branches (e2–e7). Logical operations: 3 (the <code>||</code> of "
             "nodes 2 and 3 and the nested <code>?:</code> of node 5; the outer <code>?:</code> is the same decision as "
             "the <code>||</code>).",
    case=("<code>overview(games, EASY)</code> with games = [#x, EASY, 01/12/2026 10:00, 300 s: 1. Alice, 2. Bob; "
          "#x, HARD, 01/12/2026 10:00, 300 s: 1. Carol, 2. Alice]",
          "topPlayer = \"Alice (1 win)\"", "1 → 2 → 3 → 5 → 6 → 8"),
    junit="Iteration3DocumentedTestsTest.wbA1"))

e = [("1", "2", "", True, 0), ("2", "3", "next game", True, 0), ("3", "4", "T", True, 0), ("4", "2", "", True, -55),
     ("3", "5", "F", True, 0), ("5", "6", "next key", True, 0), ("6", "5", "", True, -35),
     ("5", "2", "no more keys", True, 70), ("2", "7", "no more games", True, 0), ("7", "8", "", True, 0),
     ("8", "9", "next group", True, 0), ("9", "8", "", True, -35), ("8", "10", "done", True, 0)]
WB.append(dict(
    id="WB-A2", dev=AHMAD, title="The Template Method of every statistics report",
    desc="<code>StatisticsReport.build()</code> is the template method of the three reports: select the games of "
         "the chosen level (hook), group them, sum up each group and sort the rows.",
    seg=segment("service/stats/StatisticsReport.java", "public final List<R> build(", "return List.copyOf(rows);"),
    nodes={"1": (90, 30), "2": (90, 100), "3": (90, 185), "4": (30, 265), "5": (175, 265), "6": (175, 350),
           "7": (360, 100), "8": (360, 185), "9": (480, 185), "10": (360, 270)},
    edges=e, width=530, height=385,
    legend=[("1", "groups = new LinkedHashMap&lt;&gt;()"), ("2", "for (GameRecord game : games)"),
            ("3", "if (!includes(game))"), ("4", "continue;"), ("5", "for (String key : groupKeys(game))"),
            ("6", "groups.computeIfAbsent(key, …).add(game);"), ("7", "rows = new ArrayList&lt;&gt;()"),
            ("8", "for (Map.Entry group : groups.entrySet())"), ("9", "rows.add(summarize(key, games));"),
            ("10", "rows.sort(order()); return List.copyOf(rows);")],
    coverage="Statement coverage: all 10 nodes (every statement) in one run. 4 logical operations: the "
             "<code>if</code> of node 3 and the three loops (nodes 2, 5 and 8).",
    case=("<code>new PlayerStandingsReport(EASY).build(games)</code> with games = [#x, HARD, 01/12/2026 10:00, "
          "300 s: 1. Carol, 2. Dan; #x, EASY, 01/12/2026 10:00, 300 s: 1. Alice, 2. Bob]",
          "rows = [Alice (1 win), Bob (0 wins)]; Carol and Dan are not counted",
          "1 → 2 → 3 → 4 → 2 → 3 → 5 → 6 → 5 → 6 → 5 → 2 → 7 → 8 → 9 → 8 → 9 → 8 → 10"),
    junit="Iteration3DocumentedTestsTest.wbA2"))

e = [("1", "2", "", True, 0), ("2", "3", "T", False, 0), ("2", "4", "F", True, 0), ("4", "5", "", True, 0),
     ("5", "6", "T", True, 0), ("5", "7", "F", False, 0), ("3", "E", "", False, 70), ("6", "E", "", True, 40),
     ("7", "E", "", False, 0), ("4", "E", "not a number", False, -70), ("7", "E", "overflow", False, 60)]
WB.append(dict(
    id="WB-O1", dev=OMAR, title="Reading a game duration from the history file",
    desc="<code>CsvHistoryRepository.parseDuration()</code> reads the HH:MM:SS duration of a history row. A wrong "
         "duration makes the row \"damaged\": it is skipped and counted, the rest of the history is kept.",
    seg=segment("persistence/CsvHistoryRepository.java", "private static long parseDuration(", "return Math.addExact("),
    nodes={"1": (160, 30), "2": (160, 100), "3": (300, 100), "4": (160, 170), "5": (160, 240), "6": (300, 240),
           "7": (160, 310), "E": (160, 380)},
    edges=e,
    legend=[("1", "parts = text.split(\":\", -1)"), ("2", "if (parts.length != 3)"),
            ("3", "throw … \"must use HH:MM:SS\""), ("4", "hours = …; minutes = …; seconds = … (a part that is not a number throws)"),
            ("5", "if (hours &lt; 0 || minutes &lt; 0 || minutes &gt; 59 || seconds &lt; 0 || seconds &gt; 59)"),
            ("6", "throw … \"Invalid HH:MM:SS\""), ("7", "return hours·3600 + minutes·60 + seconds (multiplyExact/addExact throw ArithmeticException on overflow)"),
            ("E", "exit (value or exception)")],
    coverage="Branch coverage: 2 decisions, 4 branches (e2, e3, e5, e6), plus the exception edges e10 of node 4 "
             "(a part that is not a number) and e11 of node 7 (a duration too large for a long, e.g. hours = "
             "9223372036854775807). Logical operations: 1 at node 2 and 5 conditions joined by 4 "
             "<code>||</code> at node 5 (6 in all, one above the recommended 5; the range check is one line and is "
             "drawn as one decision). Each of its 5 conditions, e10 and e11 is made true by its own damaged row in "
             "<code>CsvHistoryBranchTest</code> (JU-O-02).",
    case=("history row <code>1,easy,01/12/2026;10:00:00,Ann,Bob,,,<b>00:61:00</b></code> read by findAll()",
          "IllegalArgumentException inside the reader → 0 games read, 1 row skipped", "1 → 2 → 4 → 5 → 6 → E"),
    junit="Iteration3DocumentedTestsTest.wbO1"))

e = [("1", "2", "", True, 0), ("2", "3", "T", True, 0), ("3", "2", "T blank", True, -40), ("3", "4", "F", True, 0),
     ("4", "5", "", True, 0), ("5", "2", "T", False, -85), ("5", "6", "F", True, 0), ("6", "7", "", True, 0),
     ("6", "9", "exception", True, 0), ("7", "8", "T", True, 0), ("7", "2", "F", True, 110),
     ("8", "2", "", True, 170), ("9", "2", "", True, -150), ("2", "10", "F", True, 0)]
WB.append(dict(
    id="WB-O2", dev=OMAR, title="The next game ID of the history file",
    desc="<code>CsvHistoryRepository.nextGameId()</code> gives a new game the largest readable gameID + 1 (SRS "
         "FR-9.3). Blank lines and rows with a damaged ID are passed over.",
    seg=segment("persistence/CsvHistoryRepository.java", "private static long nextGameId(", "return Math.addExact(max, 1);"),
    nodes={"1": (240, 25), "2": (240, 95), "10": (420, 95), "3": (240, 165), "4": (240, 235), "5": (240, 305),
           "6": (240, 375), "7": (340, 445), "9": (130, 445), "8": (340, 515)},
    edges=e, width=520, height=545,
    legend=[("1", "max = 0; i = 1"), ("2", "i &lt; lines.size()"), ("3", "if (lines.get(i).isBlank()) continue;"),
            ("4", "fields = parseCsvLine(lines.get(i))"), ("5", "if (fields.isEmpty()) continue;"),
            ("6", "id = Long.parseLong(fields.get(0))"), ("7", "if (id &gt; max)"), ("8", "max = id;"),
            ("9", "catch (NumberFormatException ignored)"), ("10", "return max + 1")],
    coverage="Branch coverage: 13 of the 14 edges are covered by this one test case. The remaining edge e6 "
             "(<code>fields.isEmpty()</code> true) can never be taken: <code>parseCsvLine</code> always returns at "
             "least one field and blank lines were already skipped at node 3. <b>White-box finding:</b> the check at "
             "node 5 is dead code (kept as a harmless guard). Logical operations: 5 (the loop, the three <code>if</code> "
             "and the <code>catch</code>).",
    case=("history.csv = the course header line, then<br><code>7,easy,01/12/2026;10:00:00,Ann,Bob,,,00:10:00</code>"
          "<br>(a blank line)<br><code>x,damaged</code><br><code>3,easy,01/12/2026;11:00:00,Ann,Bob,,,00:10:00</code>"
          "<br>then an EASY game of 01/12/2026 10:00, 60 s (1. Cy, 2. Dee) is saved", "the new last row starts with <code>8,easy,</code>",
          "1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 2 → 3 → 2 → 3 → 4 → 5 → 6 → 9 → 2 → 3 → 4 → 5 → 6 → 7 → 2 → 10"),
    junit="Iteration3DocumentedTestsTest.wbO2 (and CsvHistoryBranchTest JU-O-04)"))

e = [("1", "2", "next level", True, 0), ("2", "3", "", True, 0), ("3", "4", "T", True, 0), ("3", "1", "F", True, 60),
     ("4", "5", "T", True, 0), ("4", "1", "F", False, 110), ("1", "E", "all levels checked", False, 0),
     ("5", "E", "exception", True, 110)]
WB.append(dict(
    id="WB-K1", dev=KASEM, title="A level may not drop below 10 questions",
    desc="<code>QuestionService.checkLevelsStillCovered()</code> runs before a delete or a level change is saved "
         "(SRS FR-10.5). A change is refused when a level would have fewer than 10 questions and fewer than "
         "before.",
    seg=segment("service/QuestionService.java", "private void checkLevelsStillCovered(", "+ \" questions must remain"),
    nodes={"1": (160, 30), "E": (330, 30), "2": (160, 110), "3": (160, 190), "4": (160, 270), "5": (160, 350)},
    edges=e,
    legend=[("1", "for (QuestionLevel l : QuestionLevel.values())"),
            ("2", "left = number of questions of level l after the change"),
            ("3", "left &lt; MIN_PER_LEVEL"), ("4", "left &lt; number of questions of level l now"),
            ("5", "throw new IllegalStateException(\"At least 10 … must remain …\")"), ("E", "return (allowed)")],
    coverage="Branch coverage: 3 decisions (loop, the two parts of <code>&amp;&amp;</code>), 6 branches (e1 and e7 of "
             "the loop, e3/e4 and e5/e6 of the two conditions); e8 is the exit of the thrown exception. The test case "
             "takes the branches e1, e3, e4 and e5 (and the edges e2 and e8 on its path); case 2 below takes e6 and e7. Logical operations: 3 (the loop, the <code>if</code> "
             "and the <code>&amp;&amp;</code>).",
    case=("bank: 10 easy, 10 medium, 15 hard. The admin changes question #11 from MEDIUM to EASY.",
          "IllegalStateException \"At least 10 Medium questions must remain (there would be 9).\"; question #11 is "
          "still MEDIUM (nothing saved)",
          "1 → 2 → 3 → 1 → 2 → 3 → 4 → 5  (Easy: 11, allowed; Medium: 9, refused)"),
    junit="Iteration3DocumentedTestsTest.wbK1"))

e = [("1", "2", "T", False, 0), ("1", "3", "F", True, 0), ("3", "4", "", True, 0), ("4", "5", "T", False, 0),
     ("4", "6", "F", True, 0), ("6", "7", "", True, 0), ("7", "8", "T", True, 0), ("7", "9", "F", False, 0),
     ("2", "E", "", False, -80), ("5", "E", "", False, -40), ("8", "E", "", True, 0), ("9", "E", "", False, 0)]
WB.append(dict(
    id="WB-K2", dev=KASEM, title="An admin session ends after 5 minutes without activity",
    desc="<code>AuthService.isValid()</code> is called by every admin action (SRS FR-10.3). It refuses a missing "
         "session, a session that is over 15 minutes old or one with no action for 5 minutes; otherwise it "
         "records the action.",
    seg=segment("security/AuthService.java", "public synchronized boolean isValid(", "return true;"),
    nodes={"1": (180, 30), "2": (50, 100), "3": (180, 100), "4": (180, 170), "5": (50, 240), "6": (180, 240),
           "7": (180, 310), "8": (90, 380), "9": (290, 380), "E": (180, 450)},
    edges=e,
    legend=[("1", "if (session == null)"), ("2", "return false"), ("3", "expires = sessions.get(token)"),
            ("4", "if (expires == null)"), ("5", "return false"), ("6", "now = clock.instant(); used = lastUse…"),
            ("7", "if (!now.isBefore(expires) || !now.isBefore(used.plus(5 min)))"),
            ("8", "remove the session; return false"), ("9", "lastUse.put(token, now); return true"), ("E", "exit")],
    coverage="Branch coverage: 3 decisions, 6 branches (e1, e2, e4, e5, e7, e8). Logical operations: 4 (the three "
             "<code>if</code> and the <code>||</code> of node 7). The 15-minute limit is an extra safety limit of "
             "the code; the SRS (FR-10.3) asks only for log-out and 5 idle minutes.",
    case=("password <code>secret123</code>; login at 10:00, last admin action at 10:04, next action at 10:09",
          "isValid = false and the session is removed (5 minutes without activity)", "1 → 3 → 4 → 6 → 7 → 8 → E"),
    junit="Iteration3DocumentedTestsTest.wbK2 (and AdminRulesIteration3Test)"))

# ------------------------------------------------------------------ the 8 black-box tests

BB = [
    dict(id="BB-M1", dev=MOHAMAD, req="FR-11.1",
         text="Saving shall be possible only while waiting for a roll. The save shall contain seats, names, colours, "
              "AI level, board difficulty, the board layout, token positions, places, current player, six count, "
              "missed turns, start time and active play time. Priority 2 – Medium: Needed for exact resume.",
         desc="A game can be saved only between turns; in the middle of a turn the save is refused.",
         classes=[("Phase of the game", "EC1: waiting for a roll (valid – save allowed)",
                   "EC2: a move, a question or an opponent token is being chosen (invalid – refused)",
                   "EC3: the game is over (invalid – refused)")],
         case=("Easy board; Ann (RED) and Bob (GREEN); the normal die gives 6. Ann rolls 6, so the game is in the "
               "phase \"choose a move\"; then Save is requested",
               "Save refused (IllegalStateException); the game stays in CHOOSING_MOVE",
               "phase CHOOSING_MOVE → EC2 (invalid). The other classes have their own inputs: EC1 (save before "
               "the roll: allowed) in <code>GameSnapshotTest JU-M-03</code>; EC3 (two computer seats play an Easy game "
               "to the end, then Save → refused) in <code>bbM1OtherClasses</code>"),
         junit="Iteration3DocumentedTestsTest.bbM1; Iteration3DocumentedTestsTest.bbM1OtherClasses; GameSnapshotTest JU-M-03"),
    dict(id="BB-M2", dev=MOHAMAD, req="FR-6.5",
         text="Miss the next turn: the token's owner skips their next ordinary turn; several misses accumulate. "
              "Priority 3 – High: Required event.",
         desc="Each \"Miss the next turn\" surprise adds one turn to miss; the player misses all of them.",
         classes=[("Turns to miss", "EC1: 0 (valid – plays normally)", "EC2: 1 (valid – misses one turn)",
                   "EC3: 2 or more (valid – misses that many turns in a row)",
                   "EC4: below 0 (invalid – refused when a save is loaded)")],
         case=("Easy board; Red (RED) and Green (GREEN), every token in its castle; the normal die gives 2, 2, 2, 2. "
               "Red rolls 2 (no move), then Red gets the surprise twice; Green rolls 2, 2, 2",
               "Green plays 3 times in a row, then it is Red's turn again",
               "2 turns to miss → EC3. The other classes have their own inputs in "
               "<code>bbM2OtherClasses</code>: EC1 (Red rolls 2 with 0 turns to miss → Green is next), EC2 (one "
               "surprise → Green plays twice, then Red) and EC4 (a saved seat with −1 turns to miss → \"Turns to miss "
               "cannot be negative\")"),
         junit="Iteration3DocumentedTestsTest.bbM2; Iteration3DocumentedTestsTest.bbM2OtherClasses; Iteration3RulesTest"),
    dict(id="BB-A1", dev=AHMAD, req="FR-8.5",
         text="The History screen shall list every stored game, newest first, with gameID, difficulty, date and "
              "time, places and duration, and allow filtering by difficulty and player name. Priority 3 – High: "
              "The brief requires history display.",
         desc="The new \"Player\" box of the History screen shows only games with a player whose name contains the "
              "text (letter case ignored).",
         classes=[("Name text", "EC1: empty (valid – all games)", "EC2: part of at least one name, any letter case "
                   "(valid – only those games)", "EC3: part of no name (valid – no games, \"No games match this "
                   "filter.\")"),
                  ("Level", "EC4: All levels (valid)", "EC5: one level (valid – combined with the name)")],
         case=("3 games, each 01/12/2026 10:00, 300 s: [EASY: 1. Dana, 2. Omar], [HARD: 1. Kasem, 2. dana2], "
               "[EASY: 1. Ahmad, 2. Kasem]; Player box = <code>DANA</code>, level = All levels",
               "2 games shown (Dana's and dana2's)",
               "\"DANA\" → EC2; All levels → EC4. The other classes have their own inputs on the same 3 games in "
               "<code>bbA1OtherClasses</code>: EC1 (empty box → 3 games), EC3 (<code>zz</code> → 0 games and "
               "\"No games match this filter.\") and EC5 (<code>DANA</code> with level Hard → 1 game, dana2's)"),
         junit="Iteration3DocumentedTestsTest.bbA1; Iteration3DocumentedTestsTest.bbA1OtherClasses; Iteration3ViewTest.historyFiltersByPlayerName"),
    dict(id="BB-A2", dev=AHMAD, req="FR-12.2",
         text="For each name in history (ignoring case), Statistics shall show games, wins, win rate (%) and average "
              "place (one decimal), filterable by difficulty and sortable. Invalid rows are skipped and counted; with "
              "no data it shows \"No games played yet\". Priority 1 – Low: Optional analysis.",
         desc="Names that differ only in letter case are counted as one player.",
         classes=[("Spelling of a name in two games", "EC1: identical (valid – one player)",
                   "EC2: same letters, different case (valid – one player)",
                   "EC3: different names (valid – two players)"),
                  ("History row", "EC4: readable (valid – counted)", "EC5: damaged (invalid – skipped and counted)")],
         case=("2 games, each EASY, 01/12/2026 10:00, 300 s: [1. dana, 2. Omar], [1. Omar, 2. DANA]",
               "2 rows; dana: 2 games, 1 win, 50%, average place 1.5",
               "dana / DANA → EC2; both rows readable → EC4. The other classes have their own inputs in "
               "<code>bbA2OtherClasses</code>: EC1 and EC3 ([1. dana, 2. Omar], [1. dana, 2. Kasem] → 3 rows, dana "
               "2 games) and EC5 (a row with the date <code>not-a-date</code> → 1 game read, 1 row skipped)"),
         junit="Iteration3DocumentedTestsTest.bbA2; Iteration3DocumentedTestsTest.bbA2OtherClasses; StatisticsReportTest JU-A-08"),
    dict(id="BB-O1", dev=OMAR, req="FR-9.3",
         text="gameID shall be one more than the largest gameID in the file (1 for an empty file), assigned at the "
              "moment the record is appended. Priority 3 – High: Unique game IDs.",
         desc="The first game written to an empty history gets gameID 1.",
         classes=[("History file", "EC1: no games (valid → 1)", "EC2: games with readable IDs (valid → largest + 1)",
                   "EC3: also rows with a damaged ID (invalid rows – ignored)")],
         case=("history.csv with only the course header line; a MEDIUM game of 01/12/2026 10:00, 300 s "
               "(1. Ann, 2. Bob) is saved",
               "the new row starts with <code>1,medium,</code>", "empty file → EC1"),
         junit="Iteration3DocumentedTestsTest.bbO1; CsvHistoryBranchTest JU-O-04 (EC2, EC3)"),
    dict(id="BB-O2", dev=OMAR, req="FR-1.2",
         text="A human seat's name shall be 1–20 characters after trimming, without commas, quotation marks or line "
              "breaks, and unique in the game ignoring letter case. Computer seats shall be named "
              "\"Computer-&lt;Colour&gt;\". Priority 3 – High: Names are written to the shared CSV.",
         desc="A name the shared CSV format cannot hold is refused where it would leave the system: the history "
              "file (the last line of defence behind the Setup screen, which refuses it first).",
         classes=[("Name", "EC1: 1–20 characters, none of , \" or a line break (valid)",
                   "EC2: empty or only spaces (invalid)", "EC3: more than 20 characters (invalid)",
                   "EC4: contains a comma, a quotation mark or a line break (invalid)"),
                  ("Other names in the game", "EC5: all different ignoring case (valid)",
                   "EC6: the same name with other letter case (invalid)"),
                  ("Seat", "EC7: person (valid – the typed name)", "EC8: computer (valid – named "
                   "\"Computer-&lt;Colour&gt;\", not editable)")],
         case=("history.csv with only the header; save an EASY game of 01/12/2026 10:00, 300 s, ranking "
               "[1. <code>A,B</code>, 2. Bob] (both persons)",
               "IllegalArgumentException; the file still holds only its header",
               "\"A,B\" → EC4; \"A,B\"/\"Bob\" → EC5; persons → EC7. The other classes have their own test "
               "inputs: EC2 (\"   \"), EC3 (21 characters typed: the field keeps 20) and EC6 (\"player 2\" next to \"Player 2\") on the "
               "Setup screen in <code>Iteration3ViewTest.startIsDisabledWhileTheSetupIsInvalid</code>, and the same "
               "three names refused by the game itself in <code>bbO2OtherClasses</code> (21 characters → \"Names can "
               "have at most 20 characters\"); "
               "EC8 (seat 3 computer → \"Computer-Yellow\") in <code>Iteration3ViewTest</code>"),
         junit="Iteration3DocumentedTestsTest.bbO2; CsvHistoryBranchTest JU-O-03"),
    dict(id="BB-K1", dev=KASEM, req="FR-10.2",
         text="The password (8–64 characters) shall be set at the first use of question management; there is no "
              "default password. It shall never be stored in readable form. Priority 3 – High: Basic security.",
         desc="A new admin password must have 8 to 64 characters.",
         classes=[("Length", "EC1: 0–7 characters (invalid)", "EC2: 8–64 characters (valid)",
                   "EC3: 65 or more characters (invalid)"),
                  ("Use", "EC4: first use, no password yet (valid – the admin creates it)",
                   "EC5: a password exists (the login is asked instead)")],
         case=("first use; password of 65 characters:<br><code>a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a"
               "1a1a1a1a1a</code> (<code>\"a1\".repeat(32) + \"a\"</code>)",
               "refused: \"The password can have at most 64 characters.\"",
               "65 characters → EC3; first use → EC4. EC1 and EC2 have their own inputs (7 and 8, 64 characters) in "
               "<code>AdminRulesIteration3Test.passwordLengthBoundaries</code>; EC5 (a password exists → a second "
               "one cannot be created) in <code>bbK1OtherClasses</code>"),
         junit="Iteration3DocumentedTestsTest.bbK1; Iteration3DocumentedTestsTest.bbK1OtherClasses; AdminRulesIteration3Test (boundaries 7, 8, 64, 65)"),
    dict(id="BB-K2", dev=KASEM, req="FR-10.4",
         text="The administrator shall add, edit and delete questions. Each needs a level, topic, text (1–1,000 "
              "characters), four different answers (1–300 characters) and one correct answer. Invalid fields are "
              "marked; delete needs confirmation. Priority 3 – High: Required management.",
         desc="The question text and each answer have a length limit; the topic is required.",
         classes=[("Text length", "EC1: 0 (invalid)", "EC2: 1–1,000 (valid)", "EC3: more than 1,000 (invalid)"),
                  ("Answer length", "EC4: 0 (invalid)", "EC5: 1–300 (valid)", "EC6: more than 300 (invalid)"),
                  ("The four answers", "EC7: all different (valid)", "EC8: two the same, ignoring case (invalid)"),
                  ("Topic", "EC9: not empty (valid)", "EC10: empty (invalid – marked in the editor)")],
         case=("level EASY, topic <code>Testing</code>, text = 1,001 times <code>x</code> "
               "(<code>\"x\".repeat(1001)</code>), answers <code>a</code>, <code>b</code>, <code>c</code>, "
               "<code>d</code>, correct = a", "refused: \"The question text can have at most 1000 "
               "characters\"",
               "text → EC3; answers → EC5 and EC7; topic → EC9. The other classes have their own inputs in "
               "<code>bbK2OtherClasses</code>: EC1 (empty text), EC4 (an empty answer), EC6 (an answer of 301 "
               "characters), EC8 (answers <code>a</code> and <code>A</code>) and EC10 (empty topic, added by the "
               "admin) – each refused with its own message; EC2 and EC5 at the limits (1,000 and 300) in "
               "<code>AdminRulesIteration3Test.questionLengthLimits</code>"),
         junit="Iteration3DocumentedTestsTest.bbK2; Iteration3DocumentedTestsTest.bbK2OtherClasses; AdminRulesIteration3Test"),
]

# ------------------------------------------------------------------ unit-test classes (part c)

UNIT = [
    (MOHAMAD, "Model/GameSnapshotTest.java", "GameSnapshot (save and resume, Memento)", "JU-M", {
        "01": "every saved value (board, token positions, current player, sixes, missed turn) is the same after "
              "restore",
        "02": "play time continues from the saved seconds; the start date is unchanged",
        "03": "save allowed before the roll; refused (IllegalStateException) after rolling a 6",
        "04": "the resumed Hard game (3 computer players) is played to the end: isOver() = true, 3 players "
              "ranked",
        "05": "finished players and their finishing order are restored",
        "06": "version 99, a special square on START, a wrong finish order, position 9999, current player 5 → "
              "IllegalArgumentException each",
        "07": "the saved snapshot keeps the old positions after 60 more actions",
        "08": "first message starts with \"Saved game resumed\"",
        "09": "computer level EASY in the snapshot and in the resumed game",
        "10": "computer level MEDIUM",
        "11": "player 3 still has 2 turns to miss; player 1 has 0",
        "12": "play time −1, one player, three tokens → IllegalArgumentException each",
        "13": "4 questions asked, saved, loaded by a new question service: none of the 4 is asked again",
        "14": "with easy ids 1–8 asked: 9 and 10 are drawn; then the easy round starts again (asked = the new id only)",
        "15": "a save file without askedQuestionIds loads with an empty list"}),
    (AHMAD, "service/stats/StatisticsReportTest.java",
     "Statistics reports: the abstract class StatisticsReport, its 3 report classes (Template Method) and "
     "StatisticsService, which builds the overview from them (JU-A-05, 06 and 09 test StatisticsService)", "JU-A", {
        "01": "order Alice, Bob, Carol, Dan; Alice: 4 games, 2 wins, 50%, place 1.5, fastest win 600 s; Dan: "
              "0 wins, fastest −1",
        "02": "easy only: Alice, Bob, Carol; a level with no games: no rows",
        "03": "rows EASY, MEDIUM, HARD; easy: 2 games, 2.5 players, 450 s average, 300 fastest, 600 longest, "
              "\"Alice (1)\"",
        "04": "December 2026 first; November: 3 games, 2400 s, 800 average, \"Alice (2)\"",
        "05": "each of the 3 reports has a title, a description, ≥ 4 columns and cells of the right type; 4 games read",
        "06": "all levels: 4 games, 4800 s, 1200 average, \"Alice (2 wins)\", \"Bob, 00:05:00\"; no games: 0, "
              "\"-\", \"-\"",
        "07": "build() is final and StatisticsReport is abstract",
        "08": "2 rows; dana: 2 games, shown as \"dana\"",
        "09": "easy: 2 games, 900 s, 450 average, \"Alice (1 win)\", \"Bob, 00:05:00\"",
        "10": "rows = [Alice]",
        "11": "Kasem: 100%, place 1.0, fastest 1234 s; Omar: 0%, place 2.0"}),
    (OMAR, "persistence/CsvHistoryBranchTest.java", "CsvHistoryRepository (history.csv)", "JU-O", {
        "01": "[a] [b,c] [d\"e] [] and [plain]",
        "02": "1 game read, 14 damaged rows skipped and counted (the blank line is not counted)",
        "03": "every invalid ranking, duration and name → IllegalArgumentException; 0 games written",
        "04": "the old last row is unchanged; new row \"8,easy,01/12/2026;10:00:00,Cy,Dee,Eve,,01:02:05\"",
        "05": "HARD, 01/12/2026 10:00, 3725 s, Omar then Dana, gameID 1",
        "06": "0 games, 0 skipped; after the save line 1 is the header",
        "07": "header + 1 game (2 lines)",
        "08": "first call true; second call false; the file is unchanged",
        "09": "History shows the lecturer's example rows, Statistics none; after a game: +1 and 1",
        "10": "date 01/12/2026 10:00, 0 rows skipped",
        "11": "Ann, Bob, Cy, Dee in places 1–4"}),
    (KASEM, "persistence/SqliteQuestionRepositoryTest.java", "SqliteQuestionRepository (question database)", "JU-K", {
        "01": "the database file is created with all 76 built-in questions",
        "02": "SELECT COUNT(*) = 76 rows; the text is stored as it is",
        "03": "76 different encrypted answer keys (> 40 characters each); no readable \"correct\" column",
        "04": "77 questions read back after reopening the database",
        "05": "SecurityException naming the changed question",
        "06": "SecurityException",
        "07": "SecurityException \"…added to or removed…\"",
        "08": "SecurityException",
        "09": "IllegalStateException; the bank still has the 76 old questions",
        "10": "SQLException (CHECK constraint on level)",
        "11": "owner \"admin-42\" read back; not readable in the table; null after removal",
        "12": "76 built-in questions, no owner, backup eduludo.db.before-reset-… kept",
        "13": "the old questions with #321 and the owner \"admin-from-iteration-2\" are taken over",
        "14": "SecurityException (not an EduLudo database)"}),
]


def results():
    """method name -> (passed, failure message) from the JUnit XML report."""
    out = {}
    if not os.path.exists(XML):
        return out
    for case in ET.parse(XML).getroot().iter("testcase"):
        key = case.get("classname").split(".")[-1] + "." + case.get("name").rstrip("()")
        failure = case.find("failure")
        if failure is None:
            failure = case.find("error")
        out[key] = (failure is None, "" if failure is None else (failure.get("message") or "failed"))
    return out


IT2_TESTS = set(re.findall(r"(\w+)\(\) ✔", open(os.path.join(ROOT, "test-results", "iteration2-junit-tests.txt"),
                                                      encoding="utf-8").read()))


def observed():
    """(test class, method) -> the values the code returned in the last build, in order (see Observed.java)."""
    out = {}
    if os.path.exists(OBSERVED):
        for line in open(OBSERVED, encoding="utf-8"):
            parts = line.rstrip("\n").split("\t", 2)
            if len(parts) == 3:
                out.setdefault((parts[0], parts[1]), []).append(parts[2])
    return out


def shown(values, limit=230):
    """The observed values of one test, shortened for the table."""
    if not values:
        return ""
    distinct = []
    for v in values:
        v = v if len(v) <= 90 else v[:87] + "…"
        if v not in distinct:
            distinct.append(v)
    text = "; ".join(distinct)
    if len(text) > limit:
        text = text[:limit - 1] + "…"
    return text + f" <span class=\"small\">({len(values)} check{'s' if len(values) != 1 else ''}; equal values shown once)</span>"


def unit_rows(rel, prefix):
    """(id, description, method) of every test in the class, in source order."""
    text = open(os.path.join(TEST, *rel.split("/")), encoding="utf-8").read()
    return re.findall(r'@DisplayName\("(' + prefix + r'-\d\d) ([^"]*)"\)\s*\n\s*void (\w+)\(', text)


# ------------------------------------------------------------------ page

CSS = """
@page { size: A4; margin: 15mm 14mm 15mm 14mm; }
body { font-family: "Segoe UI", Arial, sans-serif; font-size: 10pt; color: #1d2a44; line-height: 1.4; }
h1 { font-size: 21pt; margin: 0 0 2px; color: #1f3b8a; }
h2 { font-size: 14pt; color: #1f3b8a; border-bottom: 2px solid #c9d6f2; padding-bottom: 3px; margin: 20px 0 8px;
     break-after: avoid; }
.newtag { display: inline-block; font-size: 7pt; background: #fff1b8; color: #6b4e00; border-radius: 3px;
          padding: 0 3px; }
h3 { font-size: 11.5pt; margin: 0 0 6px; color: #1f3b8a; break-after: avoid; }
.sub { color: #51607d; margin: 0 0 12px; }
table { border-collapse: collapse; width: 100%; margin: 5px 0 9px; }
th, td { border: 1px solid #cfd8ea; padding: 3px 6px; vertical-align: top; text-align: left; }
th { background: #2448a8; color: #fff; font-weight: 600; }
tr { break-inside: avoid; }
td.k { background: #eef4ff; font-weight: 600; width: 22%; }
code { font-family: Consolas, monospace; font-size: 9pt; background: #eef2fa; padding: 0 2px; border-radius: 3px; }
pre { font-family: Consolas, monospace; font-size: 8.2pt; background: #f4f7fc; border: 1px solid #dde4f2;
      padding: 6px 8px; border-radius: 4px; white-space: pre-wrap; margin: 4px 0 8px; }
.test { break-before: page; }
.graph { display: flex; gap: 12px; align-items: flex-start; break-inside: avoid; margin: 4px 0 8px; }
.graph svg { flex: none; border: 1px solid #dde4f2; border-radius: 4px; background: #fff; }
.graph table { font-size: 8.6pt; }
.pass { color: #1b7a3d; font-weight: 700; }
.fail { color: #b3261e; font-weight: 700; }
.box { background: #eef4ff; border-left: 4px solid #2448a8; padding: 7px 11px; margin: 9px 0; }
.small { font-size: 8.8pt; color: #51607d; }
table.unit td { font-size: 8.8pt; }
"""


def actual_of(t, res, obs):
    """What the automated test case observed in the last build."""
    key = t["junit"].split(" ")[0].split(";")[0]
    cls, method = key.split(".")
    ok, msg = res.get(key, (None, ""))
    if ok is None:
        return "not run"
    if not ok:
        return '<span class="fail">' + esc(msg) + "</span>"
    values = shown(obs.get((cls, method), []))
    return (values + " — equal to the expected output") if values else ("as expected (the test checks it with "
                                                                         "assertTrue/assertFalse, which return no value)")


EXTRA = {
    'WB-M1': ('Iteration3DocumentedTestsTest.wbM1Cases', [
        ('<code>new PlayerState("Dana", RED, false, false, [-1,-1,-1,-1], <b>-1</b>)</code>', 'IllegalArgumentException "Turns to miss cannot be negative"', '1 → 2 → E', [1, 7]),
        ('<code>new PlayerState("Dana", RED, false, <b>false</b>, [-1,-1,-1,-1], <b>2</b>)</code>', 'turnsToMiss = 2, skipNextTurn = true', '1 → 3 → 5 → E', [2, 4, 6])], ''),
    'WB-M2': ('Iteration3DocumentedTestsTest.wbM2Cases', [
        ('3 seats Red, Green, Blue; a saved game in which Green has finished (all 4 tokens home) is resumed with Red to play; Red rolls (and moves if it rolled a 6)', 'the next player is Blue: Green is passed over', '… 2 → 3 → 4 → 2 → 3 → 4 → 5 → 7 → E', [5])], ' The edges e3 and e11 (the loop ends without a player) cannot be taken: the loop runs n·(2 + all turns still to miss) times, enough for every player to use up their missed turns, and the game is over before fewer than two players are left. They are a defensive guard, like e6 of WB-O2.'),
    'WB-A1': ('Iteration3DocumentedTestsTest.wbA1Cases', [
        ('<code>overview([], EASY)</code>', 'topPlayer = "-"', '1 → 2 → 4 → 8', [2, 8]),
        ('<code>overview([EASY: 1. " " (blank), 2. Bob], EASY)</code>', 'topPlayer = "-" (a blank name is not a player)', '1 → 2 → 3 → 4 → 8', [4, 8]),
        ('<code>overview([EASY: 1. Alice, 2. Bob; EASY: 1. Alice, 2. Carol], EASY)</code>', 'topPlayer = "Alice (2 wins)"', '1 → 2 → 3 → 5 → 7 → 8', [7, 10])], ''),
    'WB-O1': ('Iteration3DocumentedTestsTest.wbO1Cases', [
        ('duration <code>00:10</code>', 'row skipped ("must use HH:MM:SS")', '1 → 2 → 3 → E', [2, 7]),
        ('duration <code>01:02:05</code>', '3725 seconds, the game is read', '1 → 2 → 4 → 5 → 7 → E', [6, 9]),
        ('duration <code>aa:00:00</code>', 'row skipped (not a number)', '1 → 2 → 4 → E', [10]),
        ('duration <code>9223372036854775807:00:00</code>', 'row skipped (overflow)', '1 → 2 → 4 → 5 → 7 → E', [11])], ''),
    'WB-K1': ('Iteration3DocumentedTestsTest.wbK1Cases', [
        ('bank: 5 easy, 10 medium, 15 hard. The admin changes the text of easy question #1 (level unchanged)', 'allowed: the new text is saved', '1 → 2 → 3 → 4 → 1 → 2 → 3 → 1 → 2 → 3 → 1 → E', [6, 7])], ''),
    'WB-K2': ('Iteration3DocumentedTestsTest.wbK2Cases', [
        ('<code>isValid(null)</code>', 'false', '1 → 2 → E', [1, 9]),
        ('a session that was logged out', 'false', '1 → 3 → 4 → 5 → E', [4, 10]),
        ('login at 10:00, next action at 10:04', 'true', '1 → 3 → 4 → 6 → 7 → 9 → E', [8, 12])], '')}


def extra_rows(t, res):
    """Further test cases of a white-box test, so that the test set reaches the stated coverage."""
    if t["id"] not in EXTRA:
        return ""
    junit, cases, note = EXTRA[t["id"]]
    ok = res.get(junit, (None, ""))[0]
    status = "" if ok is None else (' <span class="pass">PASS</span>' if ok else ' <span class="fail">FAIL</span>')
    first = [n for n, e in enumerate(t["edges"], 1) if e[3]]
    allcov = sorted(set(first) | {n for c in cases for n in c[3]})
    missing = [n for n in range(1, len(t["edges"]) + 1) if n not in allcov]
    rows = "".join(f"<tr><td>{i}</td><td>{c[0]}</td><td>{c[1]}</td><td>{c[2]}</td><td>"
                   + ", ".join(f"e{n}" for n in c[3]) + "</td></tr>" for i, c in enumerate(cases, 2))
    return ("<tr><td class=\"k\">Further test cases (to reach the coverage)</td><td><table><tr><th>Case</th><th>Input</th>"
            "<th>Expected output</th><th>Path</th><th>New edges</th></tr>" + rows + "</table>"
            f"Automated as <code>{esc(junit)}</code>{status}</td></tr>"
            "<tr><td class=\"k\">Edges covered by all cases</td><td><b>" + ", ".join(f"e{n}" for n in allcov)
            + f"</b> ({len(allcov)} of {len(t['edges'])})"
            + ("" if not missing else "; not covered: " + ", ".join(f"e{n}" for n in missing) + ".")
            + (" " + note.strip() if note else "") + "</td></tr>")


def main():
    res = results()
    obs = observed()
    p = ['<!doctype html><html lang="en"><head><meta charset="utf-8"><title>EduLudo Iteration 3 Tests</title>',
         f"<style>{CSS}</style></head><body>",
         "<h1>EduLudo — Iteration 3 Tests Document</h1>",
         '<p class="sub">Software Engineering and Software Quality Assurance · Exercise 6, Iteration 3 · Group: python'
         "<br>Mohamad Amara · Ahmad Khawalid · Kasem Hilf · Omar Ahmad</p>",
         '<div class="box"><b>Contents.</b> (a) 8 white-box tests and (b) 8 black-box tests, two per team member, '
         "on features of the game (most of the code was written or changed in Iteration 3); the number of logical "
         "operations is given for each segment (the course recommends at most 5; WB-O1 has 6 and is marked). "
         "<b>Counting rule for logical operations</b> (the same for all 8 segments): every decision (<code>if</code>, loop, <code>?:</code>, <code>catch</code>) counts 1 and every <code>&amp;&amp;</code> or <code>||</code> counts 1; a <code>!</code> is part of its condition and is not counted on its own. "
         "(c) one JUnit class of at least 10 tests per member with its results table. Every test case of (a) and "
         "(b) is also an automated JUnit test (class <code>Iteration3DocumentedTestsTest</code>, test IDs in the "
         "test names), so its result is checked at every build. Requirements are quoted from the team's SRS "
         "(Version 2.0).<br><b>How to run:</b> <code>build.bat</code> (or <code>./build.sh</code>) compiles the "
         "game and runs every test; the results are in <code>build/test-reports</code> (a saved copy of the "
         "run is in <code>test-results/iteration3-junit-tests.txt</code>).</div>"]
    total_pass = sum(1 for ok, _ in res.values() if ok)
    p.append(f'<p class="small">Results below are from the JUnit report of the last build: {len(res)} tests, '
             f"{total_pass} passed, {len(res) - total_pass} failed.</p>")

    p.append("<table><tr><th>Member</th><th>White-box (a)</th><th>Black-box (b)</th><th>Unit-test class (c)</th></tr>")
    for dev, rel, what, prefix, _ in UNIT:
        wb = ", ".join(t["id"] for t in WB if t["dev"] == dev)
        bb = ", ".join(t["id"] for t in BB if t["dev"] == dev)
        p.append(f"<tr><td>{dev}</td><td>{wb}</td><td>{bb}</td><td>{esc(what)} — {prefix}</td></tr>")
    p.append("</table>")

    p.append('<h2>(a) White-box tests</h2><p>The control-flow graphs number the nodes of the code segment (see the '
             "table next to each graph). <b style=\"color:#1f6fd1\">Blue solid edges</b> are on the path of the test "
             "case; <span style=\"color:#7d879b\">grey dashed edges</span> are not.</p>")
    for i, t in enumerate(WB):
        name, start, end, body = t["seg"]
        ok = res.get(t["junit"].split(" ")[0].split(";")[0], (None, ""))[0]
        legend = "".join(f"<tr><td><b>{n}</b></td><td><code>{l}</code></td></tr>" for n, l in t["legend"])
        p.append(f'<div class="{"test" if i else ""}">')
        p.append(f"<h3>{t['id']} — {esc(t['title'])}</h3>")
        p.append("<table>"
                 f"<tr><td class=\"k\">Test ID</td><td>{t['id']}</td></tr>"
                 f"<tr><td class=\"k\">Short description</td><td>{t['desc']}</td></tr>"
                 f"<tr><td class=\"k\">Code segment</td><td><code>{name}</code>, lines {start}–{end}</td></tr></table>")
        p.append(f"<pre>{esc(body)}</pre>")
        p.append(f'<div class="graph">{cfg(t["nodes"], t["edges"], t.get("width", 420), t.get("height"))}'
                 f"<table><tr><th>Node</th><th>Code</th></tr>{legend}</table></div>")
        status = "" if ok is None else (' <span class="pass">PASS</span>' if ok else ' <span class="fail">FAIL</span>')
        p.append("<table>"
                 f"<tr><td class=\"k\">Coverage type</td><td>{t['coverage']}</td></tr>"
                 f"<tr><td class=\"k\">Edges of the graph</td><td>{edge_list(t['edges'])}</td></tr>"
                 f"<tr><td class=\"k\">Edges covered by the test case</td><td>{covered(t['edges'])} "
                 f"(not covered: {not_covered(t['edges'])})</td></tr>"
                 f"<tr><td class=\"k\">Test case – input</td><td>{t['case'][0]}</td></tr>"
                 f"<tr><td class=\"k\">Expected output</td><td>{t['case'][1]}</td></tr>"
                 f"<tr><td class=\"k\">Actual output (last build)</td><td>{actual_of(t, res, obs)}</td></tr>"
                 f"<tr><td class=\"k\">Path (nodes)</td><td>{t['case'][2]}</td></tr>"
                 f"<tr><td class=\"k\">Automated as</td><td><code>{esc(t['junit'])}</code>{status}</td></tr>"
                 + extra_rows(t, res) +
                 f"<tr><td class=\"k\">Developer</td><td>{t['dev']}</td></tr></table></div>")

    p.append('<h2 class="test">(b) Black-box tests</h2><p>Equivalence classes are numbered EC1, EC2, … per test; '
             "valid and invalid classes are marked.</p>")
    for t in BB:
        ok = res.get(t["junit"].split(";")[0], (None, ""))[0]
        status = "" if ok is None else (' <span class="pass">PASS</span>' if ok else ' <span class="fail">FAIL</span>')
        classes = "".join(f"<tr><td>{esc(v)}</td><td>{'<br>'.join(cs)}</td></tr>" for v, *cs in t["classes"])
        p.append('<div style="break-inside: avoid; margin-bottom: 14px">')
        p.append(f"<h3>{t['id']} — {t['req']}</h3><table>"
                 f"<tr><td class=\"k\">Test ID</td><td>{t['id']}</td></tr>"
                 f"<tr><td class=\"k\">Short description</td><td>{t['desc']}</td></tr>"
                 f"<tr><td class=\"k\">Requirement (full text)</td><td><b>{t['req']}</b> {t['text']}</td></tr>"
                 f"<tr><td class=\"k\">Equivalence classes</td><td><table><tr><th>Input</th><th>Classes</th></tr>"
                 f"{classes}</table></td></tr>"
                 f"<tr><td class=\"k\">Test case – input</td><td>{t['case'][0]}</td></tr>"
                 f"<tr><td class=\"k\">Expected output</td><td>{t['case'][1]}</td></tr>"
                 f"<tr><td class=\"k\">Actual output (last build)</td><td>{actual_of(t, res, obs)}</td></tr>"
                 f"<tr><td class=\"k\">Class of each input</td><td>{t['case'][2]}</td></tr>"
                 f"<tr><td class=\"k\">Automated as</td><td><code>{esc(t['junit'])}</code>{status}</td></tr>"
                 f"<tr><td class=\"k\">Developer</td><td>{t['dev']}</td></tr></table></div>")

    p.append('<h2 class="test">(c) Unit tests: one JUnit class per member</h2>'
             "<p>The code of each class is in <code>src/test/java</code> (path below). The expected value is what "
             "the assertions of the test require. Tests marked <i>new in Iteration 3</i> were written in this iteration; "
             "the others were already in the class in Iteration 2 and were kept, as regression tests, because the "
             "class was extended. The actual value is what the code returned in the last build: "
             "each <code>assertEquals</code> and <code>assertThrows</code> of these classes also writes the value it "
             "received to <code>build/observed-values.tsv</code> (helper <code>src/test/java/com/eduludo/Observed.java</code>), "
             "and this column lists those values as they were observed (the number of checked values is in brackets). "
             "A failing test shows JUnit's message instead.</p>")
    for dev, rel, what, prefix, expected in UNIT:
        rows = unit_rows(rel, prefix)
        cls = rel.split("/")[-1][:-5]
        p.append(f"<h3>{esc(what)} — {dev}</h3><p class=\"small\">Test class <code>src/test/java/com/eduludo/"
                 f"{rel}</code> · {len(rows)} tests</p>")
        p.append('<table class="unit"><tr><th style="width:8%">Test ID</th><th style="width:25%">Description</th>'
                 '<th style="width:28%">Expected value</th><th style="width:21%">Actual value</th>'
                 '<th style="width:7%">Result</th><th style="width:11%">Developer</th></tr>')
        for tid, desc, method in rows:
            ok, msg = res.get(f"{cls}.{method}", (None, ""))
            exp = expected.get(tid.split("-")[-1], "")
            values = shown(obs.get((cls, method), []))
            if ok is None:
                actual = "not run"
            elif not ok:
                actual = esc(msg)
            else:
                actual = values or "the expected result (checked with assertTrue/assertFalse, no value to show)"
            result = '<span class="pass">Pass</span>' if ok else ('<span class="fail">Fail</span>' if ok is not None
                                                                  else "–")
            new = "" if method in IT2_TESTS else ' <span class="newtag">new in Iteration 3</span>'
            p.append(f"<tr><td>{tid}{new}</td><td>{esc(desc)}</td><td>{esc(exp)}</td><td>{actual}</td><td>{result}</td>"
                     f"<td>{dev}</td></tr>")
        p.append("</table>")
    p.append("</body></html>")
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("\n".join(p))
    print("written", OUT)


if __name__ == "__main__":
    main()
