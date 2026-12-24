package com.eduludo.service.command;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Command pattern, invoker side: runs commands and keeps them on an undo stack. Undo moves the last command to
 * the redo stack; running a new command empties the redo stack (the old "future" no longer applies).
 * A command that fails is not recorded, and a failed undo or redo leaves both stacks as they were.
 */
public final class CommandHistory {

    /** How many changes can be undone; older ones are forgotten. */
    public static final int LIMIT = 50;

    private final Deque<QuestionCommand> undo = new ArrayDeque<>();
    private final Deque<QuestionCommand> redo = new ArrayDeque<>();

    /** Carries out the command and remembers it for Undo. */
    public void execute(QuestionCommand command) {
        Objects.requireNonNull(command).execute();
        undo.push(command);
        if (undo.size() > LIMIT) {
            undo.removeLast();
        }
        redo.clear();
    }

    /** Takes back the last change. */
    public void undo() {
        if (undo.isEmpty()) {
            throw new IllegalStateException("There is nothing to undo");
        }
        QuestionCommand command = undo.peek();
        command.undo();
        undo.pop();
        redo.push(command);
    }

    /** Carries out again the change that was undone last. */
    public void redo() {
        if (redo.isEmpty()) {
            throw new IllegalStateException("There is nothing to redo");
        }
        QuestionCommand command = redo.peek();
        command.execute();
        redo.pop();
        undo.push(command);
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    /** What Undo would take back, or null. */
    public String undoDescription() {
        return undo.isEmpty() ? null : undo.peek().description();
    }

    /** What Redo would carry out again, or null. */
    public String redoDescription() {
        return redo.isEmpty() ? null : redo.peek().description();
    }

    /** Forgets every change (when the admin logs out). */
    public void clear() {
        undo.clear();
        redo.clear();
    }
}
