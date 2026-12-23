package com.eduludo.service;

import com.eduludo.Model.AnswerRecord;
import com.eduludo.Model.CourseTopic;
import com.eduludo.Model.Question;
import com.eduludo.persistence.AnswerRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.LongSupplier;

/** The learning report: what each person knows well and what to practise, from the questions answered in games. */
public final class LearningService {

    /** A topic is judged only after this many answers; one lucky guess says nothing. */
    public static final int MIN_ANSWERS = 3;
    private static final int STRONG_PERCENT = 75;
    private static final int PRACTISE_PERCENT = 50;

    /** How well a topic is known. */
    public enum Verdict {
        STRONG("Strong"), GETTING_THERE("Getting there"), PRACTISE("Practise this"), TOO_FEW("Too few answers");

        private final String text;

        Verdict(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }
    }

    /** Right and total answers of one topic. */
    public record TopicScore(CourseTopic topic, int correct, int answered) {

        public int percent() {
            return LearningService.percent(correct, answered);
        }

        public Verdict verdict() {
            if (answered < MIN_ANSWERS) {
                return Verdict.TOO_FEW;
            }
            return percent() >= STRONG_PERCENT ? Verdict.STRONG
                    : percent() >= PRACTISE_PERCENT ? Verdict.GETTING_THERE : Verdict.PRACTISE;
        }
    }

    /** The report of one person; topics that never came up are not listed. */
    public record Report(String player, int correct, int answered, List<TopicScore> topics) {

        public Report {
            topics = List.copyOf(topics);
        }

        public int percent() {
            return LearningService.percent(correct, answered);
        }

        /** The best topic with enough answers, if it is known well. */
        public Optional<TopicScore> strongest() {
            return topics.stream().filter(t -> t.verdict() == Verdict.STRONG)
                    .max((a, b) -> Integer.compare(a.percent(), b.percent()));
        }

        /** The weakest topic with enough answers, unless everything is strong. */
        public Optional<TopicScore> practiseNext() {
            return topics.stream().filter(t -> t.verdict() == Verdict.PRACTISE || t.verdict() == Verdict.GETTING_THERE)
                    .min((a, b) -> Integer.compare(a.percent(), b.percent()));
        }
    }

    private final AnswerRepository answers;
    private final LongSupplier clock;

    public LearningService(AnswerRepository answers) {
        this(answers, System::currentTimeMillis);
    }

    LearningService(AnswerRepository answers, LongSupplier clock) {
        this.answers = answers;
        this.clock = clock;
    }

    public void record(String player, Question question, boolean correct) {
        answers.add(new AnswerRecord(player, question.topic(), question.level(), correct, clock.getAsLong()));
    }

    /** One report per person, ordered by name; names are compared ignoring case, as in the statistics. */
    public List<Report> reports() {
        Map<String, List<AnswerRecord>> byPlayer = new TreeMap<>();
        for (AnswerRecord a : answers.loadAll()) {
            byPlayer.computeIfAbsent(a.player().toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(a);
        }
        return byPlayer.values().stream().map(LearningService::report).toList();
    }

    private static Report report(List<AnswerRecord> mine) {
        List<TopicScore> topics = new ArrayList<>();
        for (CourseTopic topic : CourseTopic.values()) {
            List<AnswerRecord> of = mine.stream().filter(a -> CourseTopic.of(a.topic()) == topic).toList();
            if (!of.isEmpty()) {
                topics.add(new TopicScore(topic, countCorrect(of), of.size()));
            }
        }
        return new Report(mine.get(mine.size() - 1).player(), countCorrect(mine), mine.size(), topics);
    }

    private static int countCorrect(List<AnswerRecord> list) {
        return (int) list.stream().filter(AnswerRecord::correct).count();
    }

    private static int percent(int part, int all) {
        return all == 0 ? 0 : (int) Math.round(100.0 * part / all);
    }
}
