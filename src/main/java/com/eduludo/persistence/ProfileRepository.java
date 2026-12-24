package com.eduludo.persistence;

import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Profile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Stores the player profiles (SRS FR-12.1). Names are unique, ignoring case. */
public interface ProfileRepository {

    /** All profiles, sorted by name (ignoring case). */
    List<Profile> loadAll();

    /** @throws IllegalArgumentException if a profile with that name (ignoring case) exists already */
    void add(Profile profile);

    /** @throws IllegalArgumentException if there is no such profile */
    void changeColour(String name, PlayerColor colour);

    /** @throws IllegalArgumentException if there is no such profile */
    void delete(String name);

    /** A repository kept only in memory (used by tests and when no data folder is given). */
    static ProfileRepository inMemory() {
        return new ProfileRepository() {
            private final List<Profile> profiles = new ArrayList<>();

            @Override
            public synchronized List<Profile> loadAll() {
                return profiles.stream()
                        .sorted(Comparator.comparing(p -> p.name().toLowerCase(Locale.ROOT))).toList();
            }

            @Override
            public synchronized void add(Profile profile) {
                if (index(profile.name()) >= 0) {
                    throw new IllegalArgumentException("A profile named " + profile.name() + " already exists.");
                }
                profiles.add(profile);
            }

            @Override
            public synchronized void changeColour(String name, PlayerColor colour) {
                int i = existing(name);
                profiles.set(i, new Profile(profiles.get(i).name(), colour));
            }

            @Override
            public synchronized void delete(String name) {
                profiles.remove(existing(name));
            }

            private int existing(String name) {
                int i = index(name);
                if (i < 0) {
                    throw new IllegalArgumentException("No profile named " + name);
                }
                return i;
            }

            private int index(String name) {
                for (int i = 0; i < profiles.size(); i++) {
                    if (profiles.get(i).name().equalsIgnoreCase(name.strip())) {
                        return i;
                    }
                }
                return -1;
            }
        };
    }
}
