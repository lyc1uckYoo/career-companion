package com.careercompanion.interview;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("identity")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(
        named = "CAREERCOMPANION_RUN_MYSQL_IT",
        matches = "true"
)
class InterviewNotificationBackendMySqlIT {

    private static final String PASSWORD = "LocalDemo123!";
    private static final long USER_ALPHA = 99001L;
    private static final long USER_BETA = 99002L;
    private static final long COMPANY_ALPHA = 99101L;
    private static final long COMPANY_BETA = 99102L;
    private static final long COMPANY_HISTORY = 99103L;
    private static final long ENTERPRISE_ALPHA = 99201L;
    private static final long ENTERPRISE_BETA = 99202L;
    private static final long ENTERPRISE_HISTORY = 99203L;

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeAll
    void seedFixtures() {
        String bcrypt = passwordEncoder.encode(PASSWORD);
        jdbcTemplate.update("""
                INSERT INTO applicant_account (
                    id, username, password_hash, password_algorithm,
                    nickname, status
                ) VALUES
                    (99001, 'task29-user-alpha', ?, 'BCRYPT',
                     'Candidate Alpha', 'ACTIVE'),
                    (99002, 'task29-user-beta', ?, 'BCRYPT',
                     'Candidate Beta', 'ACTIVE')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company (
                    id, name, industry, city, scale_code, review_status,
                    submitted_at
                ) VALUES
                    (99101, 'Task29 Alpha', 'Internet', 'Hangzhou', 3,
                     'APPROVED', '2026-01-01 00:00:00.000'),
                    (99102, 'Task29 Beta', 'Internet', 'Shanghai', 3,
                     'APPROVED', '2026-01-01 00:00:00.000'),
                    (99103, 'Task29 History', 'Internet', 'Beijing', 3,
                     'REJECTED', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account (
                    id, username, password_hash, password_algorithm,
                    company_id, status
                ) VALUES
                    (99201, 'task29-enterprise-alpha', ?, 'BCRYPT',
                     99101, 'ACTIVE'),
                    (99202, 'task29-enterprise-beta', ?, 'BCRYPT',
                     99102, 'ACTIVE'),
                    (99203, 'task29-enterprise-history', ?, 'BCRYPT',
                     99103, 'PENDING_REVIEW')
                """, bcrypt, bcrypt, bcrypt);
        seedJob(99301L, COMPANY_ALPHA, "Alpha Backend");
        seedJob(99302L, COMPANY_ALPHA, "Alpha Platform");
        seedJob(99303L, COMPANY_ALPHA, "Alpha Agent");
        seedJob(99304L, COMPANY_ALPHA, "Alpha Data");
        seedJob(99305L, COMPANY_ALPHA, "Alpha Cloud");
        seedJob(99306L, COMPANY_HISTORY, "History Backend");
        seedJob(99307L, COMPANY_BETA, "Beta Backend");
        seedJob(99308L, COMPANY_ALPHA, "Alpha Reliability");
        seedJob(99309L, COMPANY_ALPHA, "Alpha Complete");
        seedJob(99310L, COMPANY_ALPHA, "Alpha No Show");
        seedJob(99311L, COMPANY_BETA, "Beta Decline");

        seedApplication(99401L, USER_ALPHA, COMPANY_ALPHA, 99301L);
        seedApplication(99402L, USER_ALPHA, COMPANY_ALPHA, 99302L);
        seedApplication(99403L, USER_ALPHA, COMPANY_ALPHA, 99303L);
        seedApplication(99404L, USER_ALPHA, COMPANY_ALPHA, 99304L);
        seedApplication(99405L, USER_ALPHA, COMPANY_ALPHA, 99305L);
        seedApplication(99406L, USER_ALPHA, COMPANY_HISTORY, 99306L);
        seedApplication(99407L, USER_BETA, COMPANY_BETA, 99307L);
        seedApplication(99408L, USER_ALPHA, COMPANY_ALPHA, 99308L);
        seedApplication(99409L, USER_ALPHA, COMPANY_ALPHA, 99309L);
        seedApplication(99410L, USER_ALPHA, COMPANY_ALPHA, 99310L);
        seedApplication(99411L, USER_BETA, COMPANY_BETA, 99311L);

        seedScheduledInterview(
                99501L,
                99403L,
                USER_ALPHA,
                COMPANY_ALPHA,
                99303L,
                "2099-08-01 02:00:00.000"
        );
        seedScheduledInterview(
                99502L,
                99404L,
                USER_ALPHA,
                COMPANY_ALPHA,
                99304L,
                "2099-08-02 02:00:00.000"
        );
        seedScheduledInterview(
                99503L,
                99405L,
                USER_ALPHA,
                COMPANY_ALPHA,
                99305L,
                "2099-08-03 02:00:00.000"
        );
        seedScheduledInterview(
                99504L,
                99406L,
                USER_ALPHA,
                COMPANY_HISTORY,
                99306L,
                "2099-08-04 02:00:00.000"
        );
        seedScheduledInterview(
                99505L,
                99407L,
                USER_BETA,
                COMPANY_BETA,
                99307L,
                "2099-08-05 02:00:00.000"
        );
        seedScheduledInterview(
                99506L,
                99408L,
                USER_ALPHA,
                COMPANY_ALPHA,
                99308L,
                "2099-08-06 02:00:00.000"
        );
        seedScheduledInterview(
                99507L,
                99409L,
                USER_ALPHA,
                COMPANY_ALPHA,
                99309L,
                "2026-01-01 02:00:00.000"
        );
        seedScheduledInterview(
                99508L,
                99410L,
                USER_ALPHA,
                COMPANY_ALPHA,
                99310L,
                "2026-01-01 02:00:00.000"
        );
        seedScheduledInterview(
                99509L,
                99411L,
                USER_BETA,
                COMPANY_BETA,
                99311L,
                "2099-08-07 02:00:00.000"
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void schedulesConfirmsAndUsesDurableInboxState() {
        String enterpriseToken = login(
                "ENTERPRISE",
                "task29-enterprise-alpha"
        );
        String userToken = login("USER", "task29-user-alpha");
        ResponseEntity<Map> scheduled = exchange(
                "/api/enterprise/applications/99401/interviews",
                HttpMethod.POST,
                enterpriseToken,
                Map.of(
                        "scheduledStartAt",
                        "2099-07-29T10:00:00.123456+08:00",
                        "method",
                        "ONLINE",
                        "locationDetails",
                        "meeting-alpha",
                        "enterpriseNote",
                        "prepare project examples"
                )
        );
        assertThat(scheduled.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> detail = data(scheduled);
        long interviewId = number(detail, "id");
        assertThat(detail)
                .containsEntry(
                        "scheduledStartAt",
                        "2099-07-29T10:00:00.123+08:00"
                )
                .containsEntry("roundNo", 1)
                .containsEntry("applicantResponse", "PENDING");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM interview_event_record
                WHERE interview_id = ? AND action = 'SCHEDULE'
                """,
                Integer.class,
                interviewId
        )).isOne();
        long userNotificationId = jdbcTemplate.queryForObject(
                """
                SELECT id
                FROM notification
                WHERE recipient_type = 'USER'
                  AND recipient_id = ?
                  AND type = 'INTERVIEW_SCHEDULED'
                  AND action_resource_id = ?
                """,
                Long.class,
                USER_ALPHA,
                interviewId
        );

        Map<String, Object> inbox = data(exchange(
                "/api/applicant/notifications?readStatus=UNREAD"
                        + "&category=INTERVIEW",
                HttpMethod.GET,
                userToken,
                null
        ));
        Map<String, Object> item = ((List<Map<String, Object>>) inbox.get(
                "items"
        )).stream().filter(candidate ->
                number(candidate, "id") == userNotificationId
        ).findFirst().orElseThrow();
        assertThat(item)
                .containsEntry("id", (int) userNotificationId)
                .containsEntry("type", "INTERVIEW_SCHEDULED")
                .containsEntry("withdrawnAt", null);

        ResponseEntity<Map> confirmed = exchange(
                "/api/applicant/interviews/" + interviewId + "/responses",
                HttpMethod.POST,
                userToken,
                Map.of("response", "CONFIRMED", "version", 0)
        );
        assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(confirmed))
                .containsEntry("applicantResponse", "CONFIRMED")
                .containsEntry("version", 1);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification
                WHERE recipient_type = 'ENTERPRISE'
                  AND recipient_id = ?
                  AND type = 'INTERVIEW_CONFIRMED'
                """,
                Integer.class,
                ENTERPRISE_ALPHA
        )).isOne();

        Map<String, Object> read = data(exchange(
                "/api/applicant/notifications/"
                        + userNotificationId + "/read",
                HttpMethod.POST,
                userToken,
                null
        ));
        assertThat(read.get("readAt")).isNotNull();
        Object firstReadAt = read.get("readAt");
        assertThat(data(exchange(
                "/api/applicant/notifications/"
                        + userNotificationId + "/read",
                HttpMethod.POST,
                userToken,
                null
        ))).containsEntry("readAt", firstReadAt);
        Map<String, Object> archived = data(exchange(
                "/api/applicant/notifications/"
                        + userNotificationId + "/archive",
                HttpMethod.POST,
                userToken,
                null
        ));
        assertThat(archived.get("archivedAt")).isNotNull();
        assertThat(data(exchange(
                "/api/applicant/notifications/" + userNotificationId,
                HttpMethod.GET,
                userToken,
                null
        ))).containsEntry("id", (int) userNotificationId);
        Map<String, Object> defaultInbox = data(exchange(
                "/api/applicant/notifications",
                HttpMethod.GET,
                userToken,
                null
        ));
        assertThat(((List<Map<String, Object>>) defaultInbox.get("items")))
                .noneMatch(candidate ->
                        number(candidate, "id") == userNotificationId
                );

        ResponseEntity<Map> foreign = exchange(
                "/api/applicant/interviews/" + interviewId,
                HttpMethod.GET,
                login("USER", "task29-user-beta"),
                null
        );
        assertError(
                foreign,
                HttpStatus.NOT_FOUND,
                "INTERVIEW_NOT_FOUND"
        );
    }

    @Test
    void reschedulesCancelsAndEnforcesStrictShapesAndHistoricalRead() {
        String enterpriseToken = login(
                "ENTERPRISE",
                "task29-enterprise-alpha"
        );
        ResponseEntity<Map> strict = exchange(
                "/api/enterprise/applications/99402/interviews",
                HttpMethod.POST,
                enterpriseToken,
                Map.of(
                        "scheduledStartAt",
                        "2099-07-30T10:00:00+08:00",
                        "method",
                        "ONLINE",
                        "locationDetails",
                        "meeting-beta",
                        "reason",
                        "unknown-field"
                )
        );
        assertError(
                strict,
                HttpStatus.BAD_REQUEST,
                "INTERVIEW_VALIDATION_FAILED"
        );

        ResponseEntity<Map> rescheduled = exchange(
                "/api/enterprise/interviews/99501/reschedules",
                HttpMethod.POST,
                enterpriseToken,
                Map.of(
                        "version",
                        0,
                        "scheduledStartAt",
                        "2099-08-01T11:00:00+08:00",
                        "durationMinutes",
                        90,
                        "method",
                        "OFFLINE",
                        "locationDetails",
                        "Hangzhou office"
                )
        );
        assertThat(rescheduled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(rescheduled))
                .containsEntry("version", 1)
                .containsEntry("method", "OFFLINE")
                .containsEntry("applicantResponse", "PENDING");

        ResponseEntity<Map> illegalReason = exchange(
                "/api/enterprise/interviews/99501/transitions",
                HttpMethod.POST,
                enterpriseToken,
                mutableMap(
                        "targetStatus",
                        "COMPLETED",
                        "version",
                        1,
                        "reason",
                        null
                )
        );
        assertError(
                illegalReason,
                HttpStatus.BAD_REQUEST,
                "INTERVIEW_VALIDATION_FAILED"
        );
        ResponseEntity<Map> cancelled = exchange(
                "/api/enterprise/interviews/99501/transitions",
                HttpMethod.POST,
                enterpriseToken,
                Map.of(
                        "targetStatus",
                        "CANCELLED",
                        "version",
                        1,
                        "reason",
                        "business schedule changed"
                )
        );
        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(cancelled))
                .containsEntry("status", "CANCELLED")
                .containsEntry("version", 2);

        String historyToken = login(
                "ENTERPRISE",
                "task29-enterprise-history"
        );
        assertThat(exchange(
                "/api/enterprise/interviews/99504",
                HttpMethod.GET,
                historyToken,
                null
        ).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exchange(
                "/api/enterprise/interviews/99504/reschedules",
                HttpMethod.POST,
                historyToken,
                Map.of(
                        "version",
                        0,
                        "scheduledStartAt",
                        "2099-08-04T11:00:00+08:00",
                        "durationMinutes",
                        60,
                        "method",
                        "ONLINE",
                        "locationDetails",
                        "meeting-history"
                )
        ).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertError(
                exchange(
                        "/api/enterprise/interviews/99501",
                        HttpMethod.GET,
                        login(
                                "ENTERPRISE",
                                "task29-enterprise-beta"
                        ),
                        null
                ),
                HttpStatus.NOT_FOUND,
                "INTERVIEW_NOT_FOUND"
        );
    }

    @Test
    void offerAutoCancelsInterviewAndCreatesBothUserNotifications() {
        String enterpriseToken = login(
                "ENTERPRISE",
                "task29-enterprise-alpha"
        );
        ResponseEntity<Map> response = exchange(
                "/api/enterprise/applications/99404/transitions",
                HttpMethod.POST,
                enterpriseToken,
                Map.of(
                        "targetStatus",
                        "OFFER",
                        "version",
                        2
                )
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(response)).containsEntry("status", "OFFER");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT status
                FROM interview_schedule
                WHERE id = 99502
                """,
                String.class
        )).isEqualTo("CANCELLED");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT reason
                FROM interview_event_record
                WHERE interview_id = 99502
                  AND action = 'AUTO_CANCEL'
                """,
                String.class
        )).isEqualTo("APPLICATION_OFFERED");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification
                WHERE recipient_type = 'USER'
                  AND recipient_id = 99001
                  AND type IN (
                      'APPLICATION_OFFER',
                      'INTERVIEW_AUTO_CANCELLED'
                  )
                  AND action_resource_id IN (99404, 99502)
                """,
                Integer.class
        )).isEqualTo(2);
    }

    @Test
    void withdrawAutoCancelsAndNotifiesTheUniqueEnterpriseAccount() {
        String userToken = login("USER", "task29-user-alpha");
        ResponseEntity<Map> response = exchange(
                "/api/applicant/applications/99405/withdraw",
                HttpMethod.POST,
                userToken,
                Map.of("version", 2)
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(response)).containsEntry("status", "WITHDRAWN");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT status
                FROM interview_schedule
                WHERE id = 99503
                """,
                String.class
        )).isEqualTo("CANCELLED");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification
                WHERE recipient_type = 'ENTERPRISE'
                  AND recipient_id = 99201
                  AND type IN (
                      'APPLICATION_WITHDRAWN',
                      'INTERVIEW_AUTO_CANCELLED'
                  )
                  AND action_resource_id IN (99405, 99503)
                """,
                Integer.class
        )).isEqualTo(2);
    }

    @Test
    void concurrentApplicantResponsesHaveOneWinnerAndNoOrphans()
            throws Exception {
        String userToken = login("USER", "task29-user-beta");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<ResponseEntity<Map>> responseCall = () -> {
            ready.countDown();
            start.await();
            return exchange(
                    "/api/applicant/interviews/99505/responses",
                    HttpMethod.POST,
                    userToken,
                    Map.of("response", "CONFIRMED", "version", 0)
            );
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<ResponseEntity<Map>> first =
                    executor.submit(responseCall);
            Future<ResponseEntity<Map>> second =
                    executor.submit(responseCall);
            ready.await();
            start.countDown();
            List<ResponseEntity<Map>> responses = List.of(
                    first.get(),
                    second.get()
            );

            assertThat(responses).filteredOn(response ->
                    response.getStatusCode() == HttpStatus.OK
            ).hasSize(1);
            assertThat(responses).filteredOn(response ->
                    response.getStatusCode() == HttpStatus.CONFLICT
            ).hasSize(1);
        } finally {
            executor.shutdownNow();
        }

        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM interview_event_record
                WHERE interview_id = 99505
                """,
                Integer.class
        )).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification
                WHERE type = 'INTERVIEW_CONFIRMED'
                  AND action_resource_id = 99505
                """,
                Integer.class
        )).isOne();
    }

    @Test
    void notificationFailureRollsBackApplicationAndInterviewFacts() {
        String triggerName = "trg_task0029_fail_notification";
        jdbcTemplate.execute("DROP TRIGGER IF EXISTS " + triggerName);
        jdbcTemplate.execute("""
                CREATE TRIGGER trg_task0029_fail_notification
                BEFORE INSERT ON notification
                FOR EACH ROW
                BEGIN
                    IF NEW.action_resource_id = 99506 THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT =
                                'task0029 notification failure injection';
                    END IF;
                END
                """);
        ResponseEntity<Map> response;
        try {
            response = exchange(
                    "/api/enterprise/applications/99408/transitions",
                    HttpMethod.POST,
                    login(
                            "ENTERPRISE",
                            "task29-enterprise-alpha"
                    ),
                    Map.of("targetStatus", "OFFER", "version", 2)
            );
        } finally {
            jdbcTemplate.execute("DROP TRIGGER IF EXISTS " + triggerName);
        }

        assertThat(response.getStatusCode().is5xxServerError()).isTrue();
        Map<String, Object> application = jdbcTemplate.queryForMap(
                """
                SELECT status, version
                FROM job_application
                WHERE id = 99408
                """
        );
        assertThat(application).containsEntry("status", "INTERVIEW");
        assertThat(number(application, "version")).isEqualTo(2);
        Map<String, Object> interview = jdbcTemplate.queryForMap(
                """
                SELECT status, version
                FROM interview_schedule
                WHERE id = 99506
                """
        );
        assertThat(interview).containsEntry("status", "SCHEDULED");
        assertThat(number(interview, "version")).isZero();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM application_event_record
                WHERE application_id = 99408
                """,
                Integer.class
        )).isZero();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM interview_event_record
                WHERE interview_id = 99506
                """,
                Integer.class
        )).isOne();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification
                WHERE action_resource_id IN (99408, 99506)
                """,
                Integer.class
        )).isZero();
    }

    @Test
    @SuppressWarnings("unchecked")
    void coversListsTerminalActionsAndRemainingInboxOperations() {
        String enterpriseAlpha = login(
                "ENTERPRISE",
                "task29-enterprise-alpha"
        );
        String enterpriseBeta = login(
                "ENTERPRISE",
                "task29-enterprise-beta"
        );
        String userAlpha = login("USER", "task29-user-alpha");
        String userBeta = login("USER", "task29-user-beta");
        long userUnreadBefore = number(data(exchange(
                "/api/applicant/notifications/unread-count",
                HttpMethod.GET,
                userAlpha,
                null
        )), "unreadCount");
        long enterpriseUnreadBefore = number(data(exchange(
                "/api/enterprise/notifications/unread-count",
                HttpMethod.GET,
                enterpriseBeta,
                null
        )), "unreadCount");

        Map<String, Object> enterprisePage = data(exchange(
                "/api/enterprise/interviews?page=1&size=20"
                        + "&status=SCHEDULED&method=ONLINE&jobId=99309"
                        + "&keyword=Candidate"
                        + "&dateFrom=2026-01-01T02:00:00Z"
                        + "&dateTo=2026-01-01T02:00:01Z"
                        + "&sort=TIME_DESC",
                HttpMethod.GET,
                enterpriseAlpha,
                null
        ));
        assertThat(number(enterprisePage, "total")).isOne();
        Map<String, Object> enterpriseItem =
                ((List<Map<String, Object>>) enterprisePage.get(
                        "items"
                )).get(0);
        assertThat(number(enterpriseItem, "id")).isEqualTo(99507);
        assertThat(enterpriseItem.keySet()).containsExactlyInAnyOrderElementsOf(
                interviewSummaryFields()
        );
        assertThat(number(data(exchange(
                "/api/enterprise/interviews?page=1&size=20"
                        + "&jobId=99307",
                HttpMethod.GET,
                enterpriseAlpha,
                null
        )), "total")).isZero();
        assertThat(number(data(exchange(
                "/api/enterprise/interviews?page=1&size=20"
                        + "&jobId=99309"
                        + "&dateTo=2026-01-01T02:00:00Z",
                HttpMethod.GET,
                enterpriseAlpha,
                null
        )), "total")).isZero();

        Map<String, Object> applicantPage = data(exchange(
                "/api/applicant/interviews?page=1&size=20"
                        + "&status=SCHEDULED"
                        + "&dateFrom=2026-01-01T02:00:00Z"
                        + "&dateTo=2026-01-01T02:00:01Z",
                HttpMethod.GET,
                userAlpha,
                null
        ));
        List<Map<String, Object>> applicantItems =
                (List<Map<String, Object>>) applicantPage.get("items");
        assertThat(applicantItems).extracting(item -> number(item, "id"))
                .containsExactly(99508L, 99507L);
        Map<String, Object> detail = data(exchange(
                "/api/applicant/interviews/99507",
                HttpMethod.GET,
                userAlpha,
                null
        ));
        assertThat(detail.keySet()).containsExactlyInAnyOrderElementsOf(
                interviewDetailFields()
        );
        Map<String, Object> event =
                ((List<Map<String, Object>>) detail.get("timeline")).get(0);
        assertThat(event.keySet()).containsExactlyInAnyOrderElementsOf(
                interviewEventFields()
        );
        assertThat(event).doesNotContainKeys("actorId", "traceId");

        assertThat(data(exchange(
                "/api/enterprise/interviews/99507/transitions",
                HttpMethod.POST,
                enterpriseAlpha,
                Map.of("targetStatus", "COMPLETED", "version", 0)
        ))).containsEntry("status", "COMPLETED");
        assertThat(data(exchange(
                "/api/enterprise/interviews/99508/transitions",
                HttpMethod.POST,
                enterpriseAlpha,
                Map.of("targetStatus", "NO_SHOW", "version", 0)
        ))).containsEntry("status", "NO_SHOW");
        assertThat(data(exchange(
                "/api/applicant/interviews/99509/responses",
                HttpMethod.POST,
                userBeta,
                Map.of(
                        "response",
                        "DECLINED",
                        "version",
                        0,
                        "reason",
                        "accepted another role"
                )
        ))).containsEntry("status", "CANCELLED")
                .containsEntry("applicantResponse", "DECLINED");

        long userUnreadAfter = number(data(exchange(
                "/api/applicant/notifications/unread-count",
                HttpMethod.GET,
                userAlpha,
                null
        )), "unreadCount");
        long enterpriseUnreadAfter = number(data(exchange(
                "/api/enterprise/notifications/unread-count",
                HttpMethod.GET,
                enterpriseBeta,
                null
        )), "unreadCount");
        assertThat(userUnreadAfter).isEqualTo(userUnreadBefore + 2);
        assertThat(enterpriseUnreadAfter)
                .isEqualTo(enterpriseUnreadBefore + 1);
        assertThat(number(data(exchange(
                "/api/applicant/notifications/read-all",
                HttpMethod.POST,
                userAlpha,
                null
        )), "updatedCount")).isEqualTo(userUnreadAfter);
        assertThat(number(data(exchange(
                "/api/applicant/notifications/read-all",
                HttpMethod.POST,
                userAlpha,
                null
        )), "updatedCount")).isZero();
        assertThat(number(data(exchange(
                "/api/enterprise/notifications/read-all",
                HttpMethod.POST,
                enterpriseBeta,
                null
        )), "updatedCount")).isEqualTo(enterpriseUnreadAfter);

        jdbcTemplate.update(
                """
                INSERT INTO notification (
                    recipient_type, recipient_id, category, type,
                    source_type, source_id, source_version, dedupe_key,
                    title, content, action_kind, action_resource_id,
                    read_at, archived_at, withdrawn_at, created_at
                ) VALUES (
                    'USER', 99001, 'SYSTEM', 'SYSTEM_ANNOUNCEMENT',
                    'SYSTEM_ANNOUNCEMENT', 77701, 1,
                    SHA2('task0029-withdrawn-notification', 256),
                    '系统公告', '这是一条已撤回的系统公告。',
                    'NONE', NULL, NULL, NULL,
                    '2026-07-28 04:01:00.000',
                    '2026-07-28 04:00:00.000'
                )
                """
        );
        long withdrawnNotificationId = jdbcTemplate.queryForObject(
                """
                SELECT id
                FROM notification
                WHERE source_type = 'SYSTEM_ANNOUNCEMENT'
                  AND source_id = 77701
                """,
                Long.class
        );
        assertError(
                exchange(
                        "/api/applicant/notifications/"
                                + withdrawnNotificationId,
                        HttpMethod.GET,
                        userAlpha,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "NOTIFICATION_NOT_FOUND"
        );
        assertError(
                exchange(
                        "/api/applicant/notifications/"
                                + withdrawnNotificationId + "/read",
                        HttpMethod.POST,
                        userAlpha,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "NOTIFICATION_NOT_FOUND"
        );
        assertError(
                exchange(
                        "/api/applicant/notifications/"
                                + withdrawnNotificationId + "/archive",
                        HttpMethod.POST,
                        userAlpha,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "NOTIFICATION_NOT_FOUND"
        );

        assertThat(exchange(
                "/api/enterprise/interviews/99507",
                HttpMethod.GET,
                null,
                null
        ).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange(
                "/api/enterprise/interviews/99507",
                HttpMethod.GET,
                userAlpha,
                null
        ).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private void seedJob(long id, long companyId, String title) {
        jdbcTemplate.update("""
                INSERT INTO job_position (
                    id, company_id, title, employment_type, city,
                    salary_min, salary_max, experience_level,
                    education_level, description, requirements,
                    lifecycle_status, version, content_version,
                    submitted_content_version, approved_content_version,
                    submitted_at, published_at, expires_at
                ) VALUES (
                    ?, ?, ?, 'FULL_TIME', 'Hangzhou',
                    10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
                    'Task29 interview backend integration fixture.',
                    'Java and database skills.', 'PUBLISHED',
                    2, 0, 0, 0,
                    '2026-01-01 00:00:00.000',
                    '2026-01-02 00:00:00.000',
                    '2099-12-31 00:00:00.000'
                )
                """, id, companyId, title);
    }

    private void seedApplication(
            long id,
            long applicantId,
            long companyId,
            long jobId
    ) {
        String jobTitle = jdbcTemplate.queryForObject(
                "SELECT title FROM job_position WHERE id = ?",
                String.class,
                jobId
        );
        String companyName = jdbcTemplate.queryForObject(
                "SELECT name FROM company WHERE id = ?",
                String.class,
                companyId
        );
        jdbcTemplate.update("""
                INSERT INTO job_application (
                    id, applicant_id, company_id, job_id,
                    source_resume_id, source_resume_version,
                    job_content_version, job_title_snapshot,
                    company_name_snapshot, status, version,
                    idempotency_key, submission_request_hash,
                    submitted_at, updated_at
                ) VALUES (
                    ?, ?, ?, ?, NULL, 0, 0, ?, ?,
                    'INTERVIEW', 2, ?,
                    SHA2(CONCAT('task29-', ?), 256),
                    '2026-07-28 00:00:00.000',
                    '2026-07-28 00:02:00.000'
                )
                """,
                id,
                applicantId,
                companyId,
                jobId,
                jobTitle,
                companyName,
                "task29-application-" + id,
                id
        );
        jdbcTemplate.update("""
                INSERT INTO application_resume_snapshot (
                    application_id, schema_version, resume_title,
                    template_code, applicant_name, phone, email,
                    target_position, avatar_url, completeness,
                    snapshot_json, content_hash, created_at
                ) VALUES (
                    ?, 1, 'Task29 Snapshot', 'BASIC_01',
                    ?, '13800009901', ?,
                    'Backend Engineer', NULL, 100,
                    CAST(? AS JSON), SHA2(?, 256),
                    '2026-07-28 00:00:00.000'
                )
                """,
                id,
                applicantId == USER_ALPHA
                        ? "Candidate Alpha"
                        : "Candidate Beta",
                "task29-" + applicantId + "@example.test",
                snapshotJson(applicantId),
                snapshotJson(applicantId)
        );
    }

    private void seedScheduledInterview(
            long id,
            long applicationId,
            long applicantId,
            long companyId,
            long jobId,
            String scheduledStartAt
    ) {
        jdbcTemplate.update("""
                INSERT INTO interview_schedule (
                    id, application_id, applicant_id, company_id, job_id,
                    round_no, method, scheduled_start_at, duration_minutes,
                    location_details, enterprise_note, status,
                    applicant_response, version, terminal_at,
                    created_at, updated_at
                ) VALUES (
                    ?, ?, ?, ?, ?, 1, 'ONLINE', ?, 60,
                    'seeded-meeting', NULL, 'SCHEDULED',
                    'PENDING', 0, NULL,
                    '2026-07-28 00:03:00.000',
                    '2026-07-28 00:03:00.000'
                )
                """,
                id,
                applicationId,
                applicantId,
                companyId,
                jobId,
                scheduledStartAt
        );
        jdbcTemplate.update("""
                INSERT INTO interview_event_record (
                    interview_id, action, before_status, after_status,
                    before_response, after_response, before_version,
                    after_version, scheduled_start_at, duration_minutes,
                    method, location_details, enterprise_note, actor_type,
                    actor_id, reason, occurred_at, trace_id
                ) VALUES (
                    ?, 'SCHEDULE', NULL, 'SCHEDULED',
                    NULL, 'PENDING', NULL, 0, ?, 60,
                    'ONLINE', 'seeded-meeting', NULL, 'ENTERPRISE',
                    ?, NULL, '2026-07-28 00:03:00.000',
                    'task29-seed'
                )
                """,
                id,
                scheduledStartAt,
                companyId == COMPANY_HISTORY
                        ? ENTERPRISE_HISTORY
                        : ENTERPRISE_ALPHA
        );
    }

    private String snapshotJson(long applicantId) {
        return "{\"title\":\"Task29 Snapshot\",\"description\":null,"
                + "\"templateCode\":\"BASIC_01\",\"name\":\"Candidate "
                + applicantId
                + "\",\"phone\":\"13800009901\",\"email\":\"task29-"
                + applicantId
                + "@example.test\",\"targetPosition\":\"Backend Engineer\","
                + "\"avatarUrl\":null,\"completeness\":100,"
                + "\"education\":[],\"experiences\":[],\"skills\":[]}";
    }

    private String login(String principalType, String username) {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/auth/login",
                Map.of(
                        "principalType",
                        principalType,
                        "username",
                        username,
                        "password",
                        PASSWORD
                ),
                Map.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return (String) response.getBody().get("accessToken");
    }

    private ResponseEntity<Map> exchange(
            String path,
            HttpMethod method,
            String token,
            Object body
    ) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return restTemplate.exchange(
                path,
                method,
                new HttpEntity<>(body, headers),
                Map.class
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> data(ResponseEntity<Map> response) {
        assertThat(response.getBody()).isNotNull();
        return (Map<String, Object>) response.getBody().get("data");
    }

    private long number(Map<String, Object> map, String key) {
        return ((Number) map.get(key)).longValue();
    }

    private void assertError(
            ResponseEntity<Map> response,
            HttpStatus status,
            String code
    ) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        assertThat(response.getBody()).containsEntry("code", code);
    }

    private Map<String, Object> mutableMap(
            String key1,
            Object value1,
            String key2,
            Object value2,
            String key3,
            Object value3
    ) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put(key1, value1);
        map.put(key2, value2);
        map.put(key3, value3);
        return map;
    }

    private Set<String> interviewSummaryFields() {
        return Set.of(
                "id",
                "applicationId",
                "applicantId",
                "applicantName",
                "jobId",
                "jobTitle",
                "companyId",
                "companyName",
                "roundNo",
                "scheduledStartAt",
                "durationMinutes",
                "method",
                "locationDetails",
                "status",
                "applicantResponse",
                "version",
                "createdAt",
                "updatedAt",
                "terminalAt"
        );
    }

    private Set<String> interviewDetailFields() {
        Set<String> fields = new java.util.HashSet<>(
                interviewSummaryFields()
        );
        fields.addAll(Set.of(
                "applicantPhone",
                "applicantEmail",
                "targetPosition",
                "enterpriseNote",
                "timeline"
        ));
        return fields;
    }

    private Set<String> interviewEventFields() {
        return Set.of(
                "id",
                "action",
                "beforeStatus",
                "afterStatus",
                "beforeResponse",
                "afterResponse",
                "beforeVersion",
                "afterVersion",
                "scheduledStartAt",
                "durationMinutes",
                "method",
                "locationDetails",
                "enterpriseNote",
                "actorType",
                "reason",
                "occurredAt"
        );
    }
}
