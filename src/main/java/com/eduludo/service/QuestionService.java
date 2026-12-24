package com.eduludo.service;

import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.Model.QuestionProvider;
import com.eduludo.persistence.QuestionRepository;
import com.eduludo.security.AdminSession;
import com.eduludo.security.AuthService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The only way to reach the question bank.
 * <ul>
 *   <li>Players (the game) get one random question of a level through {@link #draw(QuestionLevel)}. Questions
 *       don't repeat until every question of that level has been used.</li>
 *   <li>Viewing the full bank (with the answers) and adding, editing or deleting questions need a valid
 *       {@link AdminSession}. The check is done here in the service layer, so the UI can't skip it.</li>
 *   <li>The bank must keep at least {@value #MIN_TOTAL} questions and at least {@value #MIN_PER_LEVEL} questions
 *       of each level (a change that would go below is refused).</li>
 * </ul>
 */
public final class QuestionService implements QuestionProvider, com.eduludo.security.BankOwner {

    public static final int MIN_TOTAL = 30;
    /** SRS FR-10.5: an admin change may not leave fewer than 10 questions of a level. */
    public static final int MIN_PER_LEVEL = 10;

    private final QuestionRepository repository;
    private final AuthService auth;
    private final Random rng;
    private List<Question> questions;
    private final Map<QuestionLevel, List<Question>> bags = new EnumMap<>(QuestionLevel.class);

    public QuestionService(QuestionRepository repository, AuthService auth, Random rng) {
        this.repository = repository;
        this.auth = auth;
        this.rng = rng;
        this.questions = new ArrayList<>(repository.loadAll());
    }

    // ------------------------------------------------------------ player access

    @Override
    public synchronized Question draw(QuestionLevel level) {
        List<Question> bag = bags.computeIfAbsent(level, l -> new ArrayList<>());
        if (bag.isEmpty()) {
            for (Question q : questions) {
                if (q.level() == level) {
                    bag.add(q);
                }
            }
            if (bag.isEmpty()) {
                throw new IllegalStateException("The question bank has no " + level.displayName() + " questions");
            }
            Collections.shuffle(bag, rng);
        }
        return bag.remove(bag.size() - 1);
    }

    /**
     * Like {@link #draw(QuestionLevel)}, but never returns a question whose id is in {@code asked} (the questions
     * this game already asked, also before it was saved and resumed). When every question of the level is in
     * {@code asked}, the ids of that level are removed from it and a new round starts. The id of the returned
     * question is added to {@code asked}.
     */
    @Override
    public synchronized Question draw(QuestionLevel level, java.util.Set<Integer> asked) {
        List<Question> ofLevel = new ArrayList<>();
        for (Question q : questions) {
            if (q.level() == level) {
                ofLevel.add(q);
            }
        }
        if (ofLevel.isEmpty()) {
            throw new IllegalStateException("The question bank has no " + level.displayName() + " questions");
        }
        if (ofLevel.stream().allMatch(q -> asked.contains(q.id()))) {
            ofLevel.forEach(q -> asked.remove(q.id()));
        }
        List<Question> bag = bags.computeIfAbsent(level, l -> new ArrayList<>());
        bag.removeIf(q -> asked.contains(q.id()) || !questions.contains(q));
        if (bag.isEmpty()) {
            for (Question q : ofLevel) {
                if (!asked.contains(q.id())) {
                    bag.add(q);
                }
            }
            Collections.shuffle(bag, rng);
        }
        Question q = bag.remove(bag.size() - 1);
        asked.add(q.id());
        return q;
    }

    /**
     * Why no game can start with this bank (SRS FR-1.7, FR-5.1), or null when it has at least {@value #MIN_TOTAL}
     * questions and at least {@value #MIN_PER_LEVEL} of every level. Checked whenever the Setup screen is shown, so an
     * imported or damaged bank that is too small is caught before a game starts.
     */
    public synchronized String bankProblem() {
        Map<QuestionLevel, Integer> counts = countByLevel();
        StringBuilder missing = new StringBuilder();
        for (QuestionLevel l : QuestionLevel.values()) {
            if (counts.get(l) < MIN_PER_LEVEL) {
                missing.append(missing.length() == 0 ? "" : ", ").append(l.displayName()).append(": ").append(counts.get(l));
            }
        }
        if (questions.size() >= MIN_TOTAL && missing.length() == 0) {
            return null;
        }
        return "The question bank needs at least " + MIN_TOTAL + " questions and " + MIN_PER_LEVEL
                + " per level (now " + questions.size() + (missing.length() == 0 ? "" : "; " + missing)
                + "). Add questions in Question management.";
    }

    /** Number of questions per level (no answers revealed), shown on the start screen. */
    public synchronized Map<QuestionLevel, Integer> countByLevel() {
        Map<QuestionLevel, Integer> counts = new EnumMap<>(QuestionLevel.class);
        for (QuestionLevel l : QuestionLevel.values()) {
            counts.put(l, 0);
        }
        for (Question q : questions) {
            counts.merge(q.level(), 1, Integer::sum);
        }
        return counts;
    }

    // ------------------------------------------------------------ owner of the bank

    @Override
    public synchronized String owner() {
        return repository.owner();
    }

    @Override
    public synchronized void setOwner(String ownerId) {
        repository.setOwner(ownerId);
    }

    /**
     * Used when the admin password file is missing: puts back the original questions (the changed bank is kept as
     * a backup file) and removes the owner, so a new admin password can be set. The changed questions stay
     * protected, because they are not opened for the new admin.
     *
     * @throws SecurityException unless the password file is really missing
     */
    public synchronized void resetForNewAdmin() {
        if (!auth.isPasswordFileMissing()) {
            throw new SecurityException("The question bank can only be reset this way when the admin password file is missing");
        }
        questions = new ArrayList<>(repository.resetToDefaults());
        bags.clear();
    }

    // ------------------------------------------------------------ admin access

    public synchronized List<Question> listAll(AdminSession session) {
        auth.requireValid(session);
        return List.copyOf(questions);
    }

    /** Adds a question (its id is assigned automatically) and returns the stored copy. */
    public synchronized Question add(AdminSession session, Question question) {
        auth.requireValid(session);
        requireTopic(question);
        int nextId = questions.stream().mapToInt(Question::id).max().orElse(0) + 1;
        Question stored = question.withId(nextId);
        List<Question> updated = new ArrayList<>(questions);
        updated.add(stored);
        commit(updated);
        return stored;
    }

    public synchronized void update(AdminSession session, Question question) {
        auth.requireValid(session);
        List<Question> updated = new ArrayList<>(questions);
        int idx = indexOf(question.id());
        Question old = updated.get(idx);
        if (!old.topic().isBlank()) {
            requireTopic(question); // an old question without a topic can still be edited (and undone)
        }
        updated.set(idx, question);
        if (old.level() != question.level()) {
            checkLevelsStillCovered(updated);
        }
        commit(updated);
    }

    /** SRS FR-10.4: a question the admin adds or edits needs a topic. */
    private static void requireTopic(Question question) {
        if (question.topic().isBlank()) {
            throw new IllegalArgumentException("Topic must not be empty");
        }
    }

    /**
     * Puts a question back with its own id, as it was before it was deleted (used to undo a delete and to redo
     * an add, so the question keeps the same number).
     *
     * @throws IllegalStateException if a question with that id exists already
     */
    public synchronized void restore(AdminSession session, Question question) {
        auth.requireValid(session);
        if (questions.stream().anyMatch(q -> q.id() == question.id())) {
            throw new IllegalStateException("Question #" + question.id() + " already exists");
        }
        List<Question> updated = new ArrayList<>(questions);
        updated.add(question);
        updated.sort(java.util.Comparator.comparingInt(Question::id));
        commit(updated);
    }

    /** The stored question with this id. */
    public synchronized Question find(AdminSession session, int questionId) {
        auth.requireValid(session);
        return questions.get(indexOf(questionId));
    }

    public synchronized void delete(AdminSession session, int questionId) {
        auth.requireValid(session);
        if (questions.size() <= MIN_TOTAL) {
            throw new IllegalStateException("The bank must keep at least " + MIN_TOTAL
                    + " questions. Add a new question before deleting this one, or edit it instead.");
        }
        List<Question> updated = new ArrayList<>(questions);
        updated.remove(indexOf(questionId));
        checkLevelsStillCovered(updated);
        commit(updated);
    }

    private void checkLevelsStillCovered(List<Question> list) {
        for (QuestionLevel l : QuestionLevel.values()) {
            long left = list.stream().filter(q -> q.level() == l).count();
            if (left < MIN_PER_LEVEL && left < questions.stream().filter(q -> q.level() == l).count()) {
                throw new IllegalStateException("At least " + MIN_PER_LEVEL + " " + l.displayName()
                        + " questions must remain (there would be " + left + ").");
            }
        }
    }

    private int indexOf(int id) {
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).id() == id) {
                return i;
            }
        }
        throw new IllegalArgumentException("No question with id " + id);
    }

    private void commit(List<Question> updated) {
        repository.saveAll(updated);
        questions = updated;
        bags.clear();
    }
}

