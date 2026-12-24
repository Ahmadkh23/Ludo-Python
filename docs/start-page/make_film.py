"""Packs the pictures of the start page animation into the file the game plays (see PythonFilm.java).

  python make_film.py <folder with f0000.png ...> <output .film> [quality]
  python make_film.py <folder with the pictures beside the board> <output .film> <quality> beside

A picture stores only the 40 x 40 tiles that changed. Needs: pip install pillow numpy.
"""
import glob, io, struct, sys
import numpy as np
from PIL import Image

TILE, FPS, LOOP, LIMIT, COUNT = 40, 24, 204, 7, 276
quality = int(sys.argv[3]) if len(sys.argv) > 3 else 86
files = sorted(glob.glob(sys.argv[1] + '/f*.png'))
whole = {0, LOOP}
if sys.argv[4:] == ['beside']:
    # 234 pictures p000 ... and the ones half way between them, h000 ...; a snake can leave at every sixtieth
    FPS, LOOP, COUNT = 30, 0, 468
    files = [f'{sys.argv[1]}/{k}{i:03d}.jpg' for i in range(234) for k in 'ph']
    whole = {0, 60, 120, 276, 336, 396}
assert len(files) == COUNT, len(files)
sent = None
frames = []
for number, name in enumerate(files):
    now = np.asarray(Image.open(name).convert('RGB')).astype(np.int16)
    if now.shape[1] % TILE:
        now = np.pad(now, ((0, 0), (0, -now.shape[1] % TILE), (0, 0)), 'edge')
    h, w, _ = now.shape
    assert w % TILE == 0 and h % TILE == 0, (w, h)
    grid = now.reshape(h // TILE, TILE, w // TILE, TILE, 3).swapaxes(1, 2).reshape(-1, TILE, TILE, 3)
    if number in whole:
        changed = np.arange(len(grid))
        sent = grid.copy()
    else:
        changed = np.where(np.abs(grid - sent).max(axis=(1, 2, 3)) > LIMIT)[0]
        sent[changed] = grid[changed]
    data = b''
    if len(changed):
        per_row = w // TILE if len(changed) == len(grid) else min(24, len(changed))
        rows = -(-len(changed) // per_row)
        sheet = np.zeros((rows * TILE, per_row * TILE, 3), np.uint8)
        for i, t in enumerate(changed):
            y, x = i // per_row * TILE, i % per_row * TILE
            sheet[y:y + TILE, x:x + TILE] = grid[t]
        b = io.BytesIO()
        Image.fromarray(sheet).save(b, 'JPEG', quality=quality, subsampling=0, optimize=True)
        data = b.getvalue()
    frames.append((changed, data))
with open(sys.argv[2], 'wb') as f:
    f.write(struct.pack('>I6H', 0x45504631, w, h, TILE, FPS, LOOP, len(frames)))
    for changed, data in frames:
        f.write(struct.pack('>H', len(changed)) + changed.astype('>u2').tobytes() + struct.pack('>I', len(data)) + data)
print(sys.argv[2], sum(len(d) for _, d in frames) // 1024, 'KB, average tiles', int(np.mean([len(c) for c, _ in frames])), 'of', len(grid))
