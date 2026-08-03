package com.careercompanion.rag.knowledge.access;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.framework.auth.PrincipalType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KnowledgeAccessServiceTest {

    @Test
    void returnsOnlyRequestedBasesInsideThePrincipalsVisibleScope() {
        KnowledgeAccessService service = new KnowledgeAccessService(
                (principalId, principalType) -> List.of(11L, 12L, 15L)
        );

        List<Long> resolved = service.resolve(
                principal(7L, PrincipalType.USER),
                List.of(12L, 12L)
        );

        assertThat(resolved).containsExactly(12L);
    }

    @Test
    void rejectsARequestContainingAnyUnauthorizedBase() {
        KnowledgeAccessService service = new KnowledgeAccessService(
                (principalId, principalType) -> List.of(11L, 12L)
        );

        assertThatThrownBy(() -> service.resolve(
                principal(7L, PrincipalType.USER),
                List.of(12L, 99L)
        )).isInstanceOf(AuthorizationException.class);
    }

    @Test
    void usesTheEntireVisibleScopeWhenNoBaseWasRequested() {
        KnowledgeAccessService service = new KnowledgeAccessService(
                (principalId, principalType) -> {
                    assertThat(principalId).isEqualTo(23L);
                    assertThat(principalType).isEqualTo(PrincipalType.ENTERPRISE);
                    return List.of(31L, 32L);
                }
        );

        List<Long> resolved = service.resolve(
                principal(23L, PrincipalType.ENTERPRISE),
                List.of()
        );

        assertThat(resolved).containsExactly(31L, 32L);
    }

    private AuthenticatedPrincipal principal(
            long id,
            PrincipalType type
    ) {
        return new AuthenticatedPrincipal(id, type, "tester", List.of());
    }
}
