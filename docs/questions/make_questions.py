"""Builds the Iteration 3 questions file and the game's built-in question bank.

    python docs/questions/make_questions.py <Iteration 1 questions_python.xlsx> <output questions_python.xlsx>

* questions_python.xlsx: the Iteration 1 file (ids 37-42) plus the 34 new questions (ids 43-76) = 40 questions,
  same columns and style.
* src/main/resources/com/eduludo/questions-default.json: the 34 new questions are added to the built-in bank that
  fills the SQLite database on the first start.
"""
import json
import os
import re
import sys
import zipfile
from xml.sax.saxutils import escape

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from new_questions_iteration3 import Q, REPLACE  # noqa: E402

SRC, DST = sys.argv[1], sys.argv[2]
BANK = os.path.join(HERE, "..", "..", "src", "main", "resources", "com", "eduludo", "questions-default.json")
LETTERS = "ABCD"

# ---------------------------------------------------------------- game bank
bank = json.load(open(BANK, encoding="utf-8"))
bank = [q for q in bank if q["id"] < 43]  # idempotent: replace earlier runs
for (qid, topic, level, text, options, correct, *_rest) in REPLACE:  # Iteration 1 ids 39 and 41
    for q in bank:
        if q["id"] == qid:
            q.update({"level": level, "topic": topic, "text": text, "options": options,
                      "correct": LETTERS.index(correct)})
for (qid, topic, level, text, options, correct, *_rest) in Q:
    bank.append({"id": qid, "level": level, "topic": topic, "text": text, "options": options,
                 "correct": LETTERS.index(correct)})
with open(BANK, "w", encoding="utf-8", newline="\n") as f:
    json.dump(bank, f, ensure_ascii=False, indent=2)
    f.write("\n")

# ---------------------------------------------------------------- Excel file
files = {}
with zipfile.ZipFile(SRC) as z:
    for name in z.namelist():
        files[name] = z.read(name)
sheet = files["xl/worksheets/sheet1.xml"].decode("utf-8")


def cell(ref, style, value):
    return f'<c r="{ref}" s="{style}" t="inlineStr"><is><t xml:space="preserve">{escape(value)}</t></is></c>'


rows = []
for i, (qid, topic, level, text, options, correct, why, course, source, url) in enumerate(Q):
    r = 8 + i
    values = [str(qid), topic, level, text, *options, correct, why, "Course topic (Exercise 6 list): " + course,
              source, url]
    cells = "".join(cell(f"{chr(65 + c)}{r}", 8 if c == 8 else 7, v) for c, v in enumerate(values))
    rows.append(f'<row r="{r}" ht="142.5" customHeight="1">{cells}</row>')
last = 8 + len(Q) - 1
note_row = last + 2
note = ("40 questions, each with four choices and one correct answer (column I). IDs 37-42 (architecture) are from "
        "Iteration 1 (39 and 41 replaced in Iteration 3 by course-book patterns); IDs 43-76 were added in Iteration 3 and cover the topics of Exercise 6: development methods, "
        "requirements, reviews, architecture, testing and maintenance. The same questions are in the game's SQLite "
        "database (eduludo.db, table questions), where the correct answer is stored encrypted.")
# replace the rows of ids 39 and 41 (rows 4 and 6 of the Iteration 1 file)
for (qid, topic, level, text, options, correct, why, course, source, url) in REPLACE:
    r = qid - 35
    values = [str(qid), topic, level, text, *options, correct, why, "Course topic (Exercise 6 list): " + course,
              source, url]
    new = "".join(cell(f"{chr(65 + c)}{r}", 8 if c == 8 else 7, v) for c, v in enumerate(values))
    sheet = re.sub(rf'(<row r="{r}"[^>]*>).*?(</row>)', lambda m: m.group(1) + new + m.group(2), sheet, count=1,
                   flags=re.S)
head = sheet[:sheet.index('<row r="8">')]
tail = sheet[sheet.index("</sheetData>"):]
head = head.replace("<t>Architecture</t>", "<t>Topic</t>")
body = "".join(rows) + f'<row r="{note_row}"><c r="D{note_row}" s="10" t="inlineStr"><is><t>{escape(note)}</t></is></c></row>'
body += f'<row r="{note_row + 1}"></row>'
sheet = head + body + tail
sheet = re.sub(r'<dimension ref="[^"]+"', f'<dimension ref="A1:M{note_row + 1}"', sheet)
sheet = sheet.replace('<mergeCell ref="D9:J10" />', f'<mergeCell ref="D{note_row}:J{note_row + 1}" />')
sheet = sheet.replace("<pageSetUpPr />", "<pageSetUpPr />")
files["xl/worksheets/sheet1.xml"] = sheet.encode("utf-8")
with zipfile.ZipFile(DST, "w", zipfile.ZIP_DEFLATED) as z:
    for name, data in files.items():
        z.writestr(name, data)

levels = {}
for q in bank:
    levels[q["level"]] = levels.get(q["level"], 0) + 1
print(f"bank: {len(bank)} questions {levels}; Excel: rows 2-{last} = {last - 1} questions")
