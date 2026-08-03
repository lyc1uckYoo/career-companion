package com.careercompanion.recruitment.account.admin.application;

import com.careercompanion.recruitment.account.admin.persistence.AdminAccountOperationsMapper;
import com.careercompanion.recruitment.account.admin.persistence.AdminAccountOperationsMapper.AdminRow;
import com.careercompanion.recruitment.account.admin.persistence.AdminAccountOperationsMapper.NewAdminRow;
import com.careercompanion.recruitment.account.admin.persistence.AdminAccountOperationsMapper.OperationLogRow;
import com.careercompanion.recruitment.account.admin.persistence.AdminAccountOperationsMapper.UserRow;
import com.careercompanion.recruitment.account.admin.persistence.AdminAccountOperationsMapper.UserStatisticsRow;
import com.careercompanion.recruitment.account.admin.web.AdminAccountRequests;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryException;
import com.careercompanion.recruitment.account.application.ContactNormalizer;
import com.careercompanion.recruitment.account.application.ContactNormalizer.ContactType;
import com.careercompanion.recruitment.auth.application.CredentialVerifier;
import com.careercompanion.recruitment.operations.log.OperationLogged;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@Profile("identity")
public class AdminAccountOperationsService {

    private static final Pattern USERNAME =
            Pattern.compile("^[A-Za-z0-9._-]{4,64}$");

    private final AdminAccountOperationsMapper mapper;
    private final ContactNormalizer contacts;
    private final CredentialVerifier credentials;

    public AdminAccountOperationsService(
            AdminAccountOperationsMapper mapper,
            ContactNormalizer contacts,
            CredentialVerifier credentials
    ) {
        this.mapper = mapper;
        this.contacts = contacts;
        this.credentials = credentials;
    }

    @Transactional(readOnly = true)
    public AdminAccountViews.Page<AdminAccountViews.UserItem> users(
            AdminAccountQueries.User query
    ) {
        long total = mapper.countUsers(query);
        List<AdminAccountViews.UserItem> items = query.offset() >= total
                ? List.of()
                : mapper.findUsers(query).stream().map(this::userView).toList();
        return new AdminAccountViews.Page<>(
                items, query.page(), query.size(), total
        );
    }

    @Transactional(readOnly = true)
    public AdminAccountViews.UserStatistics userStatistics() {
        UserStatisticsRow row = mapper.userStatistics(
                Instant.now().minus(7, ChronoUnit.DAYS)
        );
        return new AdminAccountViews.UserStatistics(
                row.total(), row.active(), row.disabled(), row.newLast7Days()
        );
    }

    @Transactional(readOnly = true)
    public AdminAccountViews.UserItem user(long id) {
        return userView(requireUser(mapper.findUser(id)));
    }

    @Transactional
    @OperationLogged(
            module = "ADMIN_USER",
            action = "ADMIN_USER_STATUS_UPDATE",
            targetType = "APPLICANT_ACCOUNT",
            targetIdArgument = 0
    )
    public AdminAccountViews.UserItem updateUserStatus(
            long id,
            AdminAccountRequests.StatusUpdate request
    ) {
        validateStatusRequest(request);
        try {
            UserRow current = requireUser(mapper.findUserForUpdate(id));
            if (current.version() != request.version()) {
                throw AccountAuxiliaryException.accountVersionConflict();
            }
            if (mapper.updateUserStatus(
                    id, request.status(), request.version()
            ) != 1) {
                throw AccountAuxiliaryException.accountVersionConflict();
            }
            return userView(requireUser(mapper.findUser(id)));
        }
        catch (PessimisticLockingFailureException exception) {
            throw AccountAuxiliaryException.concurrentConflict();
        }
    }

    @Transactional(readOnly = true)
    public AdminAccountViews.Page<AdminAccountViews.AdminItem> admins(
            AdminAccountQueries.Admin query
    ) {
        long total = mapper.countAdmins(query);
        List<AdminAccountViews.AdminItem> items = query.offset() >= total
                ? List.of()
                : mapper.findAdmins(query).stream().map(this::adminView).toList();
        return new AdminAccountViews.Page<>(
                items, query.page(), query.size(), total
        );
    }

    @Transactional
    public AdminAccountViews.AdminItem create(
            AdminAccountRequests.Create request
    ) {
        if (request == null) {
            throw AccountAuxiliaryException.validation();
        }
        String username = username(request.username());
        String nickname = text(request.nickname(), 1, 64);
        String roleCode = role(request.roleCode());
        validatePassword(request.password(), request.confirmPassword());
        String phone = contacts.normalizePhone(request.phone(), true);
        String email = contacts.normalizeEmail(request.email(), true);
        NewAdminRow row = new NewAdminRow(
                username,
                credentials.bcrypt(request.password()),
                nickname,
                roleCode,
                phone,
                email
        );
        try {
            mapper.insertAdmin(row);
        }
        catch (DuplicateKeyException exception) {
            throw classifyDuplicate(exception);
        }
        return adminView(requireAdmin(mapper.findAdmin(row.getId())));
    }

    @Transactional
    public AdminAccountViews.AdminItem update(
            long actorId,
            long id,
            AdminAccountRequests.Update request
    ) {
        if (request == null
                || !request.allKeysPresent()
                || request.version() == null
                || request.version() < 0) {
            throw AccountAuxiliaryException.validation();
        }
        String nickname = text(request.nickname(), 1, 64);
        String roleCode = role(request.roleCode());
        String phone = contacts.normalizePhone(request.phone(), true);
        String email = contacts.normalizeEmail(request.email(), true);
        String passwordHash = optionalPassword(
                request.newPassword(), request.confirmPassword()
        );
        try {
            List<AdminRow> activeSuperAdmins = mapper.lockActiveSuperAdmins();
            AdminRow current = lockedTarget(activeSuperAdmins, id);
            if (current.version() != request.version()) {
                throw AccountAuxiliaryException.accountVersionConflict();
            }
            if (passwordHash != null
                    && credentials.matchesBcrypt(
                    request.newPassword(), current.passwordHash()
            )) {
                throw AccountAuxiliaryException.passwordReuse();
            }
            requireSuperAdminRemains(
                    activeSuperAdmins,
                    current,
                    roleCode,
                    current.status()
            );
            if (mapper.updateAdmin(
                    id,
                    nickname,
                    roleCode,
                    phone,
                    email,
                    passwordHash,
                    request.version()
            ) != 1) {
                throw AccountAuxiliaryException.accountVersionConflict();
            }
            return adminView(requireAdmin(mapper.findAdmin(id)));
        }
        catch (DuplicateKeyException exception) {
            throw classifyDuplicate(exception);
        }
        catch (PessimisticLockingFailureException exception) {
            throw AccountAuxiliaryException.concurrentConflict();
        }
    }

    @Transactional
    public AdminAccountViews.AdminItem updateStatus(
            long actorId,
            long id,
            AdminAccountRequests.StatusUpdate request
    ) {
        validateStatusRequest(request);
        if (actorId == id && "DISABLED".equals(request.status())) {
            throw AccountAuxiliaryException.selfDisableForbidden();
        }
        try {
            List<AdminRow> activeSuperAdmins = mapper.lockActiveSuperAdmins();
            AdminRow current = lockedTarget(activeSuperAdmins, id);
            if (current.version() != request.version()) {
                throw AccountAuxiliaryException.accountVersionConflict();
            }
            requireSuperAdminRemains(
                    activeSuperAdmins,
                    current,
                    current.roleCode(),
                    request.status()
            );
            if (mapper.updateAdminStatus(
                    id, request.status(), request.version()
            ) != 1) {
                throw AccountAuxiliaryException.accountVersionConflict();
            }
            return adminView(requireAdmin(mapper.findAdmin(id)));
        }
        catch (PessimisticLockingFailureException exception) {
            throw AccountAuxiliaryException.concurrentConflict();
        }
    }

    @Transactional(readOnly = true)
    public AdminAccountViews.Page<AdminAccountViews.OperationLogItem> logs(
            AdminAccountQueries.Logs query
    ) {
        long total = mapper.countLogs(query);
        List<AdminAccountViews.OperationLogItem> items = query.offset() >= total
                ? List.of()
                : mapper.findLogs(query).stream().map(this::logView).toList();
        return new AdminAccountViews.Page<>(
                items, query.page(), query.size(), total
        );
    }

    private AdminRow lockedTarget(List<AdminRow> activeSuperAdmins, long id) {
        return activeSuperAdmins.stream()
                .filter(row -> row.id() == id)
                .findFirst()
                .orElseGet(() -> requireAdmin(mapper.findAdminForUpdate(id)));
    }

    private void requireSuperAdminRemains(
            List<AdminRow> activeSuperAdmins,
            AdminRow current,
            String targetRole,
            String targetStatus
    ) {
        boolean currentlyActiveSuper =
                "SUPER_ADMIN".equals(current.roleCode())
                        && "ACTIVE".equals(current.status());
        boolean remainsActiveSuper =
                "SUPER_ADMIN".equals(targetRole)
                        && "ACTIVE".equals(targetStatus);
        if (currentlyActiveSuper
                && !remainsActiveSuper
                && activeSuperAdmins.size() <= 1) {
            throw AccountAuxiliaryException.lastSuperAdmin();
        }
    }

    private void validateStatusRequest(AdminAccountRequests.StatusUpdate request) {
        if (request == null
                || request.version() == null
                || request.version() < 0
                || (!"ACTIVE".equals(request.status())
                && !"DISABLED".equals(request.status()))) {
            throw AccountAuxiliaryException.validation();
        }
    }

    private String username(String value) {
        if (value == null) {
            throw AccountAuxiliaryException.validation();
        }
        String normalized = value.trim();
        if (!USERNAME.matcher(normalized).matches()) {
            throw AccountAuxiliaryException.validation();
        }
        return normalized;
    }

    private String text(String value, int min, int max) {
        if (value == null) {
            throw AccountAuxiliaryException.validation();
        }
        String normalized = value.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < min || length > max) {
            throw AccountAuxiliaryException.validation();
        }
        return normalized;
    }

    private String role(String value) {
        if (!"ADMIN".equals(value) && !"SUPER_ADMIN".equals(value)) {
            throw AccountAuxiliaryException.validation();
        }
        return value;
    }

    private void validatePassword(String password, String confirmation) {
        if (password == null
                || confirmation == null
                || !password.equals(confirmation)
                || password.length() < 8
                || password.length() > 128
                || password.codePoints().noneMatch(Character::isLetter)
                || password.codePoints().noneMatch(Character::isDigit)
                || password.codePoints().anyMatch(Character::isISOControl)) {
            throw AccountAuxiliaryException.validation();
        }
    }

    private String optionalPassword(String password, String confirmation) {
        boolean passwordEmpty = password == null || password.isBlank();
        boolean confirmationEmpty =
                confirmation == null || confirmation.isBlank();
        if (passwordEmpty && confirmationEmpty) {
            return null;
        }
        validatePassword(password, confirmation);
        return credentials.bcrypt(password);
    }

    private AccountAuxiliaryException classifyDuplicate(
            DuplicateKeyException exception
    ) {
        String message = exception.getMostSpecificCause().getMessage()
                .toLowerCase(Locale.ROOT);
        return message.contains("username")
                ? AccountAuxiliaryException.usernameExists()
                : AccountAuxiliaryException.contactExists();
    }

    private UserRow requireUser(UserRow row) {
        if (row == null) {
            throw AccountAuxiliaryException.accountNotFound();
        }
        return row;
    }

    private AdminRow requireAdmin(AdminRow row) {
        if (row == null) {
            throw AccountAuxiliaryException.accountNotFound();
        }
        return row;
    }

    private AdminAccountViews.UserItem userView(UserRow row) {
        return new AdminAccountViews.UserItem(
                row.id(),
                row.username(),
                row.nickname(),
                row.status(),
                row.version(),
                row.createdAt(),
                row.updatedAt()
        );
    }

    private AdminAccountViews.AdminItem adminView(AdminRow row) {
        return new AdminAccountViews.AdminItem(
                row.id(),
                row.username(),
                row.nickname(),
                row.roleCode(),
                row.status(),
                contacts.mask(ContactType.PHONE, row.phone()),
                contacts.mask(ContactType.EMAIL, row.email()),
                row.version(),
                row.createdAt(),
                row.updatedAt()
        );
    }

    private AdminAccountViews.OperationLogItem logView(OperationLogRow row) {
        return new AdminAccountViews.OperationLogItem(
                row.id(),
                row.actorType(),
                row.actorId(),
                row.module(),
                row.action(),
                row.targetType(),
                row.targetId(),
                row.result(),
                row.errorCode(),
                row.durationMs(),
                row.traceId(),
                row.occurredAt()
        );
    }
}
