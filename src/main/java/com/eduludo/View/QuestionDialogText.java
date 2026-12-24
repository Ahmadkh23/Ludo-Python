package com.eduludo.View;

/** The texts of the question dialog that do not need a window, so they can be tested without a display. */
public final class QuestionDialogText {

    private QuestionDialogText() {
    }

    /** The result line of the question dialog (SRS FR-5.3). */
    public static String feedback(boolean right, int moved, String correctAnswer) {
        return QuestionDialog.feedbackText(right, moved, correctAnswer);
    }
}
