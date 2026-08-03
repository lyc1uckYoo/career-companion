package com.careercompanion.recruitment.community.application;

import com.careercompanion.recruitment.community.persistence.CommunityMapper;
import com.careercompanion.recruitment.community.web.CommunityRequests;
import com.careercompanion.recruitment.notification.application.NotificationWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommunityCacheServiceTest {
    private final CommunityMapper mapper = mock(CommunityMapper.class);
    private final NotificationWriter notifications = mock(NotificationWriter.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final CommunityService service;

    CommunityCacheServiceTest() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("cc:community:public-version")).thenReturn("0");
        service = new CommunityService(
                mapper, notifications, redis, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    void readsProcessCacheBeforeRedisAndMySql() {
        var stats = new CommunityViews.Stats(8, 21, 5);
        when(mapper.stats()).thenReturn(stats);

        assertThat(service.stats()).isEqualTo(stats);
        assertThat(service.stats()).isEqualTo(stats);

        verify(mapper, times(1)).stats();
        verify(values, times(1)).get("cc:community:public:0:stats");
    }

    @Test
    void writeInvalidatesProcessCacheEvenWhenRedisVersionDoesNotChange() {
        when(mapper.stats())
                .thenReturn(new CommunityViews.Stats(8, 21, 5))
                .thenReturn(new CommunityViews.Stats(9, 21, 6));
        doAnswer(invocation -> {
            CommunityMapper.PostWrite row = invocation.getArgument(0);
            row.setId(99L);
            return 1;
        }).when(mapper).insertPost(any());

        assertThat(service.stats().postCount()).isEqualTo(8);
        service.createPost(7, new CommunityRequests.WritePost(
                1, "New post", null, null, "Content", "PUBLISHED"));
        assertThat(service.stats().postCount()).isEqualTo(9);

        verify(mapper, times(2)).stats();
        verify(values).increment("cc:community:public-version");
    }
}
