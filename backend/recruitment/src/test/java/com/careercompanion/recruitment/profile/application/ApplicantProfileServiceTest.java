package com.careercompanion.recruitment.profile.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.profile.domain.EducationLevel;
import com.careercompanion.recruitment.profile.domain.Gender;
import com.careercompanion.recruitment.profile.persistence.ApplicantProfileMapper;
import com.careercompanion.recruitment.profile.persistence.ApplicantProfileRow;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicantProfileServiceTest {

    private static final long APPLICANT_ID = 1001L;

    private final ApplicantProfileMapper mapper = mock(ApplicantProfileMapper.class);
    private final ApplicantProfileService service = new ApplicantProfileService(mapper);

    @Test
    void returnsVirtualDefaultsWhenProfileDoesNotExist() {
        when(mapper.findByApplicantId(APPLICANT_ID)).thenReturn(accountWithoutProfile());

        ApplicantProfileView view = service.get(APPLICANT_ID);

        assertThat(view.principalId()).isEqualTo(APPLICANT_ID);
        assertThat(view.gender()).isEqualTo(Gender.UNSPECIFIED);
        assertThat(view.version()).isZero();
        assertThat(view.createdAt()).isNull();
        assertThat(view.updatedAt()).isNull();
    }

    @Test
    void createsFirstProfileAtVersionOneAndNormalizesInput() {
        ApplicantProfileRow created = profile(1L, "新名称", null, null);
        when(mapper.findByApplicantId(APPLICANT_ID))
                .thenReturn(accountWithoutProfile(), created);
        when(mapper.updateAccountFields(
                APPLICANT_ID,
                "新名称",
                null,
                "+8613800000001",
                "person@example.test"
        )).thenReturn(1);

        ApplicantProfileView view = service.update(
                APPLICANT_ID,
                command(0, "  新名称  ", " ", "+8613800000001", " PERSON@EXAMPLE.TEST ")
        );

        assertThat(view.version()).isEqualTo(1);
        verify(mapper).insertProfile(
                APPLICANT_ID,
                Gender.FEMALE,
                null,
                "计算机",
                EducationLevel.BACHELOR,
                2026
        );
    }

    @Test
    void rejectsStaleVersionBeforeChangingAccount() {
        when(mapper.findByApplicantId(APPLICANT_ID))
                .thenReturn(profile(2L, "当前名称", null, null));

        assertThatThrownBy(() -> service.update(
                APPLICANT_ID,
                command(1, "过期名称", null, null, null)
        ))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo("PROFILE_VERSION_CONFLICT"));

        verify(mapper, never()).updateAccountFields(
                APPLICANT_ID, "过期名称", null, null, null
        );
    }

    @Test
    void reportsOptimisticConflictWhenConditionalUpdateLosesRace() {
        when(mapper.findByApplicantId(APPLICANT_ID))
                .thenReturn(profile(2L, "当前名称", null, null));
        when(mapper.updateAccountFields(
                APPLICANT_ID, "新名称", null, null, null
        )).thenReturn(1);
        when(mapper.updateProfile(
                APPLICANT_ID,
                2L,
                Gender.FEMALE,
                null,
                "计算机",
                EducationLevel.BACHELOR,
                2026
        )).thenReturn(0);

        assertThatThrownBy(() -> service.update(
                APPLICANT_ID,
                command(2, "新名称", null, null, null)
        ))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo("PROFILE_VERSION_CONFLICT"));
    }

    @Test
    void translatesKnownUniqueConstraintsToStableErrors() {
        when(mapper.findByApplicantId(APPLICANT_ID))
                .thenReturn(profile(1L, "当前名称", null, null));
        when(mapper.updateAccountFields(
                APPLICANT_ID, "新名称", null, "+8613800000001", null
        )).thenThrow(new DuplicateKeyException(
                "Duplicate entry for key 'uk_applicant_phone'"
        ));

        assertThatThrownBy(() -> service.update(
                APPLICANT_ID,
                command(1, "新名称", null, "+8613800000001", null)
        ))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo("PROFILE_PHONE_CONFLICT"));
    }

    private ApplicantProfileCommand command(
            long version,
            String displayName,
            String avatarUrl,
            String phone,
            String email
    ) {
        return new ApplicantProfileCommand(
                displayName,
                avatarUrl,
                phone,
                email,
                Gender.FEMALE,
                " ",
                "计算机",
                EducationLevel.BACHELOR,
                2026,
                version
        );
    }

    private ApplicantProfileRow accountWithoutProfile() {
        return new ApplicantProfileRow(
                APPLICANT_ID,
                "applicant",
                "求职者",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    private ApplicantProfileRow profile(
            Long version,
            String displayName,
            String phone,
            String email
    ) {
        LocalDateTime now = LocalDateTime.of(2026, 7, 27, 12, 0);
        return new ApplicantProfileRow(
                APPLICANT_ID,
                "applicant",
                displayName,
                null,
                phone,
                email,
                APPLICANT_ID,
                Gender.FEMALE,
                null,
                "计算机",
                EducationLevel.BACHELOR,
                2026,
                version,
                now,
                now
        );
    }
}
