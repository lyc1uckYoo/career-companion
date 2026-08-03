package com.careercompanion.notification;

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

import java.util.ArrayList;
import java.util.LinkedHashMap;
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
class AdminAnnouncementBackendMySqlIT {

    private static final String PASSWORD = "LocalDemo123!";
    private static final long USER_ACTIVE = 109001L;
    private static final long USER_ACTIVE_SECOND = 109002L;
    private static final long USER_DISABLED = 109003L;
    private static final long COMPANY_ACTIVE = 109101L;
    private static final long COMPANY_PENDING = 109102L;
    private static final long COMPANY_DISABLED = 109103L;
    private static final long ENTERPRISE_ACTIVE = 109201L;
    private static final long ENTERPRISE_PENDING = 109202L;
    private static final long ENTERPRISE_DISABLED = 109203L;
    private static final long ADMIN = 109301L;
    private static final long SUPER_ADMIN = 109302L;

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
                    (109001, 'task30-user-active', ?, 'BCRYPT',
                     'Task30 User Active', 'ACTIVE'),
                    (109002, 'task30-user-second', ?, 'BCRYPT',
                     'Task30 User Second', 'ACTIVE'),
                    (109003, 'task30-user-disabled', ?, 'BCRYPT',
                     'Task30 User Disabled', 'DISABLED')
                """, bcrypt, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company (
                    id, name, industry, city, scale_code, review_status,
                    submitted_at
                ) VALUES
                    (109101, 'Task30 Active Company', 'Internet',
                     'Hangzhou', 3, 'APPROVED',
                     '2026-01-01 00:00:00.000'),
                    (109102, 'Task30 Pending Company', 'Internet',
                     'Shanghai', 3, 'DRAFT', NULL),
                    (109103, 'Task30 Disabled Company', 'Internet',
                     'Beijing', 3, 'REJECTED',
                     '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account (
                    id, username, password_hash, password_algorithm,
                    company_id, status
                ) VALUES
                    (109201, 'task30-enterprise-active', ?, 'BCRYPT',
                     109101, 'ACTIVE'),
                    (109202, 'task30-enterprise-pending', ?, 'BCRYPT',
                     109102, 'PENDING_REVIEW'),
                    (109203, 'task30-enterprise-disabled', ?, 'BCRYPT',
                     109103, 'DISABLED')
                """, bcrypt, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account (
                    id, username, password_hash, password_algorithm,
                    nickname, role_code, status
                ) VALUES
                    (109301, 'task30-admin', ?, 'BCRYPT',
                     'Task30 Admin', 'ADMIN', 'ACTIVE'),
                    (109302, 'task30-super-admin', ?, 'BCRYPT',
                     'Task30 Super Admin', 'SUPER_ADMIN', 'ACTIVE')
                """, bcrypt, bcrypt);
    }

    @Test
    @SuppressWarnings("unchecked")
    void enforcesPermissionStrictJsonFieldsFiltersAndTimeline() {
        String adminToken = login("ADMIN", "task30-admin");
        String superToken = login("ADMIN", "task30-super-admin");
        String userToken = login("USER", "task30-user-active");

        assertThat(exchange(
                "/api/admin/system-announcements",
                HttpMethod.GET,
                adminToken,
                null
        ).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exchange(
                "/api/admin/system-announcements",
                HttpMethod.GET,
                superToken,
                null
        ).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertError(
                exchange(
                        "/api/admin/system-announcements",
                        HttpMethod.GET,
                        userToken,
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );

        Map<String, Object> unknownCreate = contentBody(
                "严格公告",
                "严格正文",
                "ALL",
                null
        );
        unknownCreate.put("unexpected", true);
        assertError(
                exchange(
                        "/api/admin/system-announcements",
                        HttpMethod.POST,
                        adminToken,
                        unknownCreate
                ),
                HttpStatus.BAD_REQUEST,
                "ANNOUNCEMENT_VALIDATION_FAILED"
        );
        assertError(
                exchange(
                        "/api/admin/system-announcements/999999/withdraw",
                        HttpMethod.POST,
                        adminToken,
                        Map.of(
                                "version", 99,
                                "reason", "x",
                                "unexpected", true
                        )
                ),
                HttpStatus.BAD_REQUEST,
                "ANNOUNCEMENT_WITHDRAW_REASON_REQUIRED"
        );

        ResponseEntity<Map> created = create(
                adminToken,
                "筛选公告 Alpha",
                "包含 100%_ 精确字符的正文",
                "USER_ONE",
                USER_ACTIVE
        );
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> detail = data(created);
        assertThat(detail.keySet()).containsExactlyInAnyOrderElementsOf(
                detailFields()
        );
        assertThat(detail).containsEntry("status", "DRAFT");
        assertThat(number(detail, "version")).isZero();
        assertThat(number(detail, "recipientCount")).isZero();
        assertTime(detail.get("createdAt"));
        List<Map<String, Object>> events =
                (List<Map<String, Object>>) detail.get("events");
        assertThat(events).singleElement().satisfies(event -> {
            assertThat(event.keySet()).containsExactlyInAnyOrderElementsOf(
                    eventFields()
            );
            assertThat(event).containsEntry("action", "CREATE");
            assertThat(event).containsEntry("beforeStatus", null);
            assertThat(number(event, "afterVersion")).isZero();
            assertThat(number(event, "actorId")).isEqualTo(ADMIN);
            assertTime(event.get("occurredAt"));
        });
        long announcementId = number(detail, "id");
        Map<String, Object> updateBody = contentBody(
                "筛选公告 Alpha 更新",
                "包含 100%_ 精确字符的更新正文",
                "USER_ONE",
                USER_ACTIVE
        );
        updateBody.put("version", 0);
        Map<String, Object> updated = data(exchange(
                "/api/admin/system-announcements/" + announcementId,
                HttpMethod.PUT,
                superToken,
                updateBody
        ));
        assertThat(updated).containsEntry("status", "DRAFT");
        assertThat(number(updated, "version")).isOne();
        assertThat((List<Map<String, Object>>) updated.get("events"))
                .extracting(event -> event.get("action"))
                .containsExactly("CREATE", "UPDATE");
        Map<String, Object> fetched = data(exchange(
                "/api/admin/system-announcements/" + announcementId,
                HttpMethod.GET,
                adminToken,
                null
        ));
        assertThat(fetched.keySet()).containsExactlyInAnyOrderElementsOf(
                detailFields()
        );
        assertThat(fetched).containsEntry(
                "title",
                "筛选公告 Alpha 更新"
        );

        Map<String, Object> page = data(exchange(
                        "/api/admin/system-announcements"
                                + "?status=DRAFT&audienceType=USER_ONE"
                                + "&keyword=Alpha&page=1&size=20",
                HttpMethod.GET,
                adminToken,
                null
        ));
        List<Map<String, Object>> items =
                (List<Map<String, Object>>) page.get("items");
        assertThat(items).singleElement().satisfies(item -> {
            assertThat(item.keySet()).containsExactlyInAnyOrderElementsOf(
                    summaryFields()
            );
            assertThat(item).containsEntry("title", "筛选公告 Alpha 更新");
        });
    }

    @Test
    void publishesFiveAudienceTypesAndFullUnicodeSnapshot() {
        String token = login("ADMIN", "task30-admin");
        String supplementary = new String(Character.toChars(0x1F680));
        String fullContent = supplementary.repeat(2000);
        List<AudienceCase> cases = List.of(
                new AudienceCase("USER_ALL", null, expectedUsers()),
                new AudienceCase(
                        "ENTERPRISE_ALL",
                        null,
                        expectedEnterprises()
                ),
                new AudienceCase("ALL", null, expectedAll()),
                new AudienceCase(
                        "USER_ONE",
                        USER_ACTIVE,
                        Set.of("USER:" + USER_ACTIVE)
                ),
                new AudienceCase(
                        "ENTERPRISE_ONE",
                        ENTERPRISE_PENDING,
                        Set.of("ENTERPRISE:" + ENTERPRISE_PENDING)
                )
        );

        for (AudienceCase audienceCase : cases) {
            String body = "ALL".equals(audienceCase.audienceType())
                    ? fullContent
                    : "受众正文 " + audienceCase.audienceType();
            long id = number(data(create(
                    token,
                    "受众公告 " + audienceCase.audienceType(),
                    body,
                    audienceCase.audienceType(),
                    audienceCase.targetPrincipalId()
            )), "id");
            ResponseEntity<Map> published = exchange(
                    "/api/admin/system-announcements/" + id + "/publish",
                    HttpMethod.POST,
                    token,
                    Map.of("version", 0)
            );

            assertThat(published.getStatusCode()).isEqualTo(HttpStatus.OK);
            Map<String, Object> detail = data(published);
            assertThat(detail).containsEntry("status", "PUBLISHED");
            assertThat(number(detail, "version")).isEqualTo(1);
            assertThat(number(detail, "recipientCount"))
                    .isEqualTo(audienceCase.recipients().size());
            assertThat(notificationRecipients(id))
                    .containsExactlyInAnyOrderElementsOf(
                            audienceCase.recipients()
                    );
            assertNotificationFacts(id, body);
            if ("ALL".equals(audienceCase.audienceType())) {
                assertThat(jdbcTemplate.queryForObject(
                        """
                        SELECT MIN(CHAR_LENGTH(content))
                        FROM notification
                        WHERE source_type = 'SYSTEM_ANNOUNCEMENT'
                          AND source_id = ?
                          AND source_version = 1
                        """,
                        Integer.class,
                        id
                )).isEqualTo(2000);
                assertThat(jdbcTemplate.queryForList(
                        """
                        SELECT content
                        FROM notification
                        WHERE source_type = 'SYSTEM_ANNOUNCEMENT'
                          AND source_id = ?
                          AND source_version = 1
                        """,
                        String.class,
                        id
                )).allMatch(body::equals);
            }
        }

        long invalidTarget = number(data(create(
                token,
                "失效定向公告",
                "该公告不会发布",
                "USER_ONE",
                USER_DISABLED
        )), "id");
        assertError(
                exchange(
                        "/api/admin/system-announcements/"
                                + invalidTarget
                                + "/publish",
                        HttpMethod.POST,
                        token,
                        Map.of("version", 0)
                ),
                HttpStatus.NOT_FOUND,
                "ANNOUNCEMENT_TARGET_NOT_FOUND"
        );
        Map<String, Object> invalidTargetState = jdbcTemplate.queryForMap(
                """
                SELECT status, version
                FROM system_announcement
                WHERE id = ?
                """,
                invalidTarget
        );
        assertThat(invalidTargetState).containsEntry("status", "DRAFT");
        assertThat(number(invalidTargetState, "version")).isZero();
        assertThat(countEvents(invalidTarget)).isOne();
        assertThat(countNotifications(invalidTarget)).isZero();
    }

    @Test
    @SuppressWarnings("unchecked")
    void withdrawPreservesRecipientCountAndHidesOldInboxId() {
        String adminToken = login("ADMIN", "task30-admin");
        String userToken = login("USER", "task30-user-active");
        long id = number(data(create(
                adminToken,
                "撤回公告",
                "即将撤回的正文",
                "USER_ONE",
                USER_ACTIVE
        )), "id");
        Map<String, Object> published = data(exchange(
                "/api/admin/system-announcements/" + id + "/publish",
                HttpMethod.POST,
                adminToken,
                Map.of("version", 0)
        ));
        assertThat(number(published, "recipientCount")).isOne();
        long notificationId = jdbcTemplate.queryForObject(
                """
                SELECT id
                FROM notification
                WHERE source_type = 'SYSTEM_ANNOUNCEMENT'
                  AND source_id = ?
                  AND source_version = 1
                """,
                Long.class,
                id
        );

        assertThat(exchange(
                "/api/applicant/notifications/" + notificationId + "/read",
                HttpMethod.POST,
                userToken,
                null
        ).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exchange(
                "/api/applicant/notifications/" + notificationId + "/archive",
                HttpMethod.POST,
                userToken,
                null
        ).getStatusCode()).isEqualTo(HttpStatus.OK);

        Map<String, Object> withdrawn = data(exchange(
                "/api/admin/system-announcements/" + id + "/withdraw",
                HttpMethod.POST,
                adminToken,
                Map.of("version", 1, "reason", " 信息已经过期 ")
        ));
        assertThat(withdrawn).containsEntry("status", "WITHDRAWN");
        assertThat(number(withdrawn, "version")).isEqualTo(2);
        assertThat(number(withdrawn, "recipientCount")).isOne();
        assertThat((List<Map<String, Object>>) withdrawn.get("events"))
                .extracting(event -> event.get("action"))
                .containsExactly("CREATE", "PUBLISH", "WITHDRAW");
        Map<String, Object> notificationState = jdbcTemplate.queryForMap(
                """
                SELECT source_version, read_at, archived_at, withdrawn_at
                FROM notification
                WHERE id = ?
                """,
                notificationId
        );
        assertThat(number(notificationState, "source_version")).isOne();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT read_at IS NOT NULL FROM notification WHERE id = ?",
                Boolean.class,
                notificationId
        )).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT archived_at IS NOT NULL FROM notification WHERE id = ?",
                Boolean.class,
                notificationId
        )).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT withdrawn_at IS NOT NULL FROM notification WHERE id = ?",
                Boolean.class,
                notificationId
        )).isTrue();
        assertError(
                exchange(
                        "/api/applicant/notifications/" + notificationId,
                        HttpMethod.GET,
                        userToken,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "NOTIFICATION_NOT_FOUND"
        );
    }

    @Test
    void sameVersionConcurrentPublishHasOneWinner() throws Exception {
        String token = login("ADMIN", "task30-admin");
        long id = number(data(create(
                token,
                "并发公告",
                "并发正文",
                "USER_ONE",
                USER_ACTIVE_SECOND
        )), "id");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<ResponseEntity<Map>> action = () -> {
            ready.countDown();
            start.await();
            return exchange(
                    "/api/admin/system-announcements/" + id + "/publish",
                    HttpMethod.POST,
                    token,
                    Map.of("version", 0)
            );
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<ResponseEntity<Map>> responses = new ArrayList<>();
        try {
            Future<ResponseEntity<Map>> first = executor.submit(action);
            Future<ResponseEntity<Map>> second = executor.submit(action);
            ready.await();
            start.countDown();
            responses.add(first.get());
            responses.add(second.get());
        } finally {
            executor.shutdownNow();
        }

        assertThat(responses)
                .extracting(ResponseEntity::getStatusCode)
                .containsExactlyInAnyOrder(
                        HttpStatus.OK,
                        HttpStatus.CONFLICT
                );
        ResponseEntity<Map> loser = responses.stream()
                .filter(response ->
                        response.getStatusCode() == HttpStatus.CONFLICT)
                .findFirst()
                .orElseThrow();
        assertThat(loser.getBody())
                .containsEntry("code", "ANNOUNCEMENT_VERSION_CONFLICT");
        assertThat(countEvents(id)).isEqualTo(2);
        assertThat(countNotifications(id)).isOne();
    }

    @Test
    void eventFanoutAndWithdrawFailuresRollBackWholeTransaction() {
        String token = login("ADMIN", "task30-admin");
        long eventFailureId = number(data(create(
                token,
                "事件失败公告",
                "事件失败正文",
                "USER_ONE",
                USER_ACTIVE
        )), "id");
        withTrigger(
                "trg_task0030_fail_event",
                """
                CREATE TRIGGER trg_task0030_fail_event
                BEFORE INSERT ON system_announcement_event
                FOR EACH ROW
                BEGIN
                    IF NEW.announcement_id = %d
                       AND NEW.action = 'PUBLISH' THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT = 'task0030 event failure';
                    END IF;
                END
                """.formatted(eventFailureId),
                () -> assertSafeInternal(exchange(
                        "/api/admin/system-announcements/"
                                + eventFailureId
                                + "/publish",
                        HttpMethod.POST,
                        token,
                        Map.of("version", 0)
                ))
        );
        assertDraftRollback(eventFailureId);

        long fanoutFailureId = number(data(create(
                token,
                "收件失败公告",
                "收件失败正文",
                "USER_ONE",
                USER_ACTIVE
        )), "id");
        withTrigger(
                "trg_task0030_fail_fanout",
                """
                CREATE TRIGGER trg_task0030_fail_fanout
                BEFORE INSERT ON notification
                FOR EACH ROW
                BEGIN
                    IF NEW.source_type = 'SYSTEM_ANNOUNCEMENT'
                       AND NEW.source_id = %d THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT = 'task0030 fanout failure';
                    END IF;
                END
                """.formatted(fanoutFailureId),
                () -> assertSafeInternal(exchange(
                        "/api/admin/system-announcements/"
                                + fanoutFailureId
                                + "/publish",
                        HttpMethod.POST,
                        token,
                        Map.of("version", 0)
                ))
        );
        assertDraftRollback(fanoutFailureId);

        long withdrawFailureId = number(data(create(
                token,
                "撤回失败公告",
                "撤回失败正文",
                "USER_ONE",
                USER_ACTIVE
        )), "id");
        assertThat(exchange(
                "/api/admin/system-announcements/"
                        + withdrawFailureId
                        + "/publish",
                HttpMethod.POST,
                token,
                Map.of("version", 0)
        ).getStatusCode()).isEqualTo(HttpStatus.OK);
        withTrigger(
                "trg_task0030_fail_withdraw",
                """
                CREATE TRIGGER trg_task0030_fail_withdraw
                BEFORE UPDATE ON notification
                FOR EACH ROW
                BEGIN
                    IF OLD.source_type = 'SYSTEM_ANNOUNCEMENT'
                       AND OLD.source_id = %d
                       AND NEW.withdrawn_at IS NOT NULL THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT = 'task0030 withdraw failure';
                    END IF;
                END
                """.formatted(withdrawFailureId),
                () -> assertSafeInternal(exchange(
                        "/api/admin/system-announcements/"
                                + withdrawFailureId
                                + "/withdraw",
                        HttpMethod.POST,
                        token,
                        Map.of("version", 1, "reason", "撤回失败验证")
                ))
        );
        Map<String, Object> withdrawFailureState = jdbcTemplate.queryForMap(
                """
                SELECT status, version
                FROM system_announcement
                WHERE id = ?
                """,
                withdrawFailureId
        );
        assertThat(withdrawFailureState)
                .containsEntry("status", "PUBLISHED");
        assertThat(number(withdrawFailureState, "version")).isOne();
        assertThat(countEvents(withdrawFailureId)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT withdrawn_at IS NULL
                FROM notification
                WHERE source_type = 'SYSTEM_ANNOUNCEMENT'
                  AND source_id = ?
                """,
                Boolean.class,
                withdrawFailureId
        )).isTrue();
    }

    private ResponseEntity<Map> create(
            String token,
            String title,
            String content,
            String audienceType,
            Long targetPrincipalId
    ) {
        return exchange(
                "/api/admin/system-announcements",
                HttpMethod.POST,
                token,
                contentBody(
                        title,
                        content,
                        audienceType,
                        targetPrincipalId
                )
        );
    }

    private Map<String, Object> contentBody(
            String title,
            String content,
            String audienceType,
            Long targetPrincipalId
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("content", content);
        body.put("audienceType", audienceType);
        if (targetPrincipalId != null) {
            body.put("targetPrincipalId", targetPrincipalId);
        }
        return body;
    }

    private Set<String> expectedUsers() {
        return Set.copyOf(jdbcTemplate.queryForList(
                """
                SELECT CONCAT('USER:', id)
                FROM applicant_account
                WHERE status = 'ACTIVE'
                """,
                String.class
        ));
    }

    private Set<String> expectedEnterprises() {
        return Set.copyOf(jdbcTemplate.queryForList(
                """
                SELECT CONCAT('ENTERPRISE:', id)
                FROM enterprise_account
                WHERE status IN ('ACTIVE', 'PENDING_REVIEW')
                """,
                String.class
        ));
    }

    private Set<String> expectedAll() {
        java.util.HashSet<String> all =
                new java.util.HashSet<>(expectedUsers());
        all.addAll(expectedEnterprises());
        return Set.copyOf(all);
    }

    private Set<String> notificationRecipients(long announcementId) {
        return Set.copyOf(jdbcTemplate.queryForList(
                """
                SELECT CONCAT(recipient_type, ':', recipient_id)
                FROM notification
                WHERE source_type = 'SYSTEM_ANNOUNCEMENT'
                  AND source_id = ?
                  AND source_version = 1
                """,
                String.class,
                announcementId
        ));
    }

    private void assertNotificationFacts(
            long announcementId,
            String content
    ) {
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification
                WHERE source_type = 'SYSTEM_ANNOUNCEMENT'
                  AND source_id = ?
                  AND (
                      category <> 'SYSTEM'
                      OR type <> 'SYSTEM_ANNOUNCEMENT'
                      OR source_version <> 1
                      OR title NOT LIKE '受众公告 %%'
                      OR content <> ?
                      OR action_kind <> 'NONE'
                      OR action_resource_id IS NOT NULL
                      OR dedupe_key <> LOWER(SHA2(CONCAT(
                          recipient_type, ':', recipient_id,
                          ':SYSTEM_ANNOUNCEMENT:SYSTEM_ANNOUNCEMENT:',
                          source_id, ':', source_version
                      ), 256))
                  )
                """,
                Integer.class,
                announcementId,
                content
        )).isZero();
    }

    private void assertDraftRollback(long announcementId) {
        Map<String, Object> state = jdbcTemplate.queryForMap(
                """
                SELECT status, version
                FROM system_announcement
                WHERE id = ?
                """,
                announcementId
        );
        assertThat(state).containsEntry("status", "DRAFT");
        assertThat(number(state, "version")).isZero();
        assertThat(countEvents(announcementId)).isOne();
        assertThat(countNotifications(announcementId)).isZero();
    }

    private int countEvents(long announcementId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM system_announcement_event
                WHERE announcement_id = ?
                """,
                Integer.class,
                announcementId
        );
    }

    private int countNotifications(long announcementId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification
                WHERE source_type = 'SYSTEM_ANNOUNCEMENT'
                  AND source_id = ?
                """,
                Integer.class,
                announcementId
        );
    }

    private void withTrigger(
            String triggerName,
            String createSql,
            Runnable action
    ) {
        jdbcTemplate.execute("DROP TRIGGER IF EXISTS " + triggerName);
        jdbcTemplate.execute(createSql);
        try {
            action.run();
        } finally {
            jdbcTemplate.execute("DROP TRIGGER IF EXISTS " + triggerName);
        }
    }

    private void assertSafeInternal(ResponseEntity<Map> response) {
        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody())
                .containsEntry("code", "INTERNAL_ERROR");
        assertThat(response.getBody().toString())
                .doesNotContain(
                        "system_announcement",
                        "notification",
                        "task0030",
                        "正文"
                );
    }

    private String login(String principalType, String username) {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/auth/login",
                Map.of(
                        "principalType", principalType,
                        "username", username,
                        "password", PASSWORD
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

    private void assertTime(Object value) {
        assertThat(value)
                .isInstanceOf(String.class)
                .asString()
                .matches(
                        "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:"
                                + "\\d{2}\\.\\d{3}\\+08:00"
                );
    }

    private Set<String> summaryFields() {
        return Set.of(
                "id",
                "title",
                "contentExcerpt",
                "audienceType",
                "targetPrincipalId",
                "status",
                "version",
                "createdBy",
                "recipientCount",
                "createdAt",
                "updatedAt",
                "publishedAt",
                "withdrawnAt"
        );
    }

    private Set<String> detailFields() {
        return Set.of(
                "id",
                "title",
                "content",
                "audienceType",
                "targetPrincipalId",
                "status",
                "version",
                "createdBy",
                "recipientCount",
                "createdAt",
                "updatedAt",
                "publishedAt",
                "withdrawnAt",
                "events"
        );
    }

    private Set<String> eventFields() {
        return Set.of(
                "id",
                "action",
                "beforeStatus",
                "afterStatus",
                "beforeVersion",
                "afterVersion",
                "contentHash",
                "audienceType",
                "targetPrincipalId",
                "actorType",
                "actorId",
                "reason",
                "occurredAt",
                "traceId"
        );
    }

    private record AudienceCase(
            String audienceType,
            Long targetPrincipalId,
            Set<String> recipients
    ) {
    }
}
