package org.example.orm_db.service;

import jakarta.persistence.EntityNotFoundException;
import org.example.orm_db.entity.BaseEntity;
import org.example.orm_db.entity.Role;
import org.example.orm_db.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Objects;

final class ServiceChecks {
    private ServiceChecks() {
    }

    static <T extends BaseEntity> T require(JpaRepository<T, Long> repository, long id, String name) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(name + " " + id + " not found"));
    }

    static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    static void requireRole(User user, Role role) {
        check(user.getRole() == role, "Expected role " + role);
    }

    static void requireTeacher(long teacherId, User courseTeacher) {
        requireRole(courseTeacher, Role.TEACHER);
        check(Objects.equals(courseTeacher.getId(), teacherId), "Only the course teacher may do this");
    }
}
