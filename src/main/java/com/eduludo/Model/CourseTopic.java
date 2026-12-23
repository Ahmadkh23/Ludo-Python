package com.eduludo.Model;

import java.util.List;
import java.util.Locale;

/**
 * The main topics of the course. The questions carry fine topics such as "Kanban" or "Boundary value analysis";
 * the learning report groups them here, so a few answers already say something about a topic.
 */
public enum CourseTopic {
    REQUIREMENTS("Requirements", "requirement", "user stor", "moscow"),
    REVIEWS("Reviews", "review", "inspection", "walkthrough"),
    MAINTENANCE("Maintenance and Git", "maintenance", "refactoring", "technical debt", "evolution", "legacy",
            "version control"),
    ARCHITECTURE("Architecture and design", "architecture", "mvc", "design"),
    TESTING("Testing and QA", "qa", "testing", "partitioning", "boundary", "coverage", "complexity"),
    PROCESS("Development process", "agile", "scrum", "kanban", "waterfall", "spiral", "process", "definition of done"),
    /** Topics an admin invented that match none of the above. */
    OTHER("Other topics");

    private final String displayName;
    private final List<String> words;

    CourseTopic(String displayName, String... words) {
        this.displayName = displayName;
        this.words = List.of(words);
    }

    public String displayName() {
        return displayName;
    }

    /** The course topic of a question's own topic; the first match in the order above wins. */
    public static CourseTopic of(String topic) {
        String t = topic == null ? "" : topic.toLowerCase(Locale.ROOT);
        for (CourseTopic c : values()) {
            if (c.words.stream().anyMatch(t::contains)) {
                return c;
            }
        }
        return OTHER;
    }
}
