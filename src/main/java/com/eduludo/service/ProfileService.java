package com.eduludo.service;

import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Profile;
import com.eduludo.persistence.ProfileRepository;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * SRS FR-12.1: create a profile (unique name under FR-1.2, preferred colour), change its colour and delete it.
 * The stored history is never changed by a profile action.
 */
public final class ProfileService {

    private final ProfileRepository repository;

    public ProfileService(ProfileRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public List<Profile> list() {
        return repository.loadAll();
    }

    /** @throws IllegalArgumentException for an invalid or duplicate name (ignoring case) */
    public Profile create(String name, PlayerColor colour) {
        Profile p = new Profile(name, colour);
        if (find(p.name()).isPresent()) {
            throw new IllegalArgumentException("A profile named " + p.name() + " already exists.");
        }
        repository.add(p);
        return p;
    }

    public void changeColour(String name, PlayerColor colour) {
        repository.changeColour(name, Objects.requireNonNull(colour, "colour"));
    }

    public void delete(String name) {
        repository.delete(name);
    }

    /** The profile with this name, ignoring case. */
    public Optional<Profile> find(String name) {
        String n = name == null ? "" : name.strip();
        return list().stream().filter(p -> p.name().equalsIgnoreCase(n)).findFirst();
    }
}
