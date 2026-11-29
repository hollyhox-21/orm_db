package org.example.orm_db.service;

import org.example.orm_db.entity.Course;
import org.example.orm_db.entity.Enrollment;
import org.example.orm_db.entity.EnrollmentStatus;
import org.example.orm_db.entity.Role;
import org.example.orm_db.entity.User;
import org.example.orm_db.repository.CourseRepository;
import org.example.orm_db.repository.EnrollmentRepository;
import org.example.orm_db.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.example.orm_db.service.ServiceChecks.*;

@Service
@Transactional
public class EnrollmentService {
    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;
    private final UserRepository users;

    public EnrollmentService(EnrollmentRepository enrollments, CourseRepository courses, UserRepository users) {
        this.enrollments = enrollments;
        this.courses = courses;
        this.users = users;
    }

    public Enrollment enrollStudent(long courseId, long studentId) {
        User student = require(users, studentId, "User");
        requireRole(student, Role.STUDENT);
        Course course = require(courses, courseId, "Course");
        check(!enrollments.existsByCourseIdAndStudentId(courseId, studentId), "Student is already enrolled");
        return enrollments.save(course.addEnrollment(student, LocalDate.now(), EnrollmentStatus.ACTIVE));
    }

    public boolean unenrollStudent(long courseId, long studentId) {
        return enrollments.findByCourseIdAndStudentId(courseId, studentId)
                .map(enrollment -> enrollment.getCourse().getEnrollments().remove(enrollment))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public List<User> listStudents(long courseId) {
        return enrollments.findByCourseId(courseId).stream().map(Enrollment::getStudent).toList();
    }

    @Transactional(readOnly = true)
    public List<Course> listCourses(long studentId) {
        return enrollments.findByStudentId(studentId).stream().map(Enrollment::getCourse).toList();
    }

    @Transactional(readOnly = true)
    public void requireEnrollment(long courseId, long studentId) {
        check(enrollments.existsByCourseIdAndStudentId(courseId, studentId), "Student must be enrolled in the course");
    }
}
