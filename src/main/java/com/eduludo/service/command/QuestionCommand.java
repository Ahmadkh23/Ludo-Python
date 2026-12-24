package com.eduludo.service.command;

/**
 * Command pattern: one change to the question bank (add, edit or delete a question), packed as an object
 * that can carry it out and also take it back.
 * <ul>
 *   <li><b>Command</b> - this interface; <b>concrete commands</b> - {@link AddQuestionCommand},
 *       {@link EditQuestionCommand}, {@link DeleteQuestionCommand}.</li>
 *   <li><b>Receiver</b> - {@link com.eduludo.service.QuestionService}, which really changes the bank
 *       (and still checks the admin session and the bank rules for every call).</li>
 *   <li><b>Invoker</b> - {@link CommandHistory}: runs commands and remembers them for Undo and Redo.</li>
 *   <li><b>Client</b> - {@code Controller.AdminController}, which creates a command for each button press.</li>
 * </ul>
 */
public interface QuestionCommand {

    /** Carries out the change (also used to redo it after an undo). */
    void execute();

    /** Takes the change back, leaving the bank as it was before {@link #execute()}. */
    void undo();

    /** Short description for the Undo/Redo buttons, for example "add question #43". */
    String description();
}
