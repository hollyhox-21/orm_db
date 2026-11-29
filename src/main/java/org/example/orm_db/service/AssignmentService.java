package org.example.orm_db.service;

import org.example.orm_db.entity.Assignment;
import org.example.orm_db.entity.Lesson;
import org.example.orm_db.entity.Role;
import org.example.orm_db.entity.Submission;
import org.example.orm_db.entity.User;
import org.example.orm_db.repository.AssignmentRepository;
import org.example.orm_db.repository.LessonRepository;
import org.example.orm_db.repository.SubmissionRepository;
import org.example.orm_db.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.example.orm_db.service.ServiceChecks.*;

@Service
@Transactional
public class AssignmentService {
    private final AssignmentRepository assignments;
    private final LessonRepository lessons;
    private final SubmissionRepository submissions;
    private final UserRepository users;
    private final EnrollmentService enrollments;

    public AssignmentService(AssignmentRepository assignments, LessonRepository lessons,
                             SubmissionRepository submissions, UserRepository users, EnrollmentService enrollments) {
        this.assignments = assignments;
        this.lessons = lessons;
        this.submissions = submissions;
        this.users = users;
        this.enrollments = enrollments;
    }

    public Assignment createAssignment(long teacherId, long lessonId, String title, String description,
                                       LocalDate dueDate, int maxScore) {
        Lesson lesson = require(lessons, lessonId, "Lesson");
        requireTeacher(teacherId, lesson.getModule().getCourse().getTeacher());
        check(maxScore > 0, "Maximum score must be positive");
        return assignments.save(lesson.addAssignment(title, description, dueDate, maxScore));
    }

    public Submission submitAssignment(long studentId, long assignmentId, String content) {
        User student = require(users, studentId, "User");
        requireRole(student, Role.STUDENT);
        Assignment assignment = require(assignments, assignmentId, "Assignment");
        enrollments.requireEnrollment(assignment.getLesson().getModule().getCourse().getId(), studentId);
        check(content != null && !content.isBlank(), "Submission content is required");
        check(!submissions.existsByAssignmentIdAndStudentId(assignmentId, studentId), "Work was already submitted");
        return submissions.save(assignment.addSubmission(student, Instant.now(), content));
    }

    public void gradeSubmission(long teacherId, long submissionId, int score, String feedback) {
        Submission submission = require(submissions, submissionId, "Submission");
        Assignment assignment = submission.getAssignment();
        requireTeacher(teacherId, assignment.getLesson().getModule().getCourse().getTeacher());
        check(score >= 0 && score <= assignment.getMaxScore(), "Score is outside the allowed range");
        submission.grade(score, feedback);
    }

    @Transactional(readOnly = true)
    public List<Submission> listForAssignment(long teacherId, long assignmentId) {
        Assignment assignment = require(assignments, assignmentId, "Assignment");
        requireTeacher(teacherId, assignment.getLesson().getModule().getCourse().getTeacher());
        return submissions.findByAssignmentId(assignmentId);
    }

    @Transactional(readOnly = true)
    public List<Submission> listForStudent(long studentId) {
        return submissions.findByStudentId(studentId);
    }

    @Transactional(readOnly = true)
    public StudentAssignments getStudentAssignments(long studentId) {
        requireRole(require(users, studentId, "User"), Role.STUDENT);
        List<AssignmentView> available = assignments.findAvailableToStudent(studentId).stream()
                .map(assignment -> new AssignmentView(assignment.getId(), assignment.getTitle(),
                        assignment.getDescription(), assignment.getDueDate(), assignment.getMaxScore()))
                .toList();
        List<SubmissionView> submitted = submissions.findByStudentId(studentId).stream()
                .map(submission -> SubmissionView.from(submission, submission.getAssignment().getId()))
                .toList();
        return new StudentAssignments(available, submitted);
    }

    public record StudentAssignments(List<AssignmentView> assignments, List<SubmissionView> submissions) {
    }

    public record AssignmentView(long id, String title, String description, LocalDate dueDate, int maxScore) {
    }

    public record SubmissionView(long id, long assignmentId, Instant submittedAt, String content,
                                 String status, Integer score, String feedback) {
        public static SubmissionView from(Submission submission, long assignmentId) {
            return new SubmissionView(submission.getId(), assignmentId, submission.getSubmittedAt(),
                    submission.getContent(), submission.getStatus().name(), submission.getScore(),
                    submission.getFeedback());
        }
    }
}
