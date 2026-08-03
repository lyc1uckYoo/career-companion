package com.careercompanion.rag.knowledge.access;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.AuthorizationException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@Profile("identity")
public class KnowledgeAccessService {

    private final KnowledgeAccessLookup lookup;

    public KnowledgeAccessService(KnowledgeAccessLookup lookup) {
        this.lookup = lookup;
    }

    public List<Long> resolve(
            AuthenticatedPrincipal principal,
            List<Long> requestedBaseIds
    ) {
        List<Long> visible = lookup.visibleBaseIds(
                principal.principalId(),
                principal.principalType()
        );
        Set<Long> visibleSet = new LinkedHashSet<>(visible);
        if (requestedBaseIds == null || requestedBaseIds.isEmpty()) {
            return List.copyOf(visibleSet);
        }
        List<Long> requested = requestedBaseIds.stream()
                .filter(value -> value != null && value > 0)
                .distinct()
                .limit(50)
                .toList();
        if (!visibleSet.containsAll(requested)) {
            throw AuthorizationException.forbidden();
        }
        return requested;
    }
}
