"""Records the lines of the snakes, one voice per colour and one for the big python (Kokoro-82M, Apache 2.0, offline).

  python make_voices.py <folder with kokoro-v1.0.onnx and voices-v1.0.bin> <project folder> <output folder> [part parts]

Needs: pip install kokoro-onnx scipy. A clip that already exists is kept, so an interrupted run can go on.
Output: <colour or python>/<first ten bytes of SHA-256 of the line>.wav, 22,050 Hz mono, 8-bit mu-law (half the size of PCM).
"""
import hashlib, os, re, struct, sys
import numpy as np

TEAMS = {'red': ('am_puck', .80), 'green': ('af_heart', .86), 'yellow': ('af_bella', .84), 'blue': ('bm_george', 1.0)}
PYTHON = ('am_fenrir', 1.0)
# Real recordings, the same for every colour.
RECORDED = {"FBI, open up!", "I'm freeeeeeeeee!", "OOF!", "*whistles*", "NOOO!"}
# How the voice should read lines that are written in a special way.
SAY = {
    "Who keeps rolling 1s?": "Who keeps rolling ones?", "3 BIG squares.": "Three, big, squares.",
    "Is MVC a dance move?": "Is M V C a dance move?", "Model, View, Cha-cha-cha!": "Model, view, cha cha cha!",
    "git push me forward!": "Git push me forward!", "git push --force!": "Git push, force!",
    "I guessed C. Always C.": "I guessed C. Always, C.", "I see a ? square...": "I see a question square...",
    "143 of them. All green!": "A hundred and forty three of them. All green!",
    "What's 6 + 6?": "What's six plus six?", "...okay, a little scared.": "Okay, a little scared.",
    "...yes.": "Yes.", "...it's a good plan.": "It's a good plan.", "...okay, that was good.": "Okay, that was good.",
    "QA says I'm buggy.": "Q A says I'm buggy.", "QA says that about everyone.": "Q A says that about everyone.",
    "I should have studied QA.": "I should have studied Q A.", "QA approved it.": "Q A approved it.",
    "Hmm...": "Hmmm.", "Zzz...": "Zzzzz. Zzzzz.", "Must... reach... home.": "Must. Reach. Home.",
    "Ctrl+Z my last move, please.": "Control Z my last move, please.", "Ctrl+Z! Ctrl+Z!": "Control Z! Control Z!",
    "Ctrl+Alt+DELETE!": "Control, Alt, Delete!", "I'm a 10x piece.": "I'm a ten x piece.",
    "Wheee!": "Wheeee!", "Not them, ME!": "Not them, me!", "I was SO close!": "I was so close!",
    "OUCH!": "Ouch!", "AAAH!": "Aaah!", "WAAA!": "Waaah!", "AAAAAH!": "Aaaaah!", "Nooo! Not again!": "Nooo! Not again!",
    "This is MY square now!": "This is my square now!", "And STAY down!": "And stay down!",
    "404: defence not found.": "Four oh four. Defence not found.", "The JVM disagrees.": "The J V M disagrees.",
    "Noooo, buddy!": "Nooo, buddy!", "F in the chat.": "F, in the chat.", "Rude!!": "Rude!", "Unfair!!": "Unfair!",
    "Step 1: don't get captured.": "Step one. Don't get captured.",
}
RATE = 22050


def lines(project):
    s = open(project + '/src/main/java/com/eduludo/View/BoardCanvas.java', encoding='utf-8').read()
    body = s[s.index('CASTLE_EXIT_LINES = '):s.index('private String pick(')]
    return list(dict.fromkeys(re.findall(r'"([^"]*)"', body)))


def snake_lines(project):
    """The lines of SnakeLines.java: (speaker, line); the speaker is a colour or python."""
    s = open(project + '/src/main/java/com/eduludo/View/SnakeLines.java', encoding='utf-8').read()
    s = s[s.index('PYTHON_WELCOME'):]
    text = r'"((?:[^"\\]|\\.)*)"'
    found = [('python', t) for body in re.findall(r'PYTHON_\w+ = \{(.*?)\};', s, re.S) for t in re.findall(text, body)]
    found += [('python', t) for t in re.findall(r'PlayerColor\.\w+, ' + text, s)]
    for team, body in re.findall(r'add\(PlayerColor\.(\w+), When\.\w+,(.*?)\);\n', s, re.S):
        found += [(team.lower(), t) for t in re.findall(text, body)]
    return list(dict.fromkeys(found))


def file_name(line):
    return hashlib.sha256(line.encode()).digest()[:10].hex() + '.wav'


def finish(a, sr, target=.13):
    """Same loudness for every clip, no silence around it, soft start and end."""
    from scipy.signal import butter, resample_poly, sosfilt
    a = sosfilt(butter(2, 70, 'highpass', fs=sr, output='sos'), np.asarray(a, dtype=np.float64))
    if sr != RATE:
        g = np.gcd(sr, RATE)
        a = resample_poly(a, RATE // g, sr // g)
    loud = np.where(np.abs(a) > .024 * np.abs(a).max())[0]
    a = a[max(0, loud[0] - int(.03 * RATE)): loud[-1] + int(.12 * RATE)]
    level = np.abs(a) > .05 * np.abs(a).max()
    a = a * (target / np.sqrt((a[level] ** 2).mean()))
    a = np.where(np.abs(a) > .6, np.sign(a) * (.6 + .35 * np.tanh((np.abs(a) - .6) / .35)), a)
    i, o = int(.012 * RATE), min(int(.09 * RATE), len(a) // 4)
    a[:i] *= np.linspace(0, 1, i)
    a[-o:] *= np.cos(np.linspace(0, np.pi / 2, o)) ** 2
    return a


def save_mulaw(path, a):
    x = np.clip(np.round(a * 32767), -32635, 32635).astype(np.int32)
    sign = np.where(x < 0, 0x80, 0)
    m = np.abs(x) + 132
    exponent = np.floor(np.log2(m)).astype(np.int32) - 7
    data = (~(sign | (exponent << 4) | ((m >> (exponent + 3)) & 15)) & 0xFF).astype(np.uint8).tobytes()
    pad = b'\0' * (len(data) % 2)
    fmt = struct.pack('<HHIIHHH', 7, 1, RATE, RATE, 1, 8, 0)
    body = b'WAVEfmt ' + struct.pack('<I', len(fmt)) + fmt + b'fact' + struct.pack('<II', 4, len(data)) \
        + b'data' + struct.pack('<I', len(data)) + data + pad
    with open(path + '.part', 'wb') as f:
        f.write(b'RIFF' + struct.pack('<I', len(body)) + body)
    os.replace(path + '.part', path)


def main():
    model, project, out = sys.argv[1:4]
    part, parts = (int(sys.argv[4]), int(sys.argv[5])) if len(sys.argv) > 5 else (0, 1)
    import onnxruntime
    from kokoro_onnx import Kokoro
    options = onnxruntime.SessionOptions()
    options.intra_op_num_threads = max(1, (os.cpu_count() or 4) // 2 // parts)
    kokoro = Kokoro.from_session(onnxruntime.InferenceSession(model + '/kokoro-v1.0.onnx', options,
                                 providers=['CPUExecutionProvider']), model + '/voices-v1.0.bin')
    spoken = [t for t in lines(project) if t not in RECORDED]
    unknown = [t for t in SAY if t not in spoken]
    assert not unknown, unknown
    snakes = snake_lines(project)
    own = set(snakes)
    jobs = ([(team, t) for t in spoken for team in TEAMS] + snakes)[part::parts]
    for n, (team, t) in enumerate(jobs):
        os.makedirs(f'{out}/{team}', exist_ok=True)
        path = f'{out}/{team}/{file_name(t)}'
        if not os.path.exists(path):
            voice, speed = PYTHON if team == 'python' else TEAMS[team]
            say = SAY.get(t, t)
            if (team, t) in own and t not in spoken:  # the short lines of the snakes are a little faster
                speed = max(speed, .9)
                say = t.replace('EduLudo', 'Edu Ludo').replace('Wheee', 'Wheeee')
            a, sr = kokoro.create(say, voice=voice, speed=speed, lang='en-gb' if voice[0] == 'b' else 'en-us')
            save_mulaw(path, finish(a, sr))
        if n % 25 == 0:
            print(f'part {part}: {n}/{len(jobs)}', flush=True)
    print(f'part {part}: done')


if __name__ == '__main__':
    main()
