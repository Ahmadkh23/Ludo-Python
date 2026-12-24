package com.eduludo.persistence;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameSnapshot;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.QuestionHelp;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.Model.SquareType;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Keeps the saved game as a readable JSON file ({@code saved-game.json} in the data folder).
 * The file is written to a temporary file first and then moved into place, so a crash while saving
 * never leaves half a file behind.
 */
public final class JsonSavedGameRepository implements SavedGameRepository {

    private final Path file;

    public JsonSavedGameRepository(Path file) {
        this.file = file;
    }

    @Override
    public void save(GameSnapshot snapshot) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, MiniJson.write(toJson(snapshot)), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("The game could not be saved: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<GameSnapshot> load() {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("The saved game could not be read: " + e.getMessage(), e);
        }
        try {
            return Optional.of(fromJson(MiniJson.parse(text)));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("The saved game file is damaged: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean exists() {
        return Files.exists(file);
    }

    @Override
    public void delete() {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException("The saved game could not be deleted: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------ JSON mapping

    static Map<String, Object> toJson(GameSnapshot s) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", s.version());
        root.put("difficulty", s.difficulty().name());
        root.put("startedAtMillis", s.startedAtMillis());
        root.put("elapsedSeconds", s.elapsedSeconds());
        root.put("currentPlayer", s.currentPlayer());
        root.put("consecutiveSixes", s.consecutiveSixes());
        root.put("extraTurnOwed", s.extraTurnOwed());
        root.put("bonusRollPending", s.bonusRollPending());
        root.put("bonusRollActive", s.bonusRollActive());
        List<Object> players = new ArrayList<>();
        for (GameSnapshot.PlayerState p : s.players()) {
            Map<String, Object> seat = new LinkedHashMap<>();
            seat.put("name", p.name());
            seat.put("color", p.color().name());
            seat.put("computer", p.computer());
            seat.put("skipNextTurn", p.skipNextTurn());
            seat.put("turnsToMiss", p.turnsToMiss());
            seat.put("positions", new ArrayList<Object>(p.positions()));
            players.add(seat);
        }
        root.put("players", players);
        root.put("finishOrder", new ArrayList<Object>(s.finishOrder().stream().map(Enum::name).toList()));
        List<Object> squares = new ArrayList<>();
        for (GameSnapshot.SpecialSquare sq : s.specialSquares()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("row", sq.row());
            m.put("col", sq.col());
            m.put("type", sq.type().name());
            m.put("level", sq.level() == null ? null : sq.level().name());
            squares.add(m);
        }
        root.put("specialSquares", squares);
        root.put("aiLevel", s.aiLevel().name());
        root.put("askedQuestionIds", new ArrayList<Object>(s.askedQuestionIds()));
        Map<String, Object> help = new LinkedHashMap<>();
        help.put("seconds", s.questionHelp().seconds());
        help.put("fiftyFifty", s.questionHelp().fiftyFifty());
        help.put("used", new ArrayList<Object>(s.questionHelp().used().stream().map(Enum::name).toList()));
        root.put("questionHelp", help);
        return root;
    }

    static GameSnapshot fromJson(Object json) {
        Map<?, ?> root = map(json);
        List<GameSnapshot.PlayerState> players = new ArrayList<>();
        for (Object o : list(root.get("players"))) {
            Map<?, ?> seat = map(o);
            List<Integer> positions = new ArrayList<>();
            for (Object pos : list(seat.get("positions"))) {
                positions.add(toInt(pos));
            }
            players.add(new GameSnapshot.PlayerState(string(seat.get("name")),
                    PlayerColor.valueOf(string(seat.get("color"))), bool(seat.get("computer")),
                    bool(seat.get("skipNextTurn")), positions,
                    seat.get("turnsToMiss") == null ? 0 : toInt(seat.get("turnsToMiss"))));
        }
        List<PlayerColor> finishOrder = new ArrayList<>();
        for (Object c : list(root.get("finishOrder"))) {
            finishOrder.add(PlayerColor.valueOf(string(c)));
        }
        List<GameSnapshot.SpecialSquare> squares = new ArrayList<>();
        for (Object o : list(root.get("specialSquares"))) {
            Map<?, ?> m = map(o);
            Object level = m.get("level");
            squares.add(new GameSnapshot.SpecialSquare(toInt(m.get("row")), toInt(m.get("col")),
                    SquareType.valueOf(string(m.get("type"))),
                    level == null ? null : QuestionLevel.valueOf(string(level))));
        }
        List<Integer> asked = new ArrayList<>();
        if (root.get("askedQuestionIds") != null) {
            for (Object id : list(root.get("askedQuestionIds"))) {
                asked.add(toInt(id));
            }
        }
        return new GameSnapshot(toInt(root.get("version")), Difficulty.valueOf(string(root.get("difficulty"))),
                toLong(root.get("startedAtMillis")), toLong(root.get("elapsedSeconds")),
                toInt(root.get("currentPlayer")), toInt(root.get("consecutiveSixes")),
                bool(root.get("extraTurnOwed")), bool(root.get("bonusRollPending")),
                bool(root.get("bonusRollActive")), players, finishOrder, squares,
                root.get("aiLevel") == null ? null : com.eduludo.Model.ai.AiLevel.valueOf(string(root.get("aiLevel"))),
                asked, help(root.get("questionHelp")));
    }

    /** The question extras; a save from before they existed has none. */
    private static QuestionHelp help(Object json) {
        if (json == null) {
            return QuestionHelp.NONE;
        }
        Map<?, ?> m = map(json);
        List<PlayerColor> used = new ArrayList<>();
        for (Object c : list(m.get("used"))) {
            used.add(PlayerColor.valueOf(string(c)));
        }
        return new QuestionHelp(toInt(m.get("seconds")), bool(m.get("fiftyFifty")), used);
    }

    private static Map<?, ?> map(Object o) {
        if (o instanceof Map<?, ?> m) {
            return m;
        }
        throw new IllegalArgumentException("expected an object");
    }

    private static List<?> list(Object o) {
        if (o instanceof List<?> l) {
            return l;
        }
        throw new IllegalArgumentException("expected a list");
    }

    private static String string(Object o) {
        if (o instanceof String s) {
            return s;
        }
        throw new IllegalArgumentException("expected text");
    }

    private static boolean bool(Object o) {
        if (o instanceof Boolean b) {
            return b;
        }
        throw new IllegalArgumentException("expected true or false");
    }

    private static long toLong(Object o) {
        if (o instanceof Long l) {
            return l;
        }
        throw new IllegalArgumentException("expected a whole number");
    }

    private static int toInt(Object o) {
        long value = toLong(o);
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("number out of range");
        }
        return (int) value;
    }
}
