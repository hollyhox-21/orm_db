package org.example.orm_db;

import org.example.orm_db.entity.Category;
import org.example.orm_db.entity.Course;
import org.example.orm_db.entity.Module;
import org.example.orm_db.entity.QuestionType;
import org.example.orm_db.entity.Role;
import org.example.orm_db.entity.SubmissionStatus;
import org.example.orm_db.entity.Tag;
import org.example.orm_db.entity.User;
import org.example.orm_db.repository.CategoryRepository;
import org.example.orm_db.repository.CourseRepository;
import org.example.orm_db.repository.LessonRepository;
import org.example.orm_db.repository.ModuleRepository;
import org.example.orm_db.repository.QuizSubmissionRepository;
import org.example.orm_db.repository.SubmissionRepository;
import org.example.orm_db.repository.TagRepository;
import org.example.orm_db.repository.UserRepository;
import org.example.orm_db.service.AssignmentService;
import org.example.orm_db.service.CourseService;
import org.example.orm_db.service.EnrollmentService;
import org.example.orm_db.service.QuizService;
import org.example.orm_db.service.QuizService.OptionDraft;
import org.example.orm_db.service.QuizService.QuestionDraft;
import org.hibernate.LazyInitializationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=${TEST_DB_URL}",
        "spring.datasource.username=${TEST_DB_USER}",
        "spring.datasource.password=${TEST_DB_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=update"
})
class OrmDbApplicationTests {
    @Autowired private CourseRepository courses;
    @Autowired private UserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private TagRepository tags;
    @Autowired private ModuleRepository modules;
    @Autowired private LessonRepository lessons;
    @Autowired private SubmissionRepository submissions;
    @Autowired private QuizSubmissionRepository quizResults;
    @Autowired private CourseService courseService;
    @Autowired private EnrollmentService enrollmentService;
    @Autowired private AssignmentService assignmentService;
    @Autowired private QuizService quizService;
    @Autowired private TransactionTemplate transaction;
    @Autowired private JdbcTemplate jdbc;

    private User teacher;
    private User student;
    private User otherStudent;
    private Category category;
    private Tag tag;
    private Long courseId;

    @BeforeEach
    void createParticipants() {
        String suffix = UUID.randomUUID().toString();
        teacher = new User("Преподаватель", "teacher-" + suffix + "@example.com", Role.TEACHER);
        teacher.createProfile("Ведёт курс Hibernate", null);
        teacher = users.save(teacher);
        student = users.save(new User("Студент", "student-" + suffix + "@example.com", Role.STUDENT));
        otherStudent = users.save(new User("Другой студент", "other-" + suffix + "@example.com", Role.STUDENT));
        category = categories.save(new Category("Базы данных " + suffix));
    }

    @AfterEach
    void removeFixtures() {
        if (courseId != null && courses.existsById(courseId)) {
            courseService.deleteCourse(courseId);
        }
        if (tag != null) {
            tags.deleteById(tag.getId());
        }
        categories.deleteById(category.getId());
        users.deleteAllById(List.of(teacher.getId(), student.getId(), otherStudent.getId()));
    }

    @Test
    void createsPostgresSchemaWithEntityTablesAndForeignKeys() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = current_schema()", String.class);
        assertThat(tables).contains("users", "profiles", "categories", "courses", "course_tag", "tags",
                "enrollments", "modules", "lessons", "assignments", "submissions", "quizzes",
                "questions", "answer_options", "quiz_submissions", "course_reviews");
        List<String> targets = jdbc.queryForList("""
                select target.table_name
                from information_schema.referential_constraints fk
                join information_schema.table_constraints source
                    on (source.constraint_catalog, source.constraint_schema, source.constraint_name) =
                       (fk.constraint_catalog, fk.constraint_schema, fk.constraint_name)
                join information_schema.table_constraints target
                    on (target.constraint_catalog, target.constraint_schema, target.constraint_name) =
                       (fk.unique_constraint_catalog, fk.unique_constraint_schema, fk.unique_constraint_name)
                where source.table_schema = current_schema() and source.table_name = 'course_tag'
                """, String.class);
        assertThat(targets).containsExactlyInAnyOrder("courses", "tags");
        assertThatThrownBy(() -> users.saveAndFlush(new User("Дубликат", student.getEmail(), Role.STUDENT)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void persistsUpdatesAndDeletesCourseStructureWithCascades() {
        tag = tags.save(new Tag("Hibernate " + UUID.randomUUID()));
        Course course = new Course("Основы Hibernate", "ORM", category, teacher, "4 недели", LocalDate.now());
        course.getTags().add(tag);
        Module module = course.addModule("Связи", 2, "Отношения сущностей");
        module.addLesson("Один ко многим", "Коллекции", null);
        course.addModule("Введение", 1, "JPA").addLesson("Контекст", "EntityManager", null);
        courseId = courses.save(course).getId();

        assertThat(courseService.getOutline(courseId).modules()).extracting(CourseService.ModuleOutline::title)
                .containsExactly("Введение", "Связи");
        String linkedTag = transaction.execute(status -> courses.findById(courseId).orElseThrow()
                .getTags().iterator().next().getName());
        assertThat(linkedTag).isEqualTo(tag.getName());

        courseService.updateCourse(courseId, "JPA и Hibernate", "Новая программа", teacher.getId());
        assertThat(courses.findById(courseId).orElseThrow().getDescription()).isEqualTo("Новая программа");
        Long lessonId = courseService.getOutline(courseId).modules().get(1).lessons().get(0).id();
        courseService.deleteCourse(courseId);

        assertThat(courses.existsById(courseId)).isFalse();
        assertThat(modules.existsById(module.getId())).isFalse();
        assertThat(lessons.existsById(lessonId)).isFalse();
        assertThat(tags.existsById(tag.getId())).isTrue();
        assertThat(users.existsById(teacher.getId())).isTrue();
    }

    @Test
    void reproducesLazyLoadingAndReturnsUsableCourseOutline() {
        createCourse();
        long moduleId = courseService.addModule(courseId, "JPA", 1, "Контекст").getId();
        long lessonId = courseService.addLesson(moduleId, "Сессия", "Lazy loading", null).getId();
        Instant scheduledAt = Instant.parse("2027-01-10T12:00:00Z");
        courseService.scheduleLesson(teacher.getId(), lessonId, scheduledAt);

        Course detached = courses.findById(courseId).orElseThrow();
        assertThatThrownBy(() -> detached.getModules().size()).isInstanceOf(LazyInitializationException.class);

        Course fetched = courses.findWithModulesById(courseId).orElseThrow();
        assertThat(fetched.getModules()).hasSize(1);

        assertThat(courseService.getOutline(courseId).modules().get(0).lessons())
                .containsExactly(new CourseService.LessonOutline(lessonId, "Сессия", scheduledAt));
    }

    @Test
    void enrollsStudentAndGradesOneSubmissionPerAssignment() {
        createCourse();
        long moduleId = courseService.addModule(courseId, "ORM", 1, "Связи").getId();
        long lessonId = courseService.addLesson(moduleId, "Каскады", "Persist и remove", null).getId();
        long assignmentId = assignmentService.createAssignment(teacher.getId(), lessonId, "Задание",
                "Сохранить курс с модулем", LocalDate.now().plusDays(3), 10).getId();

        assertThatThrownBy(() -> enrollmentService.enrollStudent(courseId, teacher.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> assignmentService.submitAssignment(student.getId(), assignmentId, "Решение"))
                .isInstanceOf(IllegalArgumentException.class);
        enrollmentService.enrollStudent(courseId, student.getId());
        assertThatThrownBy(() -> enrollmentService.enrollStudent(courseId, student.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(enrollmentService.listStudents(courseId)).extracting(User::getId).containsExactly(student.getId());
        assertThat(enrollmentService.listCourses(student.getId())).extracting(Course::getId).containsExactly(courseId);

        long submissionId = assignmentService.submitAssignment(student.getId(), assignmentId, "Решение").getId();
        assertThatThrownBy(() -> assignmentService.submitAssignment(student.getId(), assignmentId, "Повтор"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> assignmentService.gradeSubmission(teacher.getId(), submissionId, 11, null))
                .isInstanceOf(IllegalArgumentException.class);
        assignmentService.gradeSubmission(teacher.getId(), submissionId, 9, "Проверено");
        assertThat(assignmentService.listForAssignment(teacher.getId(), assignmentId)).hasSize(1);
        assertThat(assignmentService.listForStudent(student.getId())).singleElement().satisfies(submission -> {
            assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.GRADED);
            assertThat(submission.getScore()).isEqualTo(9);
            assertThat(submission.getFeedback()).isEqualTo("Проверено");
        });

        assertThat(enrollmentService.unenrollStudent(courseId, student.getId())).isTrue();
        assertThat(enrollmentService.listStudents(courseId)).isEmpty();
        courseService.deleteCourse(courseId);
        assertThat(submissions.existsById(submissionId)).isFalse();
    }

    @Test
    void scoresSingleAndMultipleChoiceAndStoresQuizResults() {
        createCourse();
        long moduleId = courseService.addModule(courseId, "JPA", 1, "Связи").getId();
        enrollmentService.enrollStudent(courseId, student.getId());
        var quiz = quizService.createQuiz(teacher.getId(), moduleId, "Тест", 15, List.of(
                new QuestionDraft("Коллекция загружается по умолчанию", QuestionType.SINGLE_CHOICE,
                        List.of(new OptionDraft("LAZY", true), new OptionDraft("EAGER", false))),
                new QuestionDraft("Где можно загрузить данные?", QuestionType.MULTIPLE_CHOICE,
                        List.of(new OptionDraft("В транзакции", true), new OptionDraft("Через fetch join", true),
                                new OptionDraft("Из закрытой сессии", false)))));
        var single = quiz.getQuestions().get(0);
        var multiple = quiz.getQuestions().get(1);
        long correctSingle = single.getOptions().get(0).getId();
        long correctFirst = multiple.getOptions().get(0).getId();
        long correctSecond = multiple.getOptions().get(1).getId();
        var answers = Map.of(single.getId(), Set.of(correctSingle),
                multiple.getId(), Set.of(correctFirst, correctSecond));

        assertThatThrownBy(() -> quizService.takeQuiz(otherStudent.getId(), quiz.getId(), answers))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> quizService.takeQuiz(student.getId(), quiz.getId(),
                Map.of(single.getId(), Set.of(correctFirst)))).isInstanceOf(IllegalArgumentException.class);
        long resultId = quizService.takeQuiz(student.getId(), quiz.getId(), answers).getId();
        assertThat(quizService.takeQuiz(student.getId(), quiz.getId(),
                Map.of(multiple.getId(), Set.of(correctFirst))).getScore()).isZero();
        assertThat(quizResults.findById(resultId).orElseThrow().getScore()).isEqualTo(2);
        assertThat(quizService.listForStudent(student.getId())).hasSize(2);
        assertThat(quizService.listForModule(teacher.getId(), moduleId)).hasSize(2);
        assertThat(quizService.listForCourse(teacher.getId(), courseId)).hasSize(2);

        courseService.deleteCourse(courseId);
        assertThat(quizResults.existsById(resultId)).isFalse();
    }

    private void createCourse() {
        courseId = courseService.createCourse("Основы Hibernate", "Связи и ORM", category.getId(), teacher.getId(),
                "4 недели", LocalDate.now()).getId();
    }
}
