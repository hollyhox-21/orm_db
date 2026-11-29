package org.example.orm_db.service;

import jakarta.persistence.EntityNotFoundException;
import org.example.orm_db.entity.Course;
import org.example.orm_db.entity.Lesson;
import org.example.orm_db.entity.Module;
import org.example.orm_db.entity.Role;
import org.example.orm_db.entity.User;
import org.example.orm_db.repository.CategoryRepository;
import org.example.orm_db.repository.CourseRepository;
import org.example.orm_db.repository.LessonRepository;
import org.example.orm_db.repository.ModuleRepository;
import org.example.orm_db.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.example.orm_db.service.ServiceChecks.*;

@Service
@Transactional
public class CourseService {
    private final CourseRepository courses;
    private final UserRepository users;
    private final CategoryRepository categories;
    private final ModuleRepository modules;
    private final LessonRepository lessons;

    public CourseService(CourseRepository courses, UserRepository users, CategoryRepository categories,
                         ModuleRepository modules, LessonRepository lessons) {
        this.courses = courses;
        this.users = users;
        this.categories = categories;
        this.modules = modules;
        this.lessons = lessons;
    }

    public Course createCourse(String title, String description, long categoryId, long teacherId,
                               String duration, LocalDate startDate) {
        return courses.save(new Course(title, description, require(categories, categoryId, "Category"),
                teacher(teacherId), duration, startDate));
    }

    public void updateCourse(long courseId, String title, String description, long teacherId) {
        Course course = require(courses, courseId, "Course");
        course.setTitle(title);
        course.setDescription(description);
        course.setTeacher(teacher(teacherId));
    }

    public void deleteCourse(long courseId) {
        courses.delete(require(courses, courseId, "Course"));
    }

    public Module addModule(long courseId, String title, int orderIndex, String description) {
        Course course = require(courses, courseId, "Course");
        check(orderIndex >= 0, "Module order must be nonnegative");
        return modules.save(course.addModule(title, orderIndex, description));
    }

    public Lesson addLesson(long moduleId, String title, String content, String videoUrl) {
        Module module = require(modules, moduleId, "Module");
        return lessons.save(module.addLesson(title, content, videoUrl));
    }

    public void scheduleLesson(long teacherId, long lessonId, Instant scheduledAt) {
        Lesson lesson = require(lessons, lessonId, "Lesson");
        requireTeacher(teacherId, lesson.getModule().getCourse().getTeacher());
        lesson.setScheduledAt(scheduledAt);
    }

    @Transactional(readOnly = true)
    public CourseOutline getOutline(long courseId) {
        Course course = courses.findWithModulesById(courseId)
                .orElseThrow(() -> new EntityNotFoundException("Course " + courseId + " not found"));
        return new CourseOutline(course.getId(), course.getTitle(), course.getDescription(), course.getCategory().getId(),
                course.getTeacher().getId(), course.getDuration(), course.getStartDate(), course.getModules().stream()
                .map(module -> new ModuleOutline(module.getId(), module.getTitle(), module.getLessons().stream()
                        .map(lesson -> new LessonOutline(lesson.getId(), lesson.getTitle(), lesson.getScheduledAt())).toList()))
                .toList());
    }

    private User teacher(long id) {
        User user = require(users, id, "User");
        requireRole(user, Role.TEACHER);
        return user;
    }

    public record CourseOutline(long id, String title, String description, long categoryId, long teacherId,
                                String duration, LocalDate startDate, List<ModuleOutline> modules) {
    }

    public record ModuleOutline(long id, String title, List<LessonOutline> lessons) {
    }

    public record LessonOutline(long id, String title, Instant scheduledAt) {
    }
}
