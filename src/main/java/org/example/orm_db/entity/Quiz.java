package org.example.orm_db.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quizzes")
public class Quiz extends BaseEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "module_id", nullable = false, unique = true)
    private Module module;

    @Column(nullable = false)
    private String title;

    private Integer timeLimit;

    @OneToMany(mappedBy = "quiz", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Question> questions = new ArrayList<>();

    @OneToMany(mappedBy = "quiz", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private List<QuizSubmission> results = new ArrayList<>();

    protected Quiz() {
    }

    public Quiz(Module module, String title, Integer timeLimit) {
        this.module = module;
        this.title = title;
        this.timeLimit = timeLimit;
    }

    public Module getModule() {
        return module;
    }

    public String getTitle() {
        return title;
    }

    public Integer getTimeLimit() {
        return timeLimit;
    }

    public List<Question> getQuestions() {
        return questions;
    }

    public List<QuizSubmission> getResults() {
        return results;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setTimeLimit(Integer timeLimit) {
        this.timeLimit = timeLimit;
    }

    public Question addQuestion(String text, QuestionType type) {
        Question child = new Question(this, text, type);
        questions.add(child);
        return child;
    }

    public QuizSubmission addQuizSubmission(User student, int score, Instant takenAt) {
        QuizSubmission child = new QuizSubmission(this, student, score, takenAt);
        results.add(child);
        return child;
    }
}
