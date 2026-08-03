package com.careercompanion.recruitment.dashboard.application;

import com.careercompanion.recruitment.dashboard.persistence.DashboardMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardServiceTest {

    @Test
    void enterpriseDashboardFallsBackToMysqlWhenRedisIsUnavailable() {
        DashboardMapper mapper = mock(DashboardMapper.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("cc:enterprise-dashboard:25001"))
                .thenThrow(new DataAccessResourceFailureException("offline"));
        when(mapper.findCompanyId(2001L)).thenReturn(25001L);
        when(mapper.countJobs(eq(25001L), any()))
                .thenReturn(new DashboardMapper.JobCounts(2L, 4L));
        when(mapper.countApplications(25001L))
                .thenReturn(new DashboardMapper.ApplicationCounts(10L, 3L, 7L));
        when(mapper.countInterviews(eq(25001L), any(), any()))
                .thenReturn(new DashboardMapper.InterviewCounts(5L, 4L, 2L));
        when(mapper.countOffers(25001L))
                .thenReturn(new DashboardMapper.OfferCounts(4L, 1L));

        DashboardViews.Enterprise result =
                new DashboardService(mapper, redis, new ObjectMapper())
                        .enterprise(2001L);

        assertThat(result.activeJobs()).isEqualTo(2L);
        assertThat(result.publishRate()).isEqualByComparingTo("0.5000");
        assertThat(result.applicationProcessRate()).isEqualByComparingTo("0.7000");
        assertThat(result.interviewCompletionRate()).isEqualByComparingTo("0.8000");
        assertThat(result.offerRate()).isEqualByComparingTo("0.2500");
    }
}
