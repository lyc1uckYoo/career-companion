package com.careercompanion.rag.knowledge.access;

import com.careercompanion.framework.auth.PrincipalType;

import java.util.List;

@FunctionalInterface
public interface KnowledgeAccessLookup {

    List<Long> visibleBaseIds(long principalId, PrincipalType principalType);
}
