package org.example.orm_db.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "quiz_submissions")
public class QuizSubmission extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false)
    private Instant takenAt;

    protected QuizSubmission() {
    }

    public QuizSubmission(Quiz quiz, User student, int score, Instant takenAt) {
        this.quiz = quiz;
        this.student = student;
        this.score = score;
        this.takenAt = takenAt;
    }

    public Quiz getQuiz() {
        return quiz;
    }

    public User getStudent() {
        return student;
    }

    public int getScore() {
        return score;
    }

    public Instant getTakenAt() {
        return takenAt;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public void setTakenAt(Instant takenAt) {
        this.takenAt = takenAt;
    }
}
