package com.eduludo.service.command;

import com.eduludo.Model.Question;
import com.eduludo.security.AdminSession;
import com.eduludo.service.QuestionService;

import java.util.Objects;
import java.util.function.Supplier;

/** Adds a new question. Undo deletes it again; redo puts it back with the same number. */
public final class AddQuestionCommand implements QuestionCommand {

    private final QuestionService bank;
    private final Supplier<AdminSession> session;
    private final Question draft;
    private Question stored;

    public AddQuestionCommand(QuestionService bank, Supplier<AdminSession> session, Question draft) {
        this.bank = Objects.requireNonNull(bank);
        this.session = Objects.requireNonNull(session);
        this.draft = Objects.requireNonNull(draft);
    }

    @Override
    public void execute() {
        if (stored == null) {
            stored = bank.add(session.get(), draft); // the bank gives the question its number
        } else {
            bank.restore(session.get(), stored);     // redo: same question, same number
        }
    }

    @Override
    public void undo() {
        bank.delete(session.get(), stored.id());
    }

    /** The question as it was stored, with its number (null before the first execute). */
    public Question stored() {
        return stored;
    }

    @Override
    public String description() {
        return stored == null ? "add question" : "add question #" + stored.id();
    }
}
