package com.careercompanion.recruitment.account.admin.application;

import com.careercompanion.framework.web.ApiException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminAccountQueriesTest {

    @Test
    void userFiltersAreNormalizedAndPagedDeterministically() {
        AdminAccountQueries.User query =
                AdminAccountQueries.User.parse(2, 20, " active ", " applicant ");

        assertThat(query.status()).isEqualTo("ACTIVE");
        assertThat(query.keyword()).isEqualTo("applicant");
        assertThat(query.offset()).isEqualTo(20);
    }

    @Test
    void logDateRangeRejectsMoreThanNinetyThreeDays() {
        assertThatThrownBy(() -> AdminAccountQueries.Logs.parse(
                1,
                20,
                null,
                null,
                null,
                null,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 4, 5)
        )).isInstanceOfSatisfying(ApiException.class, exception ->
                assertThat(exception.code()).isEqualTo("ACCOUNT_VALIDATION_FAILED"));
    }
}
