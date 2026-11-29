# Учебная платформа ORM и Hibernate

Учебный проект на Java 17+, Spring Boot, Spring Data JPA, Hibernate и PostgreSQL. Платформа хранит структуру курсов, расписание уроков, записи студентов, домашние работы и результаты тестов. Учебные сценарии доступны через REST API и Java-сервисы. Базовые операции CRUD реализованы через интерфейсы `JpaRepository`.

## Запуск

Понадобятся JDK 17+ и пустая PostgreSQL-база с пользователем, который может создавать в ней таблицы. Сборка использует включённый в репозиторий Gradle Wrapper. В командах ниже можно использовать локальную PostgreSQL или запустить её в Docker.

```sh
docker run --rm -d --name orm-db-postgres \
  -e POSTGRES_DB=orm_db -e POSTGRES_USER=orm_db -e POSTGRES_PASSWORD=local_example \
  -p 127.0.0.1:5432:5432 postgres:16-alpine

docker exec orm-db-postgres pg_isready -h 127.0.0.1 -U orm_db -d orm_db

export DB_URL=jdbc:postgresql://localhost:5432/orm_db
export DB_USER=orm_db
export DB_PASSWORD=local_example
./gradlew bootRun
```

Если PostgreSQL ещё запускается, повторите проверку `pg_isready` до сообщения `accepting connections`. Подставьте свои параметры для существующего сервера. Hibernate по умолчанию создаёт и обновляет схему (`DB_DDL_AUTO=update`). `bootRun` инициализирует схему и запускает HTTP-сервер на `http://localhost:8080`. Для воспроизводимого запуска учебных сценариев используйте адаптированные примеры REST или интеграционные тесты ниже.

## Сценарии и модель

| Сценарий | Сущности и связи |
| --- | --- |
| Пользователи и роли | `User` имеет роль `STUDENT`, `TEACHER` или `ADMIN` и может иметь один `Profile`. |
| Управление курсами | `Course` относится к одной `Category` и одному преподавателю `User`. Курсы и `Tag` связаны отношением многие ко многим через `course_tag`. |
| Программа и расписание | У `Course` много `Module`, у модуля много `Lesson`. Порядок модулей уникален в курсе. Урок может хранить запланированное время. |
| Запись на курс | `Enrollment` связывает студента и курс, хранит дату и статус. Одна пара студент–курс уникальна. |
| Домашние работы | У `Lesson` много `Assignment`. `Submission` хранит текст работы, время отправки, статус, оценку и комментарий. Студент может отправить одну работу на задание. |
| Тестирование | У `Module` может быть один `Quiz`. Тест содержит `Question`, а вопросы — `AnswerOption`. `QuizSubmission` хранит балл и время каждой попытки. Вопрос приносит один балл, если набор выбранных вариантов точно совпадает с набором верных. |
| Отзывы | `CourseReview` связывает курс и студента и хранит рейтинг, текст и дату. Для отзывов доступен CRUD через репозиторий. |

Удаление курса каскадно удаляет его модули, уроки, задания, ответы, тесты, попытки, записи студентов и отзывы. Пользователи, категории и теги могут использоваться другими курсами и сохраняются. При отписке удаляется запись на курс. Уже выставленные оценки и результаты попыток сохраняются.

Дедлайн задания и лимит времени теста хранятся как параметры. Приём работ и подсчёт баллов не применяют таймер или ограничения по дате.

## REST API

Тела запросов и ответов используют JSON. Даты передаются как `YYYY-MM-DD`, время — как ISO 8601 с часовым поясом. Учебный API принимает идентификаторы участников непосредственно в запросах. Аутентификация отсутствует, поэтому используйте API в локальной учебной среде.

| Метод и путь | Тело запроса | Успешный ответ |
| --- | --- | --- |
| `POST /api/users` | `name`, `email`, `role` (`STUDENT`, `TEACHER` или `ADMIN`) | `201`, объект с `id` |
| `POST /api/categories` | `name` | `201`, объект с `id` |
| `POST /api/courses` | `title`, `description`, `categoryId`, `teacherId`, опционально `duration`, `startDate` | `201`, курс с программой и заголовок `Location` |
| `GET /api/courses/{id}` | — | `200`, данные курса, модули и уроки с расписанием |
| `PUT /api/courses/{id}` | `title`, `description`, `teacherId` | `204` |
| `DELETE /api/courses/{id}` | — | `204` |
| `POST /api/courses/{id}/modules` | `title`, `description`, `orderIndex` | `201`, объект с `id` |
| `POST /api/modules/{id}/lessons` | `title`, `content`, опционально `videoUrl` | `201`, объект с `id` |
| `PUT /api/lessons/{id}/schedule` | `teacherId`, `scheduledAt` (`null` снимает занятие с расписания) | `204` |
| `POST /api/courses/{id}/enroll?user={userId}` | — | `201`, запись на курс |
| `DELETE /api/courses/{id}/enroll?user={userId}` | — | `204` |
| `POST /api/lessons/{id}/assignments` | `teacherId`, `title`, `description`, `maxScore`, опционально `dueDate` | `201`, объект с `id` |
| `POST /api/assignments/{id}/submit` | `studentId`, `content` | `201`, отправленное решение |
| `GET /api/users/{id}/assignments` | — | `200`, списки `assignments` из текущих записей на курсы и `submissions` с решениями и оценками |
| `PUT /api/submissions/{id}/grade` | `teacherId`, `score`, опционально `feedback` | `204` |
| `POST /api/modules/{id}/quiz` | `teacherId`, `title`, опционально `timeLimit`, массив `questions` | `201`, объект с `id` |
| `GET /api/quizzes/{id}` | — | `200`, вопросы и варианты ответов без ключа |
| `POST /api/quizzes/{id}/submit` | `studentId`, `answers`, например `{"4":[12,13]}` | `201`, результат попытки с баллом |

В запросе создания теста каждый вопрос содержит `text`, `type` (`SINGLE_CHOICE` или `MULTIPLE_CHOICE`) и массив `options`. Каждый вариант содержит `text` и булево поле `correct`.

Ошибки возвращаются как `application/problem+json`. Код `400` означает невалидный запрос или нарушение правила сервиса, `404` — отсутствующую запись, `409` — конфликт с ограничением базы данных.

Например, создайте преподавателя и категорию, затем подставьте полученные идентификаторы в запрос курса:

```sh
curl -i http://localhost:8080/api/users \
  -H 'Content-Type: application/json' \
  -d '{"name":"Анна","email":"anna@example.com","role":"TEACHER"}'

curl -i http://localhost:8080/api/categories \
  -H 'Content-Type: application/json' \
  -d '{"name":"Базы данных"}'

curl -i http://localhost:8080/api/courses \
  -H 'Content-Type: application/json' \
  -d '{"title":"Основы Hibernate","description":"Связи JPA","categoryId":1,"teacherId":1}'

curl -i http://localhost:8080/api/courses/1
```

## Java-сервисы

В Spring-компоненте можно внедрить `CourseService`, `EnrollmentService`, `AssignmentService` и `QuizService`. Например, после сохранения преподавателя, студента и категории через соответствующие репозитории:

```java
var course = courseService.createCourse("Основы Hibernate", "JPA и связи",
        category.getId(), teacher.getId(), "4 недели", LocalDate.now());
var module = courseService.addModule(course.getId(), "Связи сущностей", 1, "Ассоциации");
var lesson = courseService.addLesson(module.getId(), "Lazy Loading", "Материалы урока", null);
courseService.scheduleLesson(teacher.getId(), lesson.getId(), Instant.parse("2027-01-10T12:00:00Z"));
enrollmentService.enrollStudent(course.getId(), student.getId());

var homework = assignmentService.createAssignment(teacher.getId(), lesson.getId(),
        "Практика", "Сохраните курс с модулем", LocalDate.now().plusDays(7), 10);
var work = assignmentService.submitAssignment(student.getId(), homework.getId(), "Текст решения");
assignmentService.gradeSubmission(teacher.getId(), work.getId(), 9, "Проверено");
```

`QuizService.createQuiz` принимает вопросы и варианты, а `takeQuiz` — соответствие идентификатора вопроса набору выбранных идентификаторов вариантов. В интеграционных тестах есть полный пример создания теста, прохождения и чтения результатов.

## Ленивые связи

Коллекции явно помечены `LAZY`. Вызов `courses.findById(id)` возвращает курс с незагруженными модулями. Обращение к коллекции после закрытия сессии приводит к `LazyInitializationException`. `findWithModulesById` использует `@EntityGraph` для загрузки модулей. `CourseService.getOutline` читает программу и расписание внутри транзакции и возвращает DTO, которыми можно пользоваться после её завершения. `spring.jpa.open-in-view` отключён.

## Интеграционные тесты

Используйте отдельную пустую PostgreSQL-базу. Тестовые параметры задаются отдельно от параметров приложения.

```sh
docker run --rm -d --name orm-db-postgres-test \
  -e POSTGRES_DB=orm_db_test -e POSTGRES_USER=orm_db -e POSTGRES_PASSWORD=test_example \
  -p 127.0.0.1:55432:5432 postgres:16-alpine

docker exec orm-db-postgres-test pg_isready -h 127.0.0.1 -U orm_db -d orm_db_test

export TEST_DB_URL=jdbc:postgresql://localhost:55432/orm_db_test
export TEST_DB_USER=orm_db
export TEST_DB_PASSWORD=test_example
./gradlew clean test
docker stop orm-db-postgres-test
```

Тесты с `@SpringBootTest` проверяют создание схемы и внешних ключей, уникальность email, CRUD и каскады, lazy loading и загрузку через граф, запись и отписку, сдачу и оценивание работ, проверку ответов и хранение результатов. HTTP-тесты запускают сервер на случайном порту и проверяют основные сценарии, JSON-ответы и статусы ошибок. Отчёт Gradle находится в `build/reports/tests/test/index.html`.

## Структура и порядок реализации

- `entity` — JPA-модель из 15 сущностей, связи и ограничения.
- `repository` — интерфейсы CRUD и целевые запросы для учебных сценариев.
- `service` — транзакции, правила записи и проверки ролей, программа курса, домашние работы и тесты.
- `web` — REST-контроллеры, валидация запросов и обработка ошибок.
- `src/test` — интеграционные проверки HTTP, Spring и PostgreSQL.

Модель и репозитории образуют основу сценариев управления курсами. Запись студента на курс используется при приёме работ и тестировании. Интеграционные проверки проходят через эти же точки входа.
