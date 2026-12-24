package com.eduludo.service.command;

import com.eduludo.Model.Question;
import com.eduludo.security.AdminSession;
import com.eduludo.service.QuestionService;

import java.util.Objects;
import java.util.function.Supplier;

/** Deletes a question. Undo puts it back with its own number and answers. */
public final class DeleteQuestionCommand implements QuestionCommand {

    private final QuestionService bank;
    private final Supplier<AdminSession> session;
    private final Question deleted;

    public DeleteQuestionCommand(QuestionService bank, Supplier<AdminSession> session, Question question) {
        this.bank = Objects.requireNonNull(bank);
        this.session = Objects.requireNonNull(session);
        this.deleted = Objects.requireNonNull(question);
    }

    @Override
    public void execute() {
        bank.delete(session.get(), deleted.id());
    }

    @Override
    public void undo() {
        bank.restore(session.get(), deleted);
    }

    @Override
    public String description() {
        return "delete question #" + deleted.id();
    }
}
