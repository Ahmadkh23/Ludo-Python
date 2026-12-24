package com.eduludo.service;

import com.eduludo.Model.Question;
import com.eduludo.persistence.EncryptedQuestionRepository;
import com.eduludo.persistence.MiniJson;
import com.eduludo.persistence.QuestionJson;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Explains why the correct answer of a built-in question is correct (bonus feature). An explanation belongs to the
 * question's exact text and correct answer, so a question an admin wrote or changed never shows a wrong one.
 */
public final class ExplanationBook {

    private static final String RESOURCE = "/com/eduludo/explanations.json";

    private record Key(String text, String answer) {
        static Key of(Question q) {
            return new Key(q.text(), q.options().get(q.correctIndex()));
        }
    }

    private final Map<Key, String> why = new HashMap<>();

    /** @param byId explanations by question id, for the given questions */
    ExplanationBook(List<Question> questions, Map<?, ?> byId) {
        for (Question q : questions) {
            if (byId.get(String.valueOf(q.id())) instanceof String text && !text.isBlank()) {
                why.put(Key.of(q), text);
            }
        }
    }

    /** The explanations shipped with the game; an empty book if they cannot be read (the game works without). */
    public static ExplanationBook bundled() {
        try (InputStream in = ExplanationBook.class.getResourceAsStream(RESOURCE)) {
            if (in != null && MiniJson.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8)) instanceof Map<?, ?> m) {
                return new ExplanationBook(QuestionJson.fromJson(EncryptedQuestionRepository.readDefaultResource()), m);
            }
        } catch (IOException | RuntimeException e) {
            // explanations are an extra: without them the question dialog looks as before
        }
        return new ExplanationBook(List.of(), Map.of());
    }

    public Optional<String> explain(Question question) {
        return Optional.ofNullable(why.get(Key.of(question)));
    }
}
