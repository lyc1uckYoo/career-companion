package com.careercompanion.recruitment.account.admin.application;

import com.careercompanion.recruitment.account.application.AccountAuxiliaryException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Set;

public final class AdminAccountQueries {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final Set<String> ACCOUNT_STATUSES = Set.of("ACTIVE", "DISABLED");
    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "SUPER_ADMIN");
    private static final Set<String> ACTOR_TYPES =
            Set.of("SYSTEM", "USER", "ENTERPRISE", "ADMIN");
    private static final Set<String> MODULES =
            Set.of("AUTH", "APPLICATION_WORKSPACE", "ADMIN_USER", "ADMIN_ACCOUNT");
    private static final Set<String> RESULTS = Set.of("SUCCESS", "FAILURE");
    private static final Set<String> ACTIONS = Set.of(
            "APPLICANT_REGISTER",
            "ENTERPRISE_REGISTER",
            "PASSWORD_RESET",
            "PASSWORD_CHANGE",
            "WORKSPACE_UPDATE",
            "NOTE_CREATE",
            "NOTE_UPDATE",
            "NOTE_DELETE",
            "RECAP_COMPLETE",
            "ADMIN_USER_STATUS_UPDATE",
            "ADMIN_ACCOUNT_CREATE",
            "ADMIN_ACCOUNT_UPDATE",
            "ADMIN_ACCOUNT_STATUS_UPDATE"
    );

    private AdminAccountQueries() {
    }

    public record User(
            int page,
            int size,
            String status,
            String keyword,
            int offset
    ) {
        public static User parse(int page, int size, String status, String keyword) {
            PageInput input = parsePage(page, size);
            return new User(
                    page,
                    size,
                    optionalEnum(status, ACCOUNT_STATUSES),
                    optionalKeyword(keyword),
                    input.offset
            );
        }
    }

    public record Admin(
            int page,
            int size,
            String status,
            String roleCode,
            String keyword,
            int offset
    ) {
        public static Admin parse(
                int page,
                int size,
                String status,
                String roleCode,
                String keyword
        ) {
            PageInput input = parsePage(page, size);
            return new Admin(
                    page,
                    size,
                    optionalEnum(status, ACCOUNT_STATUSES),
                    optionalEnum(roleCode, ADMIN_ROLES),
                    optionalKeyword(keyword),
                    input.offset
            );
        }
    }

    public record Logs(
            int page,
            int size,
            String actorType,
            String module,
            String action,
            String result,
            Instant begin,
            Instant end,
            int offset
    ) {
        public static Logs parse(
                int page,
                int size,
                String actorType,
                String module,
                String action,
                String result,
                LocalDate begin,
                LocalDate end
        ) {
            PageInput input = parsePage(page, size);
            if ((begin == null) != (end == null)
                    || (begin != null && (end.isBefore(begin)
                    || ChronoUnit.DAYS.between(begin, end) > 92))) {
                throw AccountAuxiliaryException.validation();
            }
            return new Logs(
                    page,
                    size,
                    optionalEnum(actorType, ACTOR_TYPES),
                    optionalEnum(module, MODULES),
                    optionalEnum(action, ACTIONS),
                    optionalEnum(result, RESULTS),
                    begin == null ? null
                            : begin.atStartOfDay(SHANGHAI).toInstant(),
                    end == null ? null
                            : end.plusDays(1).atStartOfDay(SHANGHAI).toInstant(),
                    input.offset
            );
        }
    }

    private static PageInput parsePage(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw AccountAuxiliaryException.validation();
        }
        try {
            return new PageInput(Math.multiplyExact(page - 1, size));
        }
        catch (ArithmeticException exception) {
            throw AccountAuxiliaryException.validation();
        }
    }

    private static String optionalEnum(String value, Set<String> allowed) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!allowed.contains(normalized)) {
            throw AccountAuxiliaryException.validation();
        }
        return normalized;
    }

    private static String optionalKeyword(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < 1 || length > 64) {
            throw AccountAuxiliaryException.validation();
        }
        return normalized;
    }

    private record PageInput(int offset) {
    }
}
