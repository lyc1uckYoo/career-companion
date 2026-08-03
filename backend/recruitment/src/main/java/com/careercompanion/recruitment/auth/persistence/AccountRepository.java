package com.careercompanion.recruitment.auth.persistence;

import com.careercompanion.framework.auth.PrincipalType;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("identity")
public class AccountRepository {

    private final ApplicantAccountMapper applicantAccountMapper;
    private final EnterpriseAccountMapper enterpriseAccountMapper;
    private final AdminAccountMapper adminAccountMapper;
    private final LegacyIdentityMappingMapper legacyIdentityMappingMapper;

    public AccountRepository(
            ApplicantAccountMapper applicantAccountMapper,
            EnterpriseAccountMapper enterpriseAccountMapper,
            AdminAccountMapper adminAccountMapper,
            LegacyIdentityMappingMapper legacyIdentityMappingMapper
    ) {
        this.applicantAccountMapper = applicantAccountMapper;
        this.enterpriseAccountMapper = enterpriseAccountMapper;
        this.adminAccountMapper = adminAccountMapper;
        this.legacyIdentityMappingMapper = legacyIdentityMappingMapper;
    }

    public AccountCredential findByUsername(PrincipalType principalType, String username) {
        AccountRow row = switch (principalType) {
            case USER -> applicantAccountMapper.findByUsername(username);
            case ENTERPRISE -> enterpriseAccountMapper.findByUsername(username);
            case ADMIN -> adminAccountMapper.findByUsername(username);
        };
        return toCredential(principalType, row);
    }

    public AccountCredential findById(PrincipalType principalType, long id) {
        AccountRow row = switch (principalType) {
            case USER -> applicantAccountMapper.findById(id);
            case ENTERPRISE -> enterpriseAccountMapper.findById(id);
            case ADMIN -> adminAccountMapper.findById(id);
        };
        return toCredential(principalType, row);
    }

    public int upgradeLegacyPassword(AccountCredential credential, String bcryptHash) {
        return switch (credential.principalType()) {
            case USER -> applicantAccountMapper.upgradeLegacyPassword(
                    credential.id(), credential.version(), bcryptHash
            );
            case ENTERPRISE -> enterpriseAccountMapper.upgradeLegacyPassword(
                    credential.id(), credential.version(), bcryptHash
            );
            case ADMIN -> 0;
        };
    }

    private AccountCredential toCredential(PrincipalType principalType, AccountRow row) {
        if (row == null) {
            return null;
        }
        return new AccountCredential(
                row.getId(),
                principalType,
                row.getUsername(),
                row.getPasswordHash(),
                row.getPasswordAlgorithm(),
                row.getStatus(),
                row.getRoleCode(),
                row.getVersion(),
                legacyIdentityMappingMapper.requiresPasswordReset(principalType, row.getId())
        );
    }
}
