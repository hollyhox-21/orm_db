package org.example.orm_db.repository;

import org.example.orm_db.entity.Submission;
import org.springframework.data.jpa.repository.EntityGraph;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {
    boolean existsByAssignmentIdAndStudentId(Long assignmentId, Long studentId);

    @EntityGraph(attributePaths = "student")
    List<Submission> findByAssignmentId(Long assignmentId);

    @EntityGraph(attributePaths = "assignment")
    List<Submission> findByStudentId(Long studentId);
}
