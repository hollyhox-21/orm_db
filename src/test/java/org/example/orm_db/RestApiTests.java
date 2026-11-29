package org.example.orm_db;

import com.jayway.jsonpath.JsonPath;
import org.example.orm_db.repository.CategoryRepository;
import org.example.orm_db.repository.UserRepository;
import org.example.orm_db.service.CourseService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${TEST_DB_URL}",
        "spring.datasource.username=${TEST_DB_USER}",
        "spring.datasource.password=${TEST_DB_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=update"
})
class RestApiTests {
    @LocalServerPort private int port;
    @Autowired private CourseService courses;
    @Autowired private CategoryRepository categories;
    @Autowired private UserRepository users;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final List<Long> userIds = new ArrayList<>();
    private Long categoryId;
    private Long courseId;

    @AfterEach
    void cleanUp() {
        if (courseId != null) {
            courses.deleteCourse(courseId);
        }
        if (categoryId != null) {
            categories.deleteById(categoryId);
        }
        users.deleteAllById(userIds);
    }

    @Test
    void exposesCourseEnrollmentAndHomeworkOverHttp() throws Exception {
        long teacherId = createUser("TEACHER");
        long studentId = createUser("STUDENT");
        categoryId = id(send("POST", "/api/categories",
                "{\"name\":\"API " + UUID.randomUUID() + "\"}"), 201);

        var created = send("POST", "/api/courses", """
                {"title":"ORM","description":"JPA","categoryId":%d,"teacherId":%d,"startDate":"2027-01-20"}
                """.formatted(categoryId, teacherId));
        courseId = id(created, 201);
        String coursePath = "/api/courses/" + courseId;
        assertThat(created.headers().firstValue("Location")).contains(coursePath);

        long moduleId = id(send("POST", coursePath + "/modules",
                """
                {"title":"Ассоциации","orderIndex":1,"description":"Связи"}
                """), 201);
        long lessonId = id(send("POST", "/api/modules/" + moduleId + "/lessons", """
                {"title":"Коллекции","content":"LAZY"}
                """), 201);
        assertStatus(send("PUT", "/api/lessons/" + lessonId + "/schedule", """
                {"teacherId":%d,"scheduledAt":"2027-01-20T12:00:00Z"}
                """.formatted(teacherId)), 204);

        assertStatus(send("PUT", coursePath, """
                {"title":"ORM и Hibernate","description":"JPA","teacherId":%d}
                """.formatted(teacherId)), 204);
        var course = send("GET", coursePath, null);
        assertStatus(course, 200);
        assertThat(number(course, "$.categoryId")).isEqualTo(categoryId);
        String title = JsonPath.read(course.body(), "$.title");
        assertThat(title).isEqualTo("ORM и Hibernate");
        String scheduledAt = JsonPath.read(course.body(), "$.modules[0].lessons[0].scheduledAt");
        assertThat(scheduledAt).isEqualTo("2027-01-20T12:00:00Z");

        var enrollment = send("POST", coursePath + "/enroll?user=" + studentId, null);
        assertStatus(enrollment, 201);
        assertThat(number(enrollment, "$.studentId")).isEqualTo(studentId);

        long assignmentId = id(send("POST", "/api/lessons/" + lessonId + "/assignments", """
                {"teacherId":%d,"title":"Практика","description":"Сохранить курс","maxScore":10}
                """.formatted(teacherId)), 201);
        String studentPath = "/api/users/" + studentId + "/assignments";
        var before = send("GET", studentPath, null);
        assertStatus(before, 200);
        assertThat(number(before, "$.assignments[0].id")).isEqualTo(assignmentId);
        List<?> emptySubmissions = JsonPath.read(before.body(), "$.submissions");
        assertThat(emptySubmissions).isEmpty();

        long submissionId = id(send("POST", "/api/assignments/" + assignmentId + "/submit", """
                {"studentId":%d,"content":"Решение"}
                """.formatted(studentId)), 201);
        assertStatus(send("PUT", "/api/submissions/" + submissionId + "/grade", """
                {"teacherId":%d,"score":9,"feedback":"Принято"}
                """.formatted(teacherId)), 204);
        var after = send("GET", studentPath, null);
        assertStatus(after, 200);
        assertThat(number(after, "$.submissions[0].score")).isEqualTo(9);

        assertStatus(send("DELETE", coursePath + "/enroll?user=" + studentId, null), 204);
        var unenrolled = send("GET", studentPath, null);
        assertStatus(unenrolled, 200);
        List<?> available = JsonPath.read(unenrolled.body(), "$.assignments");
        assertThat(available).isEmpty();
        assertThat(number(unenrolled, "$.submissions[0].score")).isEqualTo(9);

        assertStatus(send("DELETE", coursePath, null), 204);
        courseId = null;
        assertProblem(send("GET", coursePath, null), 404);
    }

    @Test
    void exposesQuizWithoutAnswerKeyAndScoresSubmission() throws Exception {
        long teacherId = createUser("TEACHER");
        long studentId = createUser("STUDENT");
        categoryId = id(send("POST", "/api/categories",
                "{\"name\":\"Quiz " + UUID.randomUUID() + "\"}"), 201);
        courseId = id(send("POST", "/api/courses", """
                {"title":"ORM","description":"JPA","categoryId":%d,"teacherId":%d}
                """.formatted(categoryId, teacherId)), 201);
        String coursePath = "/api/courses/" + courseId;
        long moduleId = id(send("POST", coursePath + "/modules", """
                {"title":"Ассоциации","orderIndex":1,"description":"Связи"}
                """), 201);
        assertStatus(send("POST", coursePath + "/enroll?user=" + studentId, null), 201);

        long quizId = id(send("POST", "/api/modules/" + moduleId + "/quiz", """
                {"teacherId":%d,"title":"ORM","questions":[{"text":"Fetch по умолчанию?",
                  "type":"SINGLE_CHOICE","options":[{"text":"LAZY","correct":true},{"text":"EAGER","correct":false}]}]}
                """.formatted(teacherId)), 201);
        String path = "/api/quizzes/" + quizId;
        var quiz = send("GET", path, null);
        assertStatus(quiz, 200);
        assertThat(quiz.body()).doesNotContain("\"correct\"");
        long questionId = number(quiz, "$.questions[0].id");
        long optionId = number(quiz, "$.questions[0].options[0].id");
        var result = send("POST", path + "/submit", """
                {"studentId":%d,"answers":{"%d":[%d]}}
                """.formatted(studentId, questionId, optionId));
        assertStatus(result, 201);
        assertThat(number(result, "$.score")).isEqualTo(1);
    }

    @Test
    void returnsProblemDetailsForMissingResourcesAndInvalidInputs() throws Exception {
        assertProblem(send("GET", "/api/courses/" + Long.MAX_VALUE, null), 404);
        assertProblem(send("GET", "/api/users/" + Long.MAX_VALUE + "/assignments", null), 404);
        assertProblem(send("GET", "/api/courses/0", null), 400);
        assertProblem(send("POST", "/api/courses/1/enroll", null), 400);
        assertProblem(send("POST", "/api/courses", "{\"title\":\" \"}"), 400);
        assertProblem(send("POST", "/api/courses", "{invalid"), 400);

        String category = "{\"name\":\"Conflict " + UUID.randomUUID() + "\"}";
        categoryId = id(send("POST", "/api/categories", category), 201);
        assertProblem(send("POST", "/api/categories", category), 409);
    }

    private long createUser(String role) throws IOException, InterruptedException {
        long id = id(send("POST", "/api/users", """
                {"name":"Test","email":"%s@example.com","role":"%s"}
                """.formatted(UUID.randomUUID(), role)), 201);
        userIds.add(id);
        return id;
    }

    private HttpResponse<String> send(String method, String path, String json) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (json == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertStatus(HttpResponse<String> response, int expected) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(expected);
    }

    private static void assertProblem(HttpResponse<String> response, int status) {
        assertStatus(response, status);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
        assertThat(number(response, "$.status")).isEqualTo(status);
    }

    private static long id(HttpResponse<String> response, int expectedStatus) {
        assertStatus(response, expectedStatus);
        return number(response, "$.id");
    }

    private static long number(HttpResponse<String> response, String path) {
        Number number = JsonPath.read(response.body(), path);
        return number.longValue();
    }
}
