package com.eduludo.Model;

import java.util.List;

/**
 * The optional question extras of one game (bonus feature): a time limit per question and one 50:50 per player.
 *
 * @param seconds    time to answer a question, 0 = no limit (the course rules)
 * @param fiftyFifty every person may remove two wrong answers once per game
 * @param used       colours of the players who already used their 50:50 (kept in the save file)
 */
public record QuestionHelp(int seconds, boolean fiftyFifty, List<PlayerColor> used) {

    public static final int MAX_SECONDS = 600;

    /** No time limit and no 50:50: exactly the course rules. */
    public static final QuestionHelp NONE = new QuestionHelp(0, false);

    public QuestionHelp {
        if (seconds < 0 || seconds > MAX_SECONDS) {
            throw new IllegalArgumentException("The question time must be 0 to " + MAX_SECONDS + " seconds");
        }
        used = List.copyOf(used);
    }

    public QuestionHelp(int seconds, boolean fiftyFifty) {
        this(seconds, fiftyFifty, List.of());
    }
}
