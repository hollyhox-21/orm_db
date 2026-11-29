package org.example.orm_db.service;

import org.example.orm_db.entity.AnswerOption;
import org.example.orm_db.entity.Module;
import org.example.orm_db.entity.Question;
import org.example.orm_db.entity.QuestionType;
import org.example.orm_db.entity.Quiz;
import org.example.orm_db.entity.QuizSubmission;
import org.example.orm_db.entity.Role;
import org.example.orm_db.entity.User;
import org.example.orm_db.repository.CourseRepository;
import org.example.orm_db.repository.ModuleRepository;
import org.example.orm_db.repository.QuizRepository;
import org.example.orm_db.repository.QuizSubmissionRepository;
import org.example.orm_db.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.example.orm_db.service.ServiceChecks.*;

@Service
@Transactional
public class QuizService {
    private final QuizRepository quizzes;
    private final QuizSubmissionRepository results;
    private final UserRepository users;
    private final ModuleRepository modules;
    private final CourseRepository courses;
    private final EnrollmentService enrollments;

    public QuizService(QuizRepository quizzes, QuizSubmissionRepository results, UserRepository users,
                       ModuleRepository modules, CourseRepository courses, EnrollmentService enrollments) {
        this.quizzes = quizzes;
        this.results = results;
        this.users = users;
        this.modules = modules;
        this.courses = courses;
        this.enrollments = enrollments;
    }

    public Quiz createQuiz(long teacherId, long moduleId, String title, Integer timeLimit,
                           List<QuestionDraft> questions) {
        Module module = require(modules, moduleId, "Module");
        requireTeacher(teacherId, module.getCourse().getTeacher());
        check(timeLimit == null || timeLimit > 0, "Time limit must be positive");
        check(!questions.isEmpty(), "Quiz must have at least one question");
        check(module.getQuiz() == null, "Module already has a quiz");
        Quiz quiz = module.createQuiz(title, timeLimit);
        for (QuestionDraft draft : questions) {
            check(draft.type() != null && draft.options().size() >= 2, "Question type and two options are required");
            long correct = draft.options().stream().filter(OptionDraft::correct).count();
            check(correct > 0 && (draft.type() != QuestionType.SINGLE_CHOICE || correct == 1),
                    "Invalid number of correct options");
            Question question = quiz.addQuestion(draft.text(), draft.type());
            for (OptionDraft option : draft.options()) {
                question.addAnswerOption(option.text(), option.correct());
            }
        }
        return quizzes.save(quiz);
    }

    public QuizSubmission takeQuiz(long studentId, long quizId, Map<Long, Set<Long>> answers) {
        User student = require(users, studentId, "User");
        requireRole(student, Role.STUDENT);
        Quiz quiz = require(quizzes, quizId, "Quiz");
        enrollments.requireEnrollment(quiz.getModule().getCourse().getId(), studentId);

        List<Question> questions = quiz.getQuestions();
        Set<Long> questionIds = questions.stream().map(Question::getId).collect(Collectors.toSet());
        check(questionIds.containsAll(answers.keySet()), "Answer refers to a question outside this quiz");
        int score = 0;
        for (Question question : questions) {
            Set<Long> selected = answers.getOrDefault(question.getId(), Set.of());
            check(selected != null, "Selected options must be a set");
            check(question.getType() != QuestionType.SINGLE_CHOICE || selected.size() <= 1,
                    "Only one option is allowed for this question");
            check(optionIds(question, option -> true).containsAll(selected), "Option belongs to another question");
            if (optionIds(question, AnswerOption::isCorrect).equals(selected)) {
                score++;
            }
        }
        return results.save(quiz.addQuizSubmission(student, score, Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<QuizSubmission> listForStudent(long studentId) {
        return results.findByStudentId(studentId);
    }

    @Transactional(readOnly = true)
    public List<QuizSubmission> listForModule(long teacherId, long moduleId) {
        requireTeacher(teacherId, require(modules, moduleId, "Module").getCourse().getTeacher());
        return results.findByQuizModuleId(moduleId);
    }

    @Transactional(readOnly = true)
    public List<QuizSubmission> listForCourse(long teacherId, long courseId) {
        requireTeacher(teacherId, require(courses, courseId, "Course").getTeacher());
        return results.findByQuizModuleCourseId(courseId);
    }

    private Set<Long> optionIds(Question question, Predicate<AnswerOption> filter) {
        return question.getOptions().stream().filter(filter).map(AnswerOption::getId).collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public QuizView getQuiz(long quizId) {
        Quiz quiz = require(quizzes, quizId, "Quiz");
        List<QuestionView> questions = quiz.getQuestions().stream()
                .map(question -> new QuestionView(question.getId(), question.getText(), question.getType(),
                        question.getOptions().stream()
                                .map(option -> new OptionView(option.getId(), option.getText())).toList()))
                .toList();
        return new QuizView(quiz.getId(), quiz.getTitle(), quiz.getTimeLimit(), questions);
    }

    public record QuizView(long id, String title, Integer timeLimit, List<QuestionView> questions) {
    }

    public record QuestionView(long id, String text, QuestionType type, List<OptionView> options) {
    }

    public record OptionView(long id, String text) {
    }

    public record QuestionDraft(String text, QuestionType type, List<OptionDraft> options) {
    }

    public record OptionDraft(String text, boolean correct) {
    }
}
