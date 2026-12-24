package com.eduludo.persistence;

import com.eduludo.Model.GameSnapshot;

import java.util.List;
import java.util.Optional;

/**
 * All saved games (SRS FR-11.3): at least 10 are kept, listed newest first. Each game is saved in a slot of its
 * own, and each slot is a {@link SavedGameRepository}, so the game controller saves, resumes and deletes "its" save
 * without knowing about the others.
 */
public interface SaveSlots {

    /**
     * One saved game.
     *
     * @param id       the slot's ID, for {@link #slot(String)}
     * @param snapshot the game, or empty if the file cannot be loaded (it is then kept unchanged)
     * @param problem  why it cannot be loaded, or null
     * @param lastSaved when the game was last saved, or null if not known
     */
    record Entry(String id, Optional<GameSnapshot> snapshot, String problem, java.time.LocalDateTime lastSaved) {
        public Entry(String id, Optional<GameSnapshot> snapshot, String problem) {
            this(id, snapshot, problem, null);
        }

        public boolean loadable() {
            return snapshot.isPresent();
        }
    }

    /** Every save, newest first; damaged saves are included with {@code snapshot} empty. */
    List<Entry> list();

    /** The slot of an existing save. */
    SavedGameRepository slot(String id);

    /** A new, empty slot for a game that has not been saved yet. */
    SavedGameRepository newSlot();

    /** The old behaviour, for tests: one saved game that every save replaces. */
    static SaveSlots single(SavedGameRepository repository) {
        return new SaveSlots() {
            @Override
            public List<Entry> list() {
                if (!repository.exists()) {
                    return List.of();
                }
                try {
                    return repository.load().map(s -> List.of(new Entry("only", Optional.of(s), null)))
                            .orElse(List.of());
                } catch (RuntimeException e) {
                    return List.of(new Entry("only", Optional.empty(), e.getMessage()));
                }
            }

            @Override
            public SavedGameRepository slot(String id) {
                return repository;
            }

            @Override
            public SavedGameRepository newSlot() {
                return repository;
            }
        };
    }
}
