package com.eduludo.persistence;

import com.eduludo.Model.GameSnapshot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Saved games as JSON files in the {@code saves} folder ({@code save-<yyyyMMdd-HHmmss-SSS>.json}), the most
 * recently saved first (SRS FR-11.3). Saves are never removed automatically: only when the player deletes one after confirming, or
 * when a resumed game ends (FR-11.4). The single {@code saved-game.json} of Iteration 2 is moved in on first use.
 */
public final class SaveFolder implements SaveSlots {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private final Path folder;

    public SaveFolder(Path folder, Path legacySave) {
        this.folder = folder;
        if (legacySave != null && Files.exists(legacySave)) {
            try {
                Files.createDirectories(folder);
                Files.move(legacySave, uniqueFile(LocalDateTime.ofInstant(
                        Files.getLastModifiedTime(legacySave).toInstant(), java.time.ZoneId.systemDefault())));
            } catch (IOException e) {
                throw new UncheckedIOException("The saved game of the previous version could not be moved", e);
            }
        }
    }

    @Override
    public List<Entry> list() {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        List<Path> files;
        try (Stream<Path> s = Files.list(folder)) {
            files = new ArrayList<>(s.filter(p -> p.getFileName().toString().matches("save-.*\\.json")).toList());
        } catch (IOException e) {
            throw new UncheckedIOException("The saved games could not be listed", e);
        }
        // Newest first by the time of the last save, so a resumed game that is saved again moves to the top;
        // the file name (the time of the first save) breaks ties.
        files.sort(Comparator.comparing(SaveFolder::lastSaved).thenComparing(p -> p.getFileName().toString()).reversed());
        List<Entry> entries = new ArrayList<>();
        for (Path p : files) {
            String id = p.getFileName().toString();
            LocalDateTime saved = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(lastSaved(p)),
                    java.time.ZoneId.systemDefault());
            try {
                Optional<GameSnapshot> snapshot = new JsonSavedGameRepository(p).load();
                entries.add(new Entry(id, snapshot, snapshot.isPresent() ? null : "The file is empty", saved));
            } catch (RuntimeException e) {
                entries.add(new Entry(id, Optional.empty(), e.getMessage(), saved));
            }
        }
        return entries;
    }

    @Override
    public SavedGameRepository slot(String id) {
        if (!id.matches("save-[0-9-]+\\.json")) {
            throw new IllegalArgumentException("Not a saved game: " + id);
        }
        return new JsonSavedGameRepository(folder.resolve(id));
    }

    @Override
    public SavedGameRepository newSlot() {
        return new SavedGameRepository() {
            private JsonSavedGameRepository file;

            @Override
            public synchronized void save(GameSnapshot snapshot) {
                if (file == null) {
                    file = new JsonSavedGameRepository(uniqueFile(LocalDateTime.now()));
                }
                file.save(snapshot);
            }

            @Override
            public synchronized Optional<GameSnapshot> load() {
                return file == null ? Optional.empty() : file.load();
            }

            @Override
            public synchronized boolean exists() {
                return file != null && file.exists();
            }

            @Override
            public synchronized void delete() {
                if (file != null) {
                    file.delete();
                }
            }
        };
    }

    private static long lastSaved(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    private Path uniqueFile(LocalDateTime when) {
        LocalDateTime t = when;
        Path p = folder.resolve("save-" + STAMP.format(t) + ".json");
        while (Files.exists(p)) {
            t = t.plusNanos(1_000_000);
            p = folder.resolve("save-" + STAMP.format(t) + ".json");
        }
        return p;
    }
}
