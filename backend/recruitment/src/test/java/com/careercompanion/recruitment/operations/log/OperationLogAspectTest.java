package com.careercompanion.recruitment.operations.log;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.framework.web.ApiException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OperationLogAspectTest {

    private final OperationLogRecorder recorder =
            mock(OperationLogRecorder.class);
    private final ProceedingJoinPoint joinPoint =
            mock(ProceedingJoinPoint.class);
    private final OperationLogged operation = mock(OperationLogged.class);
    private final OperationLogAspect aspect =
            new OperationLogAspect(recorder);

    @AfterEach
    void clearPrincipal() {
        PrincipalContext.clear();
    }

    @Test
    void recordsSuccessfulAnnotatedOperationWithoutRequestContent()
            throws Throwable {
        principal();
        operation();
        when(joinPoint.getArgs()).thenReturn(
                new Object[]{42L, "request body is not logged"});
        when(joinPoint.proceed()).thenReturn("updated");

        assertThat(aspect.record(joinPoint, operation))
                .isEqualTo("updated");

        OperationLogEntry entry = capturedEntry();
        assertThat(entry.actorType()).isEqualTo("ADMIN");
        assertThat(entry.actorId()).isEqualTo(7L);
        assertThat(entry.targetId()).isEqualTo(42L);
        assertThat(entry.result()).isEqualTo("SUCCESS");
        assertThat(entry.errorCode()).isNull();
    }

    @Test
    void recordsStableErrorCodeAndRethrowsFailure() throws Throwable {
        principal();
        operation();
        when(joinPoint.getArgs()).thenReturn(new Object[]{42L});
        ApiException failure = new ApiException(
                HttpStatus.CONFLICT,
                "ACCOUNT_VERSION_CONFLICT",
                "conflict"
        );
        when(joinPoint.proceed()).thenThrow(failure);

        assertThatThrownBy(() -> aspect.record(joinPoint, operation))
                .isSameAs(failure);

        OperationLogEntry entry = capturedEntry();
        assertThat(entry.result()).isEqualTo("FAILURE");
        assertThat(entry.errorCode())
                .isEqualTo("ACCOUNT_VERSION_CONFLICT");
    }

    private void principal() {
        PrincipalContext.set(new AuthenticatedPrincipal(
                7L,
                PrincipalType.ADMIN,
                "admin",
                List.of("ADMIN")
        ));
    }

    private void operation() {
        when(operation.module()).thenReturn("ADMIN_USER");
        when(operation.action())
                .thenReturn("ADMIN_USER_STATUS_UPDATE");
        when(operation.targetType())
                .thenReturn("APPLICANT_ACCOUNT");
        when(operation.targetIdArgument()).thenReturn(0);
    }

    private OperationLogEntry capturedEntry() {
        ArgumentCaptor<OperationLogEntry> captor =
                ArgumentCaptor.forClass(OperationLogEntry.class);
        verify(recorder).record(captor.capture());
        return captor.getValue();
    }
}
