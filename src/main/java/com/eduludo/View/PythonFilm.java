package com.eduludo.View;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.BitSet;

/**
 * A film of the Team Python mascot. On the start page it comes in, passes behind the letters and looks over them; beside
 * the board it rests, leaves and comes back at another place. Each has a film for the day and one for the night.
 * <p>
 * To keep the game small, a frame stores only the tiles that differ from the frame before it, packed into one JPEG.
 * Some frames are complete, so playing can begin there: the first one, the first one of the endless part
 * ({@link #loopStart()}) and, beside the board, the first one of every movement. The files are made by {@code docs/start-page/make_film.py}.
 */
final class PythonFilm {

    private static final int MAGIC = 0x45504631; // "EPF1"

    private final int width;
    private final int height;
    private final int tile;
    private final ImageReader reader = ImageIO.getImageReadersByFormatName("jpeg").next();
    private final int framesPerSecond;
    private final int loopStart;
    private final short[][] tiles;
    private final byte[][] pictures;
    private final BufferedImage screen;
    private BufferedImage sheet;
    private final BitSet changed = new BitSet();
    private int position = -1;

    /** The film of the start page. */
    PythonFilm(boolean dark) {
        this("/com/eduludo/assets/start/python-" + (dark ? "dark" : "light") + ".film");
    }

    /** The film beside the board. */
    static PythonFilm beside(boolean dark) {
        return new PythonFilm("/com/eduludo/assets/scene/beside-" + (dark ? "dark" : "light") + ".film");
    }

    private PythonFilm(String name) {
        try (InputStream raw = PythonFilm.class.getResourceAsStream(name)) {
            if (raw == null) {
                throw new IOException("Missing " + name);
            }
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw.readAllBytes()));
            if (in.readInt() != MAGIC) {
                throw new IOException("Not a film: " + name);
            }
            width = in.readUnsignedShort();
            height = in.readUnsignedShort();
            tile = in.readUnsignedShort();
            framesPerSecond = in.readUnsignedShort();
            loopStart = in.readUnsignedShort();
            tiles = new short[in.readUnsignedShort()][];
            pictures = new byte[tiles.length][];
            for (int f = 0; f < tiles.length; f++) {
                tiles[f] = new short[in.readUnsignedShort()];
                for (int i = 0; i < tiles[f].length; i++) {
                    tiles[f][i] = in.readShort();
                }
                pictures[f] = in.readNBytes(in.readInt());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        screen = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    }

    int width() {
        return width;
    }

    int height() {
        return height;
    }

    int framesPerSecond() {
        return framesPerSecond;
    }

    /** Number of pictures. */
    int length() {
        return tiles.length;
    }

    /** From here to the end the film repeats for as long as the start page is open. */
    int loopStart() {
        return loopStart;
    }

    /** The picture that follows {@code frame}. */
    int after(int frame) {
        return frame + 1 < length() ? frame + 1 : loopStart;
    }

    /** The picture at {@code frame}; the same image object is reused for the next call. */
    BufferedImage frame(int frame) {
        if (frame != position) {
            int whole = (width + tile - 1) / tile * ((height + tile - 1) / tile);
            int from = frame;
            while (from > 0 && tiles[from].length < whole) {
                from--; // the last complete picture before it
            }
            if (position >= from && position < frame) {
                from = position + 1;
            }
            for (int f = from; f <= frame; f++) {
                apply(f);
            }
            position = frame;
        }
        return screen;
    }

    /** The tiles that were painted since the last call; tile n is in column n % (width / size). */
    BitSet takeChanges() {
        BitSet result = (BitSet) changed.clone();
        changed.clear();
        return result;
    }

    int tileSize() {
        return tile;
    }

    private void apply(int f) {
        if (tiles[f].length == 0) {
            return;
        }
        // straight from memory: ImageIO.read would write a temporary file for every picture
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(pictures[f]))) {
            reader.setInput(in, true, true);
            int usedWidth = reader.getWidth(0);
            int usedHeight = reader.getHeight(0);
            if (sheet == null || sheet.getWidth() < usedWidth || sheet.getHeight() < usedHeight) {
                sheet = new BufferedImage(Math.max(usedWidth, sheet == null ? 0 : sheet.getWidth()),
                        Math.max(usedHeight, sheet == null ? 0 : sheet.getHeight()), BufferedImage.TYPE_3BYTE_BGR);
            }
            ImageReadParam param = reader.getDefaultReadParam();
            param.setDestination(sheet); // one picture for the whole film: a new one per frame costs much memory
            reader.read(0, param);
            byte[] from = ((DataBufferByte) sheet.getRaster().getDataBuffer()).getData(); // blue, green, red
            int[] to = ((DataBufferInt) screen.getRaster().getDataBuffer()).getData();
            int sheetWidth = sheet.getWidth();
            int perRow = usedWidth / tile;
            int columns = (width + tile - 1) / tile;
            for (int i = 0; i < tiles[f].length; i++) {
                changed.set(tiles[f][i]);
                int x = tiles[f][i] % columns * tile;
                int y = tiles[f][i] / columns * tile;
                int across = Math.min(tile, screen.getWidth() - x);
                int down = Math.min(tile, screen.getHeight() - y);
                for (int r = 0; r < down; r++) {
                    int p = ((i / perRow * tile + r) * sheetWidth + i % perRow * tile) * 3;
                    int q = (y + r) * screen.getWidth() + x;
                    for (int c = 0; c < across; c++, p += 3) {
                        to[q + c] = (from[p + 2] & 255) << 16 | (from[p + 1] & 255) << 8 | from[p] & 255;
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
