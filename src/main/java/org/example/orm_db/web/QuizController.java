package org.example.orm_db.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.example.orm_db.entity.QuestionType;
import org.example.orm_db.service.QuizService;
import org.example.orm_db.service.QuizService.OptionDraft;
import org.example.orm_db.service.QuizService.QuestionDraft;
import org.example.orm_db.service.QuizService.QuizView;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api")
class QuizController {
    private final QuizService quizzes;

    QuizController(QuizService quizzes) {
        this.quizzes = quizzes;
    }

    @PostMapping("/modules/{id}/quiz")
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse create(@PathVariable @Positive long id, @Valid @RequestBody QuizRequest request) {
        List<QuestionDraft> questions = request.questions().stream()
                .map(question -> new QuestionDraft(question.text(), question.type(), question.options().stream()
                        .map(option -> new OptionDraft(option.text(), option.correct())).toList()))
                .toList();
        return new IdResponse(quizzes.createQuiz(request.teacherId(), id, request.title(), request.timeLimit(),
                questions).getId());
    }

    @GetMapping("/quizzes/{id}")
    QuizView get(@PathVariable @Positive long id) {
        return quizzes.getQuiz(id);
    }

    @PostMapping("/quizzes/{id}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    QuizResultResponse submit(@PathVariable @Positive long id, @Valid @RequestBody QuizSubmissionRequest request) {
        var result = quizzes.takeQuiz(request.studentId(), id, request.answers());
        return new QuizResultResponse(result.getId(), id, request.studentId(), result.getScore(), result.getTakenAt());
    }

    record QuizRequest(@NotNull @Positive Long teacherId, @NotBlank @Size(max = 255) String title,
                       @Positive Integer timeLimit, @NotEmpty List<@NotNull @Valid QuestionRequest> questions) {
    }

    record QuestionRequest(@NotBlank String text, @NotNull QuestionType type,
                           @NotNull @Size(min = 2) List<@NotNull @Valid OptionRequest> options) {
    }

    record OptionRequest(@NotBlank String text, @NotNull Boolean correct) {
    }

    record QuizSubmissionRequest(@NotNull @Positive Long studentId,
                                 @NotNull Map<@NotNull @Positive Long, @NotNull Set<@NotNull @Positive Long>> answers) {
    }

    record QuizResultResponse(long id, long quizId, long studentId, int score, Instant takenAt) {
    }
}
