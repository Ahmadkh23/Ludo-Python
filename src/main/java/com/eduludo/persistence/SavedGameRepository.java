package com.eduludo.persistence;

import com.eduludo.Model.GameSnapshot;

import java.util.Optional;

/**
 * Memento pattern, caretaker side: keeps one saved game ({@link GameSnapshot}) until the player resumes it.
 * The caretaker stores and returns the snapshot as it is; it never changes the game state inside it.
 */
public interface SavedGameRepository {

    /** Stores the snapshot, replacing any game saved before. */
    void save(GameSnapshot snapshot);

    /**
     * The saved game, or empty if there is none.
     *
     * @throws IllegalArgumentException if the saved file is damaged
     */
    Optional<GameSnapshot> load();

    boolean exists();

    /** Forgets the saved game (after it was resumed, or when the player discards it). */
    void delete();
}
