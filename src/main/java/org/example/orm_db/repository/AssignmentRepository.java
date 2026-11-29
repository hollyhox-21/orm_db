package org.example.orm_db.repository;

import org.example.orm_db.entity.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    @Query("""
            select a from Assignment a
            join a.lesson.module.course c
            where exists (
                select e.id from Enrollment e where e.course = c and e.student.id = :studentId
            )
            order by a.id
            """)
    List<Assignment> findAvailableToStudent(long studentId);
}
