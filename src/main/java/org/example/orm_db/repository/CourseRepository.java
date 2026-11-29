package org.example.orm_db.repository;

import org.example.orm_db.entity.Course;
import org.springframework.data.jpa.repository.EntityGraph;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {
    @EntityGraph(attributePaths = "modules")
    Optional<Course> findWithModulesById(Long id);
}
