"""Builds the ONE continued Scrum report (Exercise 6 section 4: "the same file, continued with the current
iteration") from the Iteration 1 Scrum workbook: its table keeps the Iteration 1 rows as submitted and goes on
with the Iteration 2 and Iteration 3 rows. A second sheet lists the sprint dates, roles and results.

Usage: python make_scrum_all.py <iteration1_scrumReport_python.xlsx> <iteration2_scrumReport_python.xlsx> <out.xlsx>
"""
import math
import re
import sys
import zipfile
from xml.sax.saxutils import escape

import importlib.util
import os

SRC1, SRC2, DST = sys.argv[1], sys.argv[2], sys.argv[3]

spec = importlib.util.spec_from_file_location("s3", os.path.join(os.path.dirname(__file__), "make_scrum3.py"))
# make_scrum3 reads sys.argv at import time: give it harmless values and skip its file writing
_argv = sys.argv
sys.argv = ["x", SRC2, os.devnull]
src3 = open(spec.origin, encoding="utf-8").read().split("\nwith zipfile.ZipFile(SRC)")[0]
s3 = {}
exec(compile(src3, spec.origin, "exec"), s3)
sys.argv = _argv
BACKLOG3 = s3["BACKLOG"]

PRIORITY = {"High": "P1", "Medium": "P2", "Low": "P3"}


def tidy(text):
    """'DONE — x' -> 'Done: x'; 'DONE' -> 'Done.'"""
    text = text.replace("walkthough", "walkthrough").replace("completed.walk", "completed. Walk")
    text = re.sub(r"^DONE\s*—\s*", "Done: ", text.strip())
    text = re.sub(r"^DONE$", "Done.", text)
    text = re.sub(r"^NOT IN THIS ITERATION\s*—\s*", "Not in this iteration: ", text)
    return text if text.endswith(".") else text + "."


def status_of(text):
    t = text.upper()
    if t.startswith("NOT IN THIS ITERATION"):
        return "Not in this iteration"
    if t.startswith("NOT STARTED"):
        return "Not started"
    if t.startswith("IN PROGRESS") or t.startswith("TO DO") or t.startswith("PARTIAL"):
        return "In progress"
    return "Completed"


def read_rows(path, sheet):
    with zipfile.ZipFile(path) as z:
        xml = z.read(sheet).decode("utf-8")
    rows = {}
    for r, body in re.findall(r'<row r="(\d+)"[^>]*>(.*?)</row>', xml, re.S):
        cells = {}
        for col, txt in re.findall(r'<c r="([A-Z]+)\d+"[^>]*>(?:<is>)?<t[^>]*>(.*?)</t>', body, re.S):
            cells[col] = (txt.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                          .replace("&quot;", '"').replace("&apos;", "'"))
        rows[int(r)] = cells
    return rows


def short(text, limit=110):
    text = text.strip().rstrip(".")
    return text if len(text) <= limit else text[:limit].rsplit(" ", 1)[0] + "…"


# ------------------------------------------------------------------ Iteration 2 rows (from the Iteration 2 file)
it2 = read_rows(SRC2, "xl/worksheets/sheet1.xml")
rows2 = []
for r in sorted(it2):
    c = it2[r]
    if r < 5 or "A" not in c:
        continue
    task_id = c["A"].split(" ")[0]
    status = status_of(c.get("G", ""))
    note = c.get("G", "")
    if task_id == "T2.11":
        status = "Completed"
        note = ("Submitted on time: iteration2_python.zip with the EXE (Java bundled) and the JAR, the system report, "
                "the design patterns document and the Scrum report.")
    if task_id == "T2.15":
        status = "Completed"
        note = ("Every finished game is written to history.csv in the course format; that file is the export "
                "(it opens in Excel). Completed in Iteration 3 with safe writes and pending results (T3.5).")
    role = c.get("E", "")
    extra = c.get("I", "")
    # Open items of the Iteration 2 file, closed with what really happened (no second-computer run was recorded).
    extra = re.sub(r"Before the deadline: run the ZIP on a second computer.*$",
                   "The second-computer run was not recorded; the Product Owner accepted the submitted increment.", extra)
    extra = extra.replace("Product Owner to confirm whether this file meets the course meaning of “export”.",
                          "The Product Owner accepted history.csv as the export.")
    extra = re.sub(r"Product Owner to accept\.?$", "Accepted by the Product Owner.", extra.strip())
    notes = f"{role}. {tidy(note)} Evidence: {c.get('H', '')}. {extra}".replace("..", ".").strip()
    rows2.append(("Iteration02", f"{c['A']} - {short(c.get('B', ''))}", PRIORITY.get(c.get("C", ""), "P2"),
                  "Developer", c.get("D", ""), status, notes))
rows2.append(("Iteration02", "Prepare and verify the Iteration 2 Scrum report", "P2", "Scrum master", "Omar Ahmad",
              "Completed", "Scrum Master, also Developer. Statuses checked against the repository and the test "
              "results (227/227 JUnit tests) before submission."))
rows2.append(("Iteration02", "Review priorities and accept the Iteration 2 increment", "P2", "Product owner",
              "Ahmad Khawalid", "Completed", "Product Owner, also Developer. Priorities set at sprint planning; the "
              "increment (save/resume, statistics, undo/redo, JUnit 5) was accepted and submitted."))

# ------------------------------------------------------------------ Iteration 3 rows
rows3 = []
for (tid, story, prio, owner, role, trace, done, evidence, note) in BACKLOG3:
    status = status_of(done)
    notes = f"{role}. {tidy(done)} Trace: {trace}. Evidence: {evidence}. {note}".replace("..", ".")
    rows3.append(("Iteration03", f"{tid} - {short(story)}", PRIORITY.get(prio, "P2"), "Developer", owner, status,
                  notes))
rows3.append(("Iteration03", "Prepare and verify the Iteration 3 Scrum report (this file, continued)", "P2",
              "Scrum master", "Mohamad Amara", "Completed",
              "Scrum Master / Lead Developer. One Scrum file for the whole project: Iteration 1 rows as submitted, "
              "then Iteration 2 and Iteration 3. Statuses checked against the repository and the final build."))
rows3.append(("Iteration03", "Sprint review: check the increment against the SRS and Exercise 6 before submission", "P1",
              "Scrum master", "Mohamad Amara", "Completed",
              "Scrum Master with the whole team, 19 Dec 2026. The code, the test results and the four documents were "
              "checked requirement by requirement; every finding (FR-1.3, 1.7, 3.6, 4.4, 4.6, 5.3, 6.3, 8.3, 8.4, 8.5, "
              "10.3, 10.4, 11.3, 12.2, NFR-08 and the documents) was fixed with a test (T3.15). A second review on 20 Dec "
              "(FR-1.5, 10.1, 11.3, the questions file and the tests document) was fixed the same way. Open items for the "
              "release: NFR-07 user test (T3.13) and the run on a second computer (NFR-11)."))
rows3.append(("Iteration03", "Sprint retrospective", "P2", "Scrum master", "Mohamad Amara", "Completed",
              "Scrum Master with the whole team, 19 Dec 2026. Went well: every SRS rule has a JUnit test and the "
              "build stops on any failure; the reviews found real gaps early. To improve: check the SRS screen "
              "descriptions (3.1.1) against the screens at sprint start, not only the FR list; keep the test counts in "
              "the documents generated from the build; plan the NFR-07 user test and the second-computer run "
              "(NFR-11) as sprint tasks with dates."))
rows3.append(("Iteration03", "Record changes to the SDP plan", "P3", "Scrum master", "Mohamad Amara", "Completed",
              "Dates: the SDP (5.1) planned Iteration 3 for 14 Dec 2026 – 10 Jan 2027; the sprint followed the "
              "Exercise 6 dates (7–20 Dec). Strategy, Observer and Factory are documented in docs/ARCHITECTURE.md "
              "(section 2). The user manual, release notes and tagged release (SDP 5.2) move to the final release; "
              "README.md and the in-game How to play are the user documentation of this iteration."))
rows3.append(("Iteration03", "Review priorities and accept the Iteration 3 increment", "P2", "Product owner",
              "Omar Ahmad", "Completed",
              "Product Owner. Priorities: questions in a database, tests document and computer levels first (P1); "
              "FR-12.1 profiles (Low) last. Acceptance checked against the SRS check list "
              "(docs/SRS_ITERATION_CHECK.md) and the system report cases 1-58."))

# ------------------------------------------------------------------ write the workbook
with zipfile.ZipFile(SRC1) as z:
    files = {n: z.read(n) for n in z.namelist() if not n.startswith("__MACOSX")}

sheet = files["xl/worksheets/sheet1.xml"].decode("utf-8")
head, rest = sheet.split("<sheetData>", 1)
data, tail = rest.split("</sheetData>", 1)
old = re.findall(r'<row r="(\d+)"[^>]*>.*?</row>|<row r="(\d+)"[^>]*/>', data, re.S)
row_xml = re.findall(r'(<row r="(\d+)"[^>]*>.*?</row>)', data, re.S)
keep = [x for x, n in row_xml if int(n) <= 25]          # header + Iteration 1 rows exactly as submitted
assert len(keep) == 25, len(keep)

WRAP_CHARS = 60  # column G width in characters


def height(notes, task):
    lines = max(math.ceil(len(notes) / WRAP_CHARS), math.ceil(len(task) / 40), 1)
    return max(22.5, 14.5 * lines + 6)


def c(ref, style, text):
    return f'<c r="{ref}" s="{style}" t="inlineStr"><is><t xml:space="preserve">{escape(text)}</t></is></c>'


new_rows = []
r = 26
for values in rows2 + rows3:
    styles = [6, 7, 6, 6, 6, 6, 7]
    cells = "".join(c(f"{col}{r}", st, v) for col, st, v in zip("ABCDEFG", styles, values))
    new_rows.append(f'<row r="{r}" ht="{height(values[6], values[1]):.1f}" customHeight="1">{cells}</row>')
    r += 1
last = r - 1
blank = []
for b in range(r, r + 20):
    blank.append(f'<row r="{b}" ht="22.5" customHeight="1">'
                 + "".join(f'<c r="{col}{b}" s="{1 if col not in "BG" else 2}" t="n"></c>' for col in "ABCDEFG")
                 + "</row>")
head = re.sub(r'<dimension ref="[^"]*"/>', f'<dimension ref="A1:G{r + 19}"/>', head)
head = head.replace('topLeftCell="A10"', 'topLeftCell="A2"').replace('activeCell="G14" sqref="G14"',
                                                                      'activeCell="A2" sqref="A2"')
files["xl/worksheets/sheet1.xml"] = (head + "<sheetData>" + "".join(keep + new_rows + blank) + "</sheetData>"
                                     + tail).encode("utf-8")
table = files["xl/tables/table1.xml"].decode("utf-8")
files["xl/tables/table1.xml"] = re.sub(r'ref="A1:G\d+"', f'ref="A1:G{last}"', table).encode("utf-8")

# Sheet 2: sprints, roles and results
SPRINTS = [
    ("Iteration", "Dates", "Product Owner", "Scrum Master", "Sprint goal", "Result"),
    ("Iteration01", "2 – 15 Nov 2026 (Exercise 4)", "Kasem Hilf", "Ahmad Khawalid",
     "MVC game: setup, board, dice, legal moves, turns; first runnable JAR",
     "Done; 134 automated tests, 9 Swing checks; JAR run on a second computer (08/11/2026). Grade 97."),
    ("Iteration02", "16 Nov – 6 Dec 2026 (Exercise 5)", "Ahmad Khawalid", "Omar Ahmad",
     "Save/resume (Memento), statistics (Template Method, Adapter), undo/redo (Command), JUnit 5 + coverage",
     "Done; 227 JUnit tests, logic coverage 95.6%; submitted with EXE and JAR."),
    ("Iteration03", "7 – 20 Dec 2026 (Exercise 6)", "Omar Ahmad", "Mohamad Amara",
     "Questions in a database (SQLite), computer levels, tests document (white-box, black-box, unit), "
     "all SRS rules, 40 questions",
     "Done; see rows T3.1–T3.15 and the system report. NFR-07 user test planned for the final release."),
    ("", "", "", "", "", ""),
    ("Planning note", "The SDP (5.1) planned Iteration 3 for 14 Dec 2026 – 10 Jan 2027; the sprint was moved to "
     "the Exercise 6 dates (published 7 Dec, due 20 Dec 2026).", "", "", "", ""),
]
sx = []
for i, vals in enumerate(SPRINTS, start=1):
    st = [5] * 6 if i == 1 else [6, 7, 6, 6, 7, 7]
    if not any(vals):
        continue
    ht = 22.5 if i == 1 else max(22.5, 14.5 * max(math.ceil(len(v) / 34) for v in vals) + 6)
    sx.append(f'<row r="{i}" ht="{ht:.1f}" customHeight="1">'
              + "".join(c(f"{col}{i}", s, v) for col, s, v in zip("ABCDEF", st, vals) if v) + "</row>")
sheet2 = ('<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
          '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">'
          '<sheetViews><sheetView workbookViewId="0"/></sheetViews><sheetFormatPr defaultRowHeight="14"/>'
          '<cols><col min="1" max="1" width="14" customWidth="1"/><col min="2" max="2" width="30" customWidth="1"/>'
          '<col min="3" max="4" width="17" customWidth="1"/><col min="5" max="6" width="48" customWidth="1"/></cols>'
          '<sheetData>' + "".join(sx) + '</sheetData></worksheet>')
files["xl/worksheets/sheet2.xml"] = sheet2.encode("utf-8")

wb = files["xl/workbook.xml"].decode("utf-8")
wb = wb.replace('name="Sheet1"', 'name="Scrum Report"')
wb = re.sub(r'(<sheet [^>]*r:id="rId1"\s*/>)',
            r'\1<sheet xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" '
            r'name="Sprints and roles" sheetId="2" state="visible" r:id="rId99"/>', wb)
files["xl/workbook.xml"] = wb.encode("utf-8")
rels = files["xl/_rels/workbook.xml.rels"].decode("utf-8")
rels = rels.replace("</Relationships>",
                    '<Relationship Id="rId99" Type="http://schemas.openxmlformats.org/officeDocument/2006/'
                    'relationships/worksheet" Target="worksheets/sheet2.xml"/></Relationships>')
files["xl/_rels/workbook.xml.rels"] = rels.encode("utf-8")
ct = files["[Content_Types].xml"].decode("utf-8")
if "/xl/worksheets/sheet2.xml" not in ct:
    ct = ct.replace("</Types>", '<Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/'
                    'vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>')
files["[Content_Types].xml"] = ct.encode("utf-8")

with zipfile.ZipFile(DST, "w", zipfile.ZIP_DEFLATED) as z:
    for name in ["[Content_Types].xml"] + [n for n in files if n != "[Content_Types].xml"]:
        z.writestr(name, files[name])
print(f"{DST}: Iteration 1 rows 2-25 kept, {len(rows2)} Iteration 2 rows, {len(rows3)} Iteration 3 rows "
      f"(table A1:G{last})")
