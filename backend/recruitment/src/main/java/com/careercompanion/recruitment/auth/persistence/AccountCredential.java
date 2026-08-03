package com.careercompanion.recruitment.auth.persistence;

import com.careercompanion.framework.auth.PrincipalType;

public record AccountCredential(
        long id,
        PrincipalType principalType,
        String username,
        String passwordHash,
        String passwordAlgorithm,
        String status,
        String roleCode,
        int version,
        boolean passwordResetRequired
) {
}
