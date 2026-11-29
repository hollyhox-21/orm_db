package org.example.orm_db.web;

import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.example.orm_db.entity.EnrollmentStatus;
import org.example.orm_db.service.CourseService;
import org.example.orm_db.service.CourseService.CourseOutline;
import org.example.orm_db.service.EnrollmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;

@RestController
@RequestMapping("/api")
class CourseController {
    private final CourseService courses;
    private final EnrollmentService enrollments;

    CourseController(CourseService courses, EnrollmentService enrollments) {
        this.courses = courses;
        this.enrollments = enrollments;
    }

    @PostMapping("/courses")
    ResponseEntity<CourseOutline> createCourse(@Valid @RequestBody CourseRequest request) {
        var course = courses.createCourse(request.title(), request.description(), request.categoryId(),
                request.teacherId(), request.duration(), request.startDate());
        String location = "/api/courses/" + course.getId();
        return ResponseEntity.created(URI.create(location)).body(courses.getOutline(course.getId()));
    }

    @GetMapping("/courses/{id}")
    CourseOutline getCourse(@PathVariable @Positive long id) {
        return courses.getOutline(id);
    }

    @PutMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateCourse(@PathVariable @Positive long id, @Valid @RequestBody CourseUpdate request) {
        courses.updateCourse(id, request.title(), request.description(), request.teacherId());
    }

    @DeleteMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteCourse(@PathVariable @Positive long id) {
        courses.deleteCourse(id);
    }

    @PostMapping("/courses/{id}/enroll")
    @ResponseStatus(HttpStatus.CREATED)
    EnrollmentResponse enroll(@PathVariable @Positive long id, @RequestParam @Positive long user) {
        var enrollment = enrollments.enrollStudent(id, user);
        return new EnrollmentResponse(enrollment.getId(), id, user,
                enrollment.getEnrollDate(), enrollment.getStatus());
    }

    @DeleteMapping("/courses/{id}/enroll")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unenroll(@PathVariable @Positive long id, @RequestParam @Positive long user) {
        if (!enrollments.unenrollStudent(id, user)) {
            throw new EntityNotFoundException("Enrollment not found");
        }
    }

    @PostMapping("/courses/{id}/modules")
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse addModule(@PathVariable @Positive long id, @Valid @RequestBody ModuleRequest request) {
        return new IdResponse(courses.addModule(id, request.title(), request.orderIndex(),
                request.description()).getId());
    }

    @PostMapping("/modules/{id}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse addLesson(@PathVariable @Positive long id, @Valid @RequestBody LessonRequest request) {
        return new IdResponse(courses.addLesson(id, request.title(), request.content(), request.videoUrl()).getId());
    }

    @PutMapping("/lessons/{id}/schedule")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void scheduleLesson(@PathVariable @Positive long id, @Valid @RequestBody ScheduleRequest request) {
        courses.scheduleLesson(request.teacherId(), id, request.scheduledAt());
    }

    record CourseRequest(@NotBlank @Size(max = 255) String title, @NotBlank String description,
                         @NotNull @Positive Long categoryId, @NotNull @Positive Long teacherId,
                         @Size(max = 255) String duration, LocalDate startDate) {
    }

    record CourseUpdate(@NotBlank @Size(max = 255) String title, @NotBlank String description,
                        @NotNull @Positive Long teacherId) {
    }

    record ModuleRequest(@NotBlank @Size(max = 255) String title, @NotNull @PositiveOrZero Integer orderIndex,
                         @NotBlank String description) {
    }

    record LessonRequest(@NotBlank @Size(max = 255) String title, @NotBlank String content,
                         @Size(max = 255) String videoUrl) {
    }

    record ScheduleRequest(@NotNull @Positive Long teacherId, Instant scheduledAt) {
    }

    record EnrollmentResponse(long id, long courseId, long studentId, LocalDate enrollDate, EnrollmentStatus status) {
    }
}
