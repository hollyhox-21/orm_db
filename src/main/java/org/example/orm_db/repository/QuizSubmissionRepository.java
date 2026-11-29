package org.example.orm_db.repository;

import org.example.orm_db.entity.QuizSubmission;
import org.springframework.data.jpa.repository.EntityGraph;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuizSubmissionRepository extends JpaRepository<QuizSubmission, Long> {
    @EntityGraph(attributePaths = "quiz")
    List<QuizSubmission> findByStudentId(Long studentId);

    @EntityGraph(attributePaths = "student")
    List<QuizSubmission> findByQuizModuleCourseId(Long courseId);

    @EntityGraph(attributePaths = "student")
    List<QuizSubmission> findByQuizModuleId(Long moduleId);
}
