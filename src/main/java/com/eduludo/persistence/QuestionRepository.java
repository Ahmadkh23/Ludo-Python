package com.eduludo.persistence;

import com.eduludo.Model.Question;

import java.util.List;

/** DAO / Repository pattern: storage of the question bank, hidden behind an interface. */
public interface QuestionRepository {

    List<Question> loadAll();

    void saveAll(List<Question> questions);

    /** The id of the admin who owns this bank, or null if no admin has been set up for it. */
    default String owner() {
        return null;
    }

    /** Records which admin owns the bank (null removes the owner). */
    default void setOwner(String ownerId) {
        throw new UnsupportedOperationException("This question store has no owner");
    }

    /** Replaces the bank with the original questions and removes the owner. */
    default List<Question> resetToDefaults() {
        throw new UnsupportedOperationException("This question store cannot be reset");
    }
}

