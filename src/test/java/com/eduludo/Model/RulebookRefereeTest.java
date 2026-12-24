package com.eduludo.Model;

import com.eduludo.Model.dice.DiceRoll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An independent referee: it knows the rules of the assignment (Ludo Project.pdf) in its own words, watches complete
 * games from outside and checks every roll, move, capture, question, surprise and turn change. It counts how often
 * each rule was seen; a rule that never came up is a failure too. The counts are written to build/rules-proof.txt.
 */
class RulebookRefereeTest {

    private static final int GAMES_PER_SETUP = 40;
    private final Map<String, Integer> seen = new TreeMap<>();

    private void rule(String name, boolean ok, String detail) {
        assertTrue(ok, name + " - " + detail);
        seen.merge(name, 1, Integer::sum);
    }

    // ------------------------------------------------------------------ the routes, read from the pictures

    /** Walks red's route square by square, turning only at the arrows drawn in the pictures on page 2. */
    private static List<Cell> redRoute(int rings) {
        List<Cell> route = new ArrayList<>();
        int size = 15 + 2 * rings;
        int r = rings == 0 ? 6 : 0;
        int c = rings == 0 ? 1 : 0;
        for (int ring = 0; ring < rings; ring++) {
            int far = size - 1 - ring;
            route.add(new Cell(r, c));
            while (r != 7 + ring || c != ring) { // this ring's arrow
                if (r == ring && c < far) c++;
                else if (c == far && r < far) r++;
                else if (r == far && c > ring) c--;
                else r--;
                route.add(new Cell(r, c));
            }
            c++; // the arrow points right, to the next track
        }
        // Clockwise around the cross, starting at the classic start square (6,1).
        String around = "RRRR/UUUUURRDDDDD\\RRRRRDDLLLLL<DDDDDLLUUUUU>LLLLLUUR";
        int position = rings == 0 ? 0 : around.length() - 1; // from a ring the cross is entered one square earlier
        for (int i = 0; ; i++) {
            route.add(new Cell(r, c));
            if (r == 7 + rings && c == rings) { // the innermost arrow
                break;
            }
            char step = around.charAt((position + i) % around.length());
            r += switch (step) { case 'U', '/', '>' -> -1; case 'D', '\\', '<' -> 1; default -> 0; };
            c += switch (step) { case 'R', '/', '\\' -> 1; case 'L', '<', '>' -> -1; default -> 0; };
        }
        for (int i = 1; i <= 6; i++) {
            route.add(new Cell(r, c + i));
        }
        return route;
    }

    @Test
    void theRoutesFollowThePicturesOfTheAssignment() {
        for (Difficulty level : Difficulty.values()) {
            int rings = level.ordinal();
            Board board = BoardFactory.createLayout(level);
            int n = 15 + 2 * rings;
            List<Cell> red = redRoute(rings);
            // Red top-left, green top-right, yellow bottom-right, blue bottom-left; each is a quarter turn.
            PlayerColor[] clockwise = {PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE};
            for (int turns = 0; turns < 4; turns++) {
                List<Cell> expected = red;
                List<Cell> arrows = new ArrayList<>();
                for (int k = 0; k <= rings; k++) {
                    arrows.add(new Cell(7 + k, k));
                }
                for (int t = 0; t < turns; t++) {
                    expected = expected.stream().map(x -> new Cell(x.col(), n - 1 - x.row())).toList();
                    arrows.replaceAll(x -> new Cell(x.col(), n - 1 - x.row()));
                }
                PlayerColor colour = clockwise[turns];
                assertEquals(expected, board.path(colour), level + " route of " + colour);
                assertEquals(SquareType.START, board.square(expected.get(0)).type(), level + " # of " + colour);
                for (Cell a : arrows) {
                    assertEquals(SquareType.ARROW, board.square(a).type(), level + " arrow of " + colour + " on " + a);
                    assertEquals(colour, board.square(a).owner(), "arrow owner on " + a);
                }
            }
            assertEquals(new int[] {52, 116, 188}[rings], board.trackCells().size(), level + " shared squares");
        }
    }

    // ------------------------------------------------------------------ dice and surprise chances

    @Test
    void diceAndSurprisesHaveTheChancesOfTheAssignment() {
        Random rng = new Random(2026);
        int n = 120_000;
        for (var die : List.of(new com.eduludo.Model.dice.NormalDice(), new com.eduludo.Model.dice.BoostDice(),
                new com.eduludo.Model.dice.UltraBoostDice())) {
            int faces = die instanceof com.eduludo.Model.dice.BoostDice ? 3 : 6;
            int[] count = new int[faces + 1];
            for (int i = 0; i < n; i++) {
                count[die.roll(rng)]++;
            }
            for (int f = 1; f <= faces; f++) {
                assertEquals(1.0 / faces, count[f] / (double) n, 0.006, die.name() + " shows " + f);
            }
        }
        Map<Surprise, Integer> drawn = new EnumMap<>(Surprise.class);
        for (int i = 0; i < n; i++) {
            drawn.merge(Surprise.draw(rng), 1, Integer::sum);
        }
        Map<Surprise, Double> chance = Map.of(Surprise.ROCKET_TO_FINISH, .10, Surprise.MOVE_OPPONENT, .10,
                Surprise.BACK_TO_CASTLE, .10, Surprise.BACK_THREE, .30, Surprise.LOSE_NEXT_TURN, .30,
                Surprise.ULTRA_BONUS_ROLL, .10);
        chance.forEach((s, p) -> assertEquals(p, drawn.get(s) / (double) n, 0.006, s.name()));
    }

    // ------------------------------------------------------------------ complete games

    @Test
    void everyRuleIsKeptInCompleteGames() throws Exception {
        int games = 0;
        for (Difficulty level : Difficulty.values()) {
            for (int players = 2; players <= 4; players++) {
                for (int seed = 0; seed < GAMES_PER_SETUP; seed++) {
                    new Match(level, players, seed).play();
                    games++;
                }
            }
        }
        StringBuilder text = new StringBuilder("Complete games watched by the referee: " + games + "\n");
        seen.forEach((rule, times) -> text.append(String.format("%8d x  %s%n", times, rule)));
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build", "rules-proof.txt"), text);
        for (String r : ALL_RULES) {
            assertTrue(seen.getOrDefault(r, 0) > 0, "never seen in " + games + " games: " + r);
        }
        assertEquals(new HashSet<>(List.of(ALL_RULES)), seen.keySet(), "every counted rule is in the list");
    }

    private static final String BOARD = "B1 the level has its squares: stars, arrows, starts, questions, surprises";
    private static final String STEPS = "D1 steps = normal die x (N-1) of the level's own die";
    private static final String ENTER = "M1 a piece leaves the castle only with a 6, to its own #";
    private static final String ENTER_ZERO = "M2 a 6 lets a piece out even when the multiplier is x0";
    private static final String EMPTY = "M3 no piece on the board and no 6: the turn passes";
    private static final String CHOICES = "M4 exactly the legal moves are offered";
    private static final String MOVE = "M5 the chosen piece, and only it, goes to its target";
    private static final String EXACT = "M6 a roll past the finish is not allowed";
    private static final String SIX = "T1 a 6 gives another roll";
    private static final String THIRD = "T2 the third 6 in a row is cancelled and the turn passes";
    private static final String NEXT = "T3 the turn goes clockwise to the next player still playing";
    private static final String SKIP = "T4 a player who must miss a turn is skipped";
    private static final String CAPTURE = "C1 landing on one opponent piece sends it to its castle";
    private static final String STAR = "C2 no capture on a star";
    private static final String START = "C3 no capture on a # square";
    private static final String GIFT = "C4 no capture on a surprise square";
    private static final String QUESTION_CAPTURE = "C5 a question square does not protect";
    private static final String BLOCK = "C6 a Double Block stops the opponent before it";
    private static final String BLOCK_START = "C7 an opponent's Double Block on # keeps a piece in the castle";
    private static final String ASKED = "Q1 the question has the level of its square";
    private static final String RIGHT = "Q2 right answer: 1 / 2 / 3 squares forward";
    private static final String WRONG = "Q3 wrong answer: 1 / 2 / 3 squares back, never behind #";
    private static final String ROCKET = "S1 surprise: straight to the finish";
    private static final String OPPONENT = "S2 surprise: an opponent's piece moves back half a normal roll";
    private static final String CASTLE = "S3 surprise: back to the castle";
    private static final String BACK3 = "S4 surprise: 3 squares back";
    private static final String LOSE = "S5 surprise: the next turn is lost";
    private static final String ULTRA = "S6 surprise: extra roll with the UltraBoost die";
    private static final String PLACE = "E1 a player with 4 pieces home gets the next place";
    private static final String END = "E2 the game ends when all players but one have finished";
    private static final String[] ALL_RULES = {BOARD, STEPS, ENTER, ENTER_ZERO, EMPTY, CHOICES, MOVE, EXACT, SIX, THIRD,
        NEXT, SKIP, CAPTURE, STAR, START, GIFT, QUESTION_CAPTURE, BLOCK, BLOCK_START, ASKED, RIGHT, WRONG, ROCKET,
        OPPONENT, CASTLE, BACK3, LOSE, ULTRA, PLACE, END};

    /** What was on the board when an event was reported. */
    private record Seen(GameEvent event, int[][] at) {
    }

    private final class Match {
        private final Game game;
        private final Random rng;
        private final String name;
        private final List<List<Cell>> routes = new ArrayList<>();
        private final List<Seen> log = new ArrayList<>();
        private final List<Player> places = new ArrayList<>();
        private final int home;
        private int sixes;
        private boolean bonus;

        Match(Difficulty level, int players, int seed) {
            name = level + ", " + players + " players, seed " + seed;
            rng = new Random(seed * 31L + players * 7L + level.ordinal());
            Game.Builder b = Game.builder().difficulty(level).random(new Random(seed * 101L + players))
                    .questions(l -> new Question(1, l, "t", "q", List.of("a", "b", "c", "d"), 2));
            for (int i = 0; i < players; i++) {
                b.addPlayer("P" + i, PlayerColor.values()[i], false);
                List<Cell> route = redRoute(level.ordinal());
                int n = 15 + 2 * level.ordinal();
                for (int t = 0; t < PlayerColor.values()[i].quarterTurns(); t++) {
                    route = route.stream().map(x -> new Cell(x.col(), n - 1 - x.row())).toList();
                }
                routes.add(route);
            }
            game = b.build();
            home = routes.get(0).size() - 1;
            game.addListener((g, e) -> log.add(new Seen(e, where())));
            Board x = game.board();
            int k = level.ordinal();
            rule(BOARD, x.count(SquareType.SAFE) == 4 * (k + 1) && x.count(SquareType.ARROW) == 4 * (k + 1)
                    && x.count(SquareType.START) == 4 && x.count(SquareType.SURPRISE) == new int[] {0, 2, 3}[k]
                    && x.countQuestions(QuestionLevel.EASY) == new int[] {0, 2, 3}[k]
                    && x.countQuestions(QuestionLevel.MEDIUM) == new int[] {0, 2, 3}[k]
                    && x.countQuestions(QuestionLevel.HARD) == new int[] {0, 2, 3}[k], name);
        }

        private int[][] where() {
            int[][] at = new int[game.players().size()][4];
            for (int p = 0; p < at.length; p++) {
                for (int i = 0; i < 4; i++) {
                    at[p][i] = game.players().get(p).pieces().get(i).position();
                }
            }
            return at;
        }

        private SquareType type(int p, int position) {
            return game.board().square(routes.get(p).get(position)).type();
        }

        private int on(int[][] at, int p, Cell cell) {
            int count = 0;
            for (int position : at[p]) {
                if (position >= 0 && routes.get(p).get(position).equals(cell)) {
                    count++;
                }
            }
            return count;
        }

        private boolean blocked(int[][] at, int p, int position) {
            for (int o = 0; o < at.length; o++) {
                if (o != p && on(at, o, routes.get(p).get(position)) >= 2) {
                    return true;
                }
            }
            return false;
        }

        /** Where a piece ends that walks step by step and stops before a block, at # and at the finish. */
        private int walk(int[][] at, int p, int from, int steps) {
            int position = from;
            for (int i = 0; i < Math.abs(steps); i++) {
                int next = position + Integer.signum(steps);
                if (next < 0 || next > home || blocked(at, p, next)) {
                    break;
                }
                position = next;
            }
            return position;
        }

        void play() {
            for (int guard = 0; !game.isOver(); guard++) {
                assertTrue(guard < 100_000, name + ": the game must end");
                turn();
            }
            List<Player> last = game.players().stream().filter(p -> !places.contains(p)).toList();
            rule(END, last.size() == 1 && !last.get(0).hasFinished(), name);
            places.addAll(last);
            assertEquals(places, game.finishOrder(), name + ": the ranking");
            assertEquals(places.stream().map(Player::name).toList(),
                    game.toRecord().ranking().stream().map(GameRecord.RankedPlayer::name).toList(), name + ": the record");
        }

        /** One roll with everything that follows from it. */
        private void turn() {
            Player player = game.currentPlayer();
            int p = game.players().indexOf(player);
            int[] missBefore = game.players().stream().mapToInt(Player::turnsToMiss).toArray();
            int[][] before = where();
            boolean bonusRoll = bonus;
            bonus = false;
            log.clear();
            DiceRoll roll = game.roll();
            int k = game.difficulty().ordinal();
            int maxFace = bonusRoll || k == 2 ? 6 : k == 1 ? 3 : 0;
            rule(STEPS, roll.normal() >= 1 && roll.normal() <= 6
                    && (maxFace == 0 ? roll.multiplierFace() == 0 && roll.steps() == roll.normal()
                    : roll.multiplierFace() >= 1 && roll.multiplierFace() <= maxFace
                    && roll.steps() == roll.normal() * (roll.multiplierFace() - 1)), name + " " + roll);
            boolean six = roll.normal() == 6;
            if (bonusRoll) {
                rule(ULTRA, "UltraBoost".equals(roll.multiplierName()), name);
            } else {
                sixes = six ? sixes + 1 : 0;
            }
            if (sixes == 3 && !bonusRoll) {
                assertTrue(java.util.Arrays.deepEquals(before, where()), name + ": nothing moves on the third 6");
                checkNext(p, missBefore, THIRD);
                return;
            }

            // the moves the assignment allows, worked out here
            Set<String> legal = new HashSet<>();
            boolean active = false;
            for (int i = 0; i < 4; i++) {
                int from = before[p][i];
                if (from == home) {
                    continue;
                }
                if (from < 0) {
                    if (six && blocked(before, p, 0)) {
                        rule(BLOCK_START, game.options().stream().noneMatch(o -> o.kind() == MoveOption.Kind.ENTER), name);
                    } else if (six) {
                        legal.add(i + ">0");
                    }
                    continue;
                }
                active = true;
                int steps = type(p, from) == SquareType.HOME ? roll.normal() : roll.steps();
                int piece = i;
                if (from + steps > home) {
                    rule(EXACT, game.options().stream().noneMatch(o -> o.piece() == player.pieces().get(piece)), name);
                    continue;
                }
                int to = walk(before, p, from, steps);
                if (to < from + steps) {
                    rule(BLOCK, game.options().stream().noneMatch(o -> o.piece() == player.pieces().get(piece)
                            && o.target() != to), name);
                }
                if (to > from) {
                    legal.add(i + ">" + to);
                }
            }
            Set<String> offered = new HashSet<>();
            game.options().forEach(o -> offered.add(player.pieces().indexOf(o.piece()) + ">" + o.target()));
            rule(CHOICES, legal.equals(offered), name + ": legal " + legal + ", offered " + offered);
            if (legal.isEmpty()) {
                assertTrue(java.util.Arrays.deepEquals(before, where()), name + ": nothing moves without a legal move");
                if (!active && !six) {
                    rule(EMPTY, game.phase() == Phase.WAITING_FOR_ROLL, name);
                }
                finish(p, player, six, missBefore, 0);
                return;
            }

            MoveOption move = game.options().get(rng.nextInt(game.options().size()));
            int index = player.pieces().indexOf(move.piece());
            if (move.kind() == MoveOption.Kind.ENTER) {
                rule(ENTER, six && before[p][index] < 0 && move.target() == 0
                        && type(p, 0) == SquareType.START, name);
                if (roll.steps() == 0) {
                    rule(ENTER_ZERO, true, name);
                }
            }
            log.clear();
            game.choose(move);
            int[][] board = copy(before);
            board[p][index] = move.target();
            rule(MOVE, java.util.Arrays.deepEquals(board, log.get(0).at()), name + " " + move);
            int misses = follow(p, player, index, board, move.kind() == MoveOption.Kind.MOVE);
            finish(p, player, six, missBefore, misses);
        }

        /** Follows captures, questions and surprises until the roll is resolved. Returns the turns lost. */
        private int follow(int p, Player player, int index, int[][] board, boolean effects) {
            int misses = 0;
            Set<Integer> used = new HashSet<>();
            while (true) {
                int position = board[p][index];
                if (position < 0) {
                    break;
                }
                capture(p, position, board);
                SquareType type = type(p, position);
                if (position == home || !effects || type != SquareType.QUESTION && type != SquareType.SURPRISE
                        || !used.add(position)) {
                    break;
                }
                if (type == SquareType.QUESTION) {
                    QuestionLevel level = game.board().square(routes.get(p).get(position)).questionLevel();
                    rule(ASKED, game.phase() == Phase.ANSWERING_QUESTION && game.pendingQuestion().level() == level, name);
                    same(board, name + " before the answer");
                    boolean right = rng.nextBoolean();
                    int distance = level == QuestionLevel.EASY ? 1 : level == QuestionLevel.MEDIUM ? 2 : 3;
                    board[p][index] = walk(board, p, position, right ? distance : -distance);
                    log.clear();
                    game.answer(right ? 2 : 0);
                    rule(right ? RIGHT : WRONG, log.get(0).at()[p][index] == board[p][index], name);
                } else {
                    Surprise surprise = surprise();
                    switch (surprise) {
                        case ROCKET_TO_FINISH -> {
                            board[p][index] = home;
                            rule(ROCKET, where()[p][index] == home, name);
                        }
                        case BACK_TO_CASTLE -> {
                            board[p][index] = -1;
                            rule(CASTLE, where()[p][index] == -1, name);
                        }
                        case BACK_THREE -> {
                            board[p][index] = walk(board, p, position, -3);
                            rule(BACK3, afterSurprise()[p][index] == board[p][index], name);
                        }
                        case LOSE_NEXT_TURN -> misses++;
                        case ULTRA_BONUS_ROLL -> bonus = true;
                        case MOVE_OPPONENT -> pushOpponent(p, board);
                    }
                }
                if (board[p][index] == position) {
                    break; // the piece did not move, so there is no new square
                }
            }
            same(board, name + " after the roll");
            return misses;
        }

        private void pushOpponent(int p, int[][] board) {
            if (game.phase() != Phase.CHOOSING_OPPONENT) {
                for (int o = 0; o < board.length; o++) {
                    for (int position : board[o]) {
                        assertTrue(o == p || position <= 0 || type(o, position) == SquareType.HOME, name + ": no target");
                    }
                }
                return;
            }
            Piece target = game.opponentCandidates().get(rng.nextInt(game.opponentCandidates().size()));
            int o = game.players().indexOf(target.owner());
            int i = target.owner().pieces().indexOf(target);
            log.clear();
            game.chooseOpponentPiece(target);
            String text = log.get(0).event().message();
            int thrown = text.charAt("Rolled ".length()) - '0';
            board[o][i] = walk(board, o, board[o][i], -(int) Math.ceil(thrown / 2.0));
            rule(OPPONENT, o != p && log.get(0).at()[o][i] == board[o][i], name + ": " + text);
            capture(o, board[o][i], board);
        }

        /** Applies the capture rule to the referee's own board. */
        private void capture(int p, int position, int[][] board) {
            Cell cell = routes.get(p).get(position);
            SquareType type = type(p, position);
            for (int o = 0; o < board.length; o++) {
                if (o == p || on(board, o, cell) != 1) {
                    continue;
                }
                boolean safe = type == SquareType.SAFE || type == SquareType.START || type == SquareType.SURPRISE;
                for (int i = 0; i < 4; i++) {
                    if (board[o][i] >= 0 && routes.get(o).get(board[o][i]).equals(cell)) {
                        if (safe) {
                            seen.merge(type == SquareType.SAFE ? STAR : type == SquareType.START ? START : GIFT, 1, Integer::sum);
                        } else {
                            board[o][i] = -1;
                            seen.merge(type == SquareType.QUESTION ? QUESTION_CAPTURE : CAPTURE, 1, Integer::sum);
                        }
                    }
                }
            }
        }

        private int surpriseIndex() {
            for (int i = 0; i < log.size(); i++) {
                if (log.get(i).event().type() == GameEvent.Type.SURPRISE) {
                    return i;
                }
            }
            throw new AssertionError(name + ": a surprise square without a surprise");
        }

        private Surprise surprise() {
            String text = log.get(surpriseIndex()).event().message();
            for (Surprise s : Surprise.values()) {
                if (text.endsWith(s.description())) {
                    return s;
                }
            }
            throw new AssertionError(text);
        }

        /** The board at the first report after the surprise; the surprise is then taken off the log. */
        private int[][] afterSurprise() {
            int next = surpriseIndex() + 1;
            int[][] at = next < log.size() ? log.get(next).at() : where();
            log.subList(0, next).clear();
            return at;
        }

        private void finish(int p, Player player, boolean six, int[] missBefore, int misses) {
            for (Player x : game.players()) {
                if (x.hasFinished() && !places.contains(x)) {
                    places.add(x);
                    rule(PLACE, game.finishOrder().get(places.size() - 1) == x, name);
                }
            }
            if (misses > 0) {
                missBefore[p] += misses;
            }
            if (game.isOver()) {
                return;
            }
            boolean again = !player.hasFinished() && (bonus || six || owed);
            // a 6 rolled before a bonus roll still gives its own roll after it
            owed = !player.hasFinished() && bonus && (six || owed);
            if (again) {
                assertEquals(player, game.currentPlayer(), name + ": the same player rolls again");
                if (misses > 0) {
                    rule(LOSE, player.turnsToMiss() == missBefore[p], name);
                }
                if (six && !bonus) {
                    rule(SIX, game.phase() == Phase.WAITING_FOR_ROLL, name);
                }
            } else {
                bonus = false;
                if (misses > 0) {
                    seen.merge(LOSE, 1, Integer::sum); // checkNext proves that the turn is really lost
                }
                checkNext(p, missBefore, NEXT);
            }
        }

        private boolean owed;

        private void checkNext(int from, int[] miss, String why) {
            sixes = 0;
            owed = false;
            int n = game.players().size();
            int next = from;
            while (true) {
                next = (next + 1) % n;
                if (game.players().get(next).hasFinished()) {
                    continue;
                }
                if (miss[next] > 0) {
                    miss[next]--;
                    seen.merge(SKIP, 1, Integer::sum);
                    continue;
                }
                break;
            }
            rule(why, game.players().get(next) == game.currentPlayer(), name + ": expected player " + next);
            for (int i = 0; i < n; i++) {
                assertEquals(miss[i], game.players().get(i).turnsToMiss(), name + ": turns to miss of player " + i);
            }
        }

        private void same(int[][] expected, String when) {
            assertTrue(java.util.Arrays.deepEquals(expected, where()), when + ": expected "
                    + java.util.Arrays.deepToString(expected) + " but was " + java.util.Arrays.deepToString(where()));
        }

        private int[][] copy(int[][] at) {
            return java.util.Arrays.stream(at).map(int[]::clone).toArray(int[][]::new);
        }
    }
}
