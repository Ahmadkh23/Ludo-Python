package com.eduludo.Model;

import java.util.Objects;

/**
 * One question a person answered, for the learning report. The question text and its answers are not stored, so
 * the file reveals nothing about the protected question bank.
 */
public record AnswerRecord(String player, String topic, QuestionLevel level, boolean correct, long answeredAtMillis) {

    public AnswerRecord {
        player = Objects.requireNonNull(player, "player").strip();
        topic = topic == null ? "" : topic;
        Objects.requireNonNull(level, "level");
        if (player.isEmpty()) {
            throw new IllegalArgumentException("The player needs a name");
        }
    }
}
