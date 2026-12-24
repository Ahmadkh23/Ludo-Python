package com.eduludo.persistence;

import com.eduludo.Model.AnswerRecord;

import java.util.ArrayList;
import java.util.List;

/** Keeps the answers people gave, for the learning report. */
public interface AnswerRepository {

    void add(AnswerRecord answer);

    /** All answers, oldest first. */
    List<AnswerRecord> loadAll();

    /** Answers kept only while the program runs (tests, and the fallback without a data folder). */
    static AnswerRepository inMemory() {
        List<AnswerRecord> answers = new ArrayList<>();
        return new AnswerRepository() {
            @Override
            public void add(AnswerRecord answer) {
                answers.add(answer);
            }

            @Override
            public List<AnswerRecord> loadAll() {
                return List.copyOf(answers);
            }
        };
    }
}
