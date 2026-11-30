package com.eduludo.service.command;

import com.eduludo.Model.Question;
import com.eduludo.security.AdminSession;
import com.eduludo.service.QuestionService;

import java.util.Objects;
import java.util.function.Supplier;

/** Replaces a question with an edited version. Undo puts the old version back. */
public final class EditQuestionCommand implements QuestionCommand {

    private final QuestionService bank;
    private final Supplier<AdminSession> session;
    private final Question before;
    private final Question after;

    public EditQuestionCommand(QuestionService bank, Supplier<AdminSession> session, Question before, Question after) {
        this.bank = Objects.requireNonNull(bank);
        this.session = Objects.requireNonNull(session);
        this.before = Objects.requireNonNull(before);
        this.after = Objects.requireNonNull(after);
        if (before.id() != after.id()) {
            throw new IllegalArgumentException("An edit must keep the question number");
        }
    }

    @Override
    public void execute() {
        bank.update(session.get(), after);
    }

    @Override
    public void undo() {
        bank.update(session.get(), before);
    }

    @Override
    public String description() {
        return "edit question #" + after.id();
    }
}
