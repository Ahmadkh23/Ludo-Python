package com.eduludo.Model;

import java.util.Set;

/**
 * Supplies a random question of a given level to the game.
 * The game only ever sees this narrow interface, never the full (protected) question bank.
 */
@FunctionalInterface
public interface QuestionProvider {
    Question draw(QuestionLevel level);

    /**
     * Draws a question that is not in {@code asked} (the ids this game already asked) and adds its id to
     * {@code asked}. When every question of the level was already asked, the ids of that level are removed from
     * {@code asked} first, so a new round of that level starts. The game keeps {@code asked} in its save file, so a
     * resumed game does not repeat questions either.
     * <p>
     * This default keeps simple providers (tests, lambdas) working: it only records the id.
     */
    default Question draw(QuestionLevel level, Set<Integer> asked) {
        Question q = draw(level);
        asked.add(q.id());
        return q;
    }
}
