package com.eduludo.Model;

import java.util.Objects;

/**
 * A saved player profile (SRS FR-12.1): a name that follows the FR-1.2 name rules and a preferred colour.
 * Profiles are optional; guest names keep working.
 */
public record Profile(String name, PlayerColor colour) {

    public Profile {
        name = Objects.requireNonNull(name, "name").strip();
        Objects.requireNonNull(colour, "colour");
        String problem = nameProblem(name);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
    }

    /** The FR-1.2 rules for a player name; null when the name is valid. */
    public static String nameProblem(String name) {
        String n = name == null ? "" : name.strip();
        if (n.isEmpty()) {
            return "Every player needs a name.";
        }
        if (n.length() > Game.Builder.MAX_NAME_LENGTH) {
            return "Names can have at most " + Game.Builder.MAX_NAME_LENGTH + " characters.";
        }
        if (n.indexOf(',') >= 0 || n.indexOf('"') >= 0 || n.indexOf('\n') >= 0 || n.indexOf('\r') >= 0) {
            return "Names cannot contain commas, quotation marks or line breaks.";
        }
        return null;
    }
}
