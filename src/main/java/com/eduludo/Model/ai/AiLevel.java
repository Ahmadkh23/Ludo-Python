package com.eduludo.Model.ai;

/**
 * The strength of the computer players (SRS FR-1.5, FR-5.8, FR-7.2 – FR-7.4). One level is chosen in the setup for
 * all computer players of a game.
 */
public enum AiLevel {
    /** Random legal move; answers 50% of the questions correctly. */
    EASY("Easy", 0.5),
    /** Fixed priority list; answers 70% correctly. */
    MEDIUM("Medium", 0.7),
    /** Scores every move; answers 90% correctly. */
    HARD("Hard", 0.9);

    private final String displayName;
    private final double answerAccuracy;

    AiLevel(String displayName, double answerAccuracy) {
        this.displayName = displayName;
        this.answerAccuracy = answerAccuracy;
    }

    public String displayName() {
        return displayName;
    }

    /** The chance of answering a question correctly. */
    public double answerAccuracy() {
        return answerAccuracy;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
