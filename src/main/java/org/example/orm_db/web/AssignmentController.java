package org.example.orm_db.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.example.orm_db.service.AssignmentService;
import org.example.orm_db.service.AssignmentService.StudentAssignments;
import org.example.orm_db.service.AssignmentService.SubmissionView;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api")
class AssignmentController {
    private final AssignmentService assignments;

    AssignmentController(AssignmentService assignments) {
        this.assignments = assignments;
    }

    @PostMapping("/lessons/{id}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse createAssignment(@PathVariable @Positive long id, @Valid @RequestBody AssignmentRequest request) {
        return new IdResponse(assignments.createAssignment(request.teacherId(), id, request.title(),
                request.description(), request.dueDate(), request.maxScore()).getId());
    }

    @PostMapping("/assignments/{id}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    SubmissionView submit(@PathVariable @Positive long id, @Valid @RequestBody SubmissionRequest request) {
        return SubmissionView.from(assignments.submitAssignment(request.studentId(), id, request.content()), id);
    }

    @GetMapping("/users/{id}/assignments")
    StudentAssignments listStudentAssignments(@PathVariable @Positive long id) {
        return assignments.getStudentAssignments(id);
    }

    @PutMapping("/submissions/{id}/grade")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void grade(@PathVariable @Positive long id, @Valid @RequestBody GradeRequest request) {
        assignments.gradeSubmission(request.teacherId(), id, request.score(), request.feedback());
    }

    record AssignmentRequest(@NotNull @Positive Long teacherId, @NotBlank @Size(max = 255) String title,
                             @NotBlank String description, LocalDate dueDate, @NotNull @Positive Integer maxScore) {
    }

    record SubmissionRequest(@NotNull @Positive Long studentId, @NotBlank String content) {
    }

    record GradeRequest(@NotNull @Positive Long teacherId, @NotNull @PositiveOrZero Integer score, String feedback) {
    }
}
