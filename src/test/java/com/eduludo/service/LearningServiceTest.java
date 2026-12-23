package com.eduludo.service;

import com.eduludo.Model.CourseTopic;
import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.persistence.AnswerRepository;
import com.eduludo.persistence.EncryptedQuestionRepository;
import com.eduludo.persistence.QuestionJson;
import com.eduludo.persistence.SqliteAnswerRepository;
import com.eduludo.service.LearningService.Verdict;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bonus features: the learning report and the explanations of the correct answers. */
class LearningServiceTest {

    private static Question about(String topic) {
        return new Question(1, QuestionLevel.HARD, topic, "Q", List.of("a", "b", "c", "d"), 0);
    }

    private static void answer(LearningService s, String player, String topic, int right, int wrong) {
        for (int i = 0; i < right + wrong; i++) {
            s.record(player, about(topic), i < right);
        }
    }

    @Test
    void theReportShowsStrongAndWeakTopicsPerPlayer() {
        LearningService s = new LearningService(AnswerRepository.inMemory());
        assertTrue(s.reports().isEmpty());
        answer(s, "Dana", "Scrum", 2, 0);
        answer(s, "dana", "Kanban", 1, 1); // same person and same course topic as Scrum: 3 of 4
        answer(s, "Dana", "Boundary value analysis", 1, 3);
        answer(s, "Dana", "Refactoring", 0, 2);
        answer(s, "Dana", "MVC", 2, 1);
        answer(s, "Ben", "Scrum", 1, 0);

        List<LearningService.Report> all = s.reports();
        assertEquals(List.of("Ben", "Dana"), all.stream().map(LearningService.Report::player).toList());
        LearningService.Report dana = all.get(1);
        assertEquals(13, dana.answered());
        assertEquals(6, dana.correct());
        assertEquals(46, dana.percent());
        assertEquals(Verdict.STRONG, score(dana, CourseTopic.PROCESS).verdict());
        assertEquals(75, score(dana, CourseTopic.PROCESS).percent());
        assertEquals(Verdict.PRACTISE, score(dana, CourseTopic.TESTING).verdict());
        assertEquals(Verdict.GETTING_THERE, score(dana, CourseTopic.ARCHITECTURE).verdict());
        assertEquals(Verdict.TOO_FEW, score(dana, CourseTopic.MAINTENANCE).verdict());
        assertEquals(CourseTopic.PROCESS, dana.strongest().orElseThrow().topic());
        assertEquals(CourseTopic.TESTING, dana.practiseNext().orElseThrow().topic(),
                "0 of 2 in maintenance is too little to judge");
        assertTrue(all.get(0).strongest().isEmpty());
    }

    private static LearningService.TopicScore score(LearningService.Report r, CourseTopic topic) {
        return r.topics().stream().filter(t -> t.topic() == topic).findFirst().orElseThrow();
    }

    @Test
    void answersAreStillThereAfterTheProgramIsClosed() throws Exception {
        Path file = Files.createTempDirectory("learning").resolve("new folder").resolve("learning.db");
        assertTrue(new LearningService(new SqliteAnswerRepository(file)).reports().isEmpty());
        assertFalse(Files.exists(file), "looking at the empty report creates no file");
        answer(new LearningService(new SqliteAnswerRepository(file), () -> 5L), "O'Neil; --", "QA", 1, 1);
        SqliteAnswerRepository reopened = new SqliteAnswerRepository(file);
        assertEquals(5L, reopened.loadAll().get(0).answeredAtMillis());
        LearningService.Report r = new LearningService(reopened).reports().get(0);
        assertEquals("O'Neil; --", r.player());
        assertEquals(1, r.correct());
        assertEquals(2, r.answered());
    }

    @Test
    void everyBuiltInQuestionHasACourseTopicAndAnExplanation() {
        ExplanationBook book = ExplanationBook.bundled();
        List<String> texts = new ArrayList<>();
        for (Question q : QuestionJson.fromJson(EncryptedQuestionRepository.readDefaultResource())) {
            assertNotEquals(CourseTopic.OTHER, CourseTopic.of(q.topic()), q.topic());
            texts.add(book.explain(q).orElseThrow(() -> new AssertionError("no explanation for question " + q.id())));
        }
        assertEquals(76, texts.stream().distinct().count());
        assertEquals(CourseTopic.OTHER, CourseTopic.of("Cooking"));
        assertEquals(CourseTopic.OTHER, CourseTopic.of(null));
        assertEquals(CourseTopic.REVIEWS, CourseTopic.of("Inspection process"));
        assertEquals(CourseTopic.REQUIREMENTS, CourseTopic.of("Requirements validation"));
    }

    @Test
    void aChangedQuestionShowsNoOldExplanation() {
        ExplanationBook book = ExplanationBook.bundled();
        Question q = QuestionJson.fromJson(EncryptedQuestionRepository.readDefaultResource()).get(0);
        assertTrue(book.explain(q.withId(999)).isPresent(), "the id does not matter");
        assertTrue(book.explain(new Question(q.id(), q.level(), q.topic(), q.text() + " (new)", q.options(),
                q.correctIndex())).isEmpty());
        assertTrue(book.explain(new Question(q.id(), q.level(), q.topic(), q.text(), q.options(),
                (q.correctIndex() + 1) % 4)).isEmpty(), "another correct answer needs another explanation");
    }
}
