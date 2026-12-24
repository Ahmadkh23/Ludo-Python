package com.eduludo.View;

import com.eduludo.Model.PlayerColor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * What the snakes say. Every colour has a character: Red is cheeky, Green is friendly, Yellow is playful and Blue is
 * calm. The big python welcomes the players and comments on the game. Every line has a recording.
 */
final class SnakeLines {

    /** When a little snake says something. */
    enum When {
        /** It leaves the castle. */
        OUT,
        /** It moves. */
        MOVE,
        /** It sends another snake home. */
        CAPTURE,
        /** It was sent home. */
        CAPTURED,
        /** It gets a surprise. */
        SURPRISE,
        /** It moves forward after a right answer. */
        RIGHT,
        /** It moves back after a wrong answer. */
        WRONG,
        /** It waits. */
        WAITING,
        /** It answers the python. */
        REPLY
    }

    static final String[] PYTHON_WELCOME = {
        "Welcome to EduLudo! I'm Python, and I'm watching your game."
    };
    static final String[] PYTHON_WELCOME_BACK = {
        "Back again! Did you miss me?"
    };
    static final String[] PYTHON_GREETING = {
        "Hey! Have a nice game!", "Roll the dice. I'm watching!", "Plan first, then move. Just like in software!",
        "Who will win today?", "Good luck, everyone!", "Keep going, you're doing great!", "Think before you move!",
        "Sssso exciting!", "Don't forget to test your code!"
    };
    static final String[] PYTHON_LEAVING = {
        "I'll just move over here."
    };
    static final String[] PYTHON_BACK = {
        "Back again! Did you miss me?"
    };
    static final String[] PYTHON_NICE_MOVE = {
        "Nice move!", "Keep going, you're doing great!", "Sssso exciting!"
    };
    static final String[] PYTHON_SIX = {
        "Wow, a six!"
    };
    static final String[] PYTHON_NO_MOVE = {
        "Good luck, everyone!", "Think before you move!", "Plan first, then move. Just like in software!"
    };
    static final String[] PYTHON_QUESTION = {
        "Question time! Think carefully."
    };
    static final String[] PYTHON_RIGHT = {
        "Great answer!"
    };
    static final String[] PYTHON_WRONG = {
        "Not this time. You will get the next one!"
    };
    static final String[] PYTHON_CAPTURED = {
        "Ouch! Back to the castle!"
    };
    static final String[] PYTHON_WINNER = {
        "Congratulations! What a game!"
    };

    private static final Map<PlayerColor, Map<When, String[]>> TEAMS = new EnumMap<>(PlayerColor.class);
    private static final Map<PlayerColor, String> PYTHON_ASKS = Map.of(
            PlayerColor.RED, "Red, are you ready?",
            PlayerColor.GREEN, "Green, do you have a plan?",
            PlayerColor.YELLOW, "Yellow, are you having fun?",
            PlayerColor.BLUE, "Blue, what do you think?");

    static {
        add(PlayerColor.RED, When.OUT,
                "I'm out! Watch me go!");
        add(PlayerColor.RED, When.MOVE,
                "Out of my way!", "Zoom, zoom!", "Too fast for you!", "Here I come!");
        add(PlayerColor.RED, When.CAPTURE,
                "Gotcha! Back you go!", "This square is mine now!");
        add(PlayerColor.RED, When.CAPTURED,
                "Hey! That's not fair!", "I'll be back!");
        add(PlayerColor.RED, When.SURPRISE,
                "A present? For me?");
        add(PlayerColor.RED, When.RIGHT,
                "Easy! I'm a genius!");
        add(PlayerColor.RED, When.WRONG,
                "Oops. I knew that one!");
        add(PlayerColor.RED, When.WAITING,
                "Come on, roll the dice!", "I'm going to win this!", "I can't sit still!");
        add(PlayerColor.RED, When.REPLY,
                "I was born ready!");
        add(PlayerColor.GREEN, When.OUT,
                "Hello, board! Here I go.");
        add(PlayerColor.GREEN, When.MOVE,
                "One square at a time.", "What a lovely day to move.", "Coming through, please!",
                "Slowly and safely.");
        add(PlayerColor.GREEN, When.CAPTURE,
                "Sorry, my friend!", "Nothing personal!");
        add(PlayerColor.GREEN, When.CAPTURED,
                "Oh no! I was doing so well.", "Back home for some tea.");
        add(PlayerColor.GREEN, When.SURPRISE,
                "Oh, how nice! A gift!");
        add(PlayerColor.GREEN, When.RIGHT,
                "Yes! Studying helps!");
        add(PlayerColor.GREEN, When.WRONG,
                "I'll read that chapter again.");
        add(PlayerColor.GREEN, When.WAITING,
                "Good luck, everyone!", "I love this team.", "Take your time, no rush.");
        add(PlayerColor.GREEN, When.REPLY,
                "Always! I drew a diagram.");
        add(PlayerColor.YELLOW, When.OUT,
                "Yay! Freedom!");
        add(PlayerColor.YELLOW, When.MOVE,
                "Wheee! This is fun!", "Wiggle, wiggle!", "Catch me if you can!", "Look at me go!");
        add(PlayerColor.YELLOW, When.CAPTURE,
                "Boop! Bye bye!", "Surprise! It's me!");
        add(PlayerColor.YELLOW, When.CAPTURED,
                "No, no, no! Not again!", "Hey! I was dancing here!");
        add(PlayerColor.YELLOW, When.SURPRISE,
                "I love surprises!");
        add(PlayerColor.YELLOW, When.RIGHT,
                "Woohoo! I got it!");
        add(PlayerColor.YELLOW, When.WRONG,
                "Well, that was a bug.");
        add(PlayerColor.YELLOW, When.WAITING,
                "Is it my turn yet?", "Let's dance!", "I'm the sunshine of this board.");
        add(PlayerColor.YELLOW, When.REPLY,
                "This is the best day ever!");
        add(PlayerColor.BLUE, When.OUT,
                "Finally. Some fresh air.");
        add(PlayerColor.BLUE, When.MOVE,
                "Exactly as I planned.", "A very elegant move.", "Steady as she goes.",
                "Excuse me, coming through.");
        add(PlayerColor.BLUE, When.CAPTURE,
                "Checkmate. Wrong game, I know.", "Do say hello to your castle.");
        add(PlayerColor.BLUE, When.CAPTURED,
                "How very rude.", "I shall return.");
        add(PlayerColor.BLUE, When.SURPRISE,
                "How unexpected.");
        add(PlayerColor.BLUE, When.RIGHT,
                "Naturally.");
        add(PlayerColor.BLUE, When.WRONG,
                "Hmm. I blame the requirements.");
        add(PlayerColor.BLUE, When.WAITING,
                "Patience wins the game.", "I have calculated everything.", "Lovely board, isn't it?");
        add(PlayerColor.BLUE, When.REPLY,
                "I think I'm winning, actually.");
    }

    private SnakeLines() {
    }

    private static void add(PlayerColor team, When when, String... lines) {
        TEAMS.computeIfAbsent(team, t -> new EnumMap<>(When.class)).put(when, lines);
    }

    static String pick(PlayerColor team, When when, Random random) {
        String[] lines = TEAMS.get(team).get(when);
        return lines[random.nextInt(lines.length)];
    }

    /** The question of the python that this team answers with {@link When#REPLY}. */
    static String pythonAsks(PlayerColor team) {
        return PYTHON_ASKS.get(team);
    }

    /** Every line of a team; null = the lines of the big python. */
    static List<String> all(PlayerColor team) {
        List<String> all = new ArrayList<>();
        if (team == null) {
            all.addAll(PYTHON_ASKS.values());
            for (String[] lines : List.of(PYTHON_WELCOME, PYTHON_WELCOME_BACK, PYTHON_GREETING,
                    PYTHON_LEAVING, PYTHON_BACK, PYTHON_NICE_MOVE, PYTHON_SIX, PYTHON_NO_MOVE,
                    PYTHON_QUESTION, PYTHON_RIGHT, PYTHON_WRONG, PYTHON_CAPTURED, PYTHON_WINNER)) {
                all.addAll(List.of(lines));
            }
            return all.stream().distinct().toList();
        }
        TEAMS.get(team).values().forEach(lines -> all.addAll(List.of(lines)));
        return all;
    }
}
