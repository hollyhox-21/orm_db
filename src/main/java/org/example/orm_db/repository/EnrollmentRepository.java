package org.example.orm_db.repository;

import org.example.orm_db.entity.Enrollment;
import org.springframework.data.jpa.repository.EntityGraph;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    boolean existsByCourseIdAndStudentId(Long courseId, Long studentId);

    Optional<Enrollment> findByCourseIdAndStudentId(Long courseId, Long studentId);

    @EntityGraph(attributePaths = "student")
    List<Enrollment> findByCourseId(Long courseId);

    @EntityGraph(attributePaths = "course")
    List<Enrollment> findByStudentId(Long studentId);
}
