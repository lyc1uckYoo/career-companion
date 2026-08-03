package com.careercompanion.recruitment.ai.application;

import com.careercompanion.recruitment.resume.application.ApplicantResumeService;
import com.careercompanion.recruitment.resume.application.ResumeDetailView;
import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiConcurrencyControlTest {

    @Test
    void boundedExecutorRejectsWorkAboveConfiguredCapacity() throws Exception {
        ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor)
                new AiAsyncConfiguration().careerAiExecutor(1, 1, 0);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            executor.execute(() -> {
                started.countDown();
                await(release);
            });
            assertThat(started.await(2, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> executor.execute(() -> {
            })).isInstanceOf(RejectedExecutionException.class);
        }
        finally {
            release.countDown();
            executor.shutdown();
        }
    }

    @Test
    void careerAiMapsExecutorRejectionToBusyResponse() {
        ApplicantResumeService resumeService =
                mock(ApplicantResumeService.class);
        AiConfigService configService = mock(AiConfigService.class);
        Executor rejectingExecutor = task -> {
            throw new RejectedExecutionException("capacity full");
        };
        when(resumeService.get(7L, 9L)).thenReturn(resume());
        when(configService.currentConfig()).thenReturn(null);
        CareerAiService service = new CareerAiService(
                resumeService,
                configService,
                new ObjectMapper(),
                rejectingExecutor
        );

        assertThatThrownBy(() -> service.diagnose(7L, 9L))
                .isInstanceOf(AiException.class)
                .satisfies(exception -> assertThat(
                        ((AiException) exception).code())
                        .isEqualTo("AI_REQUEST_BUSY"));
    }

    private ResumeDetailView resume() {
        LocalDateTime now = LocalDateTime.now();
        return new ResumeDetailView(
                9L,
                "Backend resume",
                "",
                ResumeStatus.ACTIVE,
                true,
                ResumeTemplateCode.BASIC_01,
                "Tester",
                "",
                "",
                "Backend engineer",
                "",
                80,
                1L,
                now,
                now,
                List.of(),
                List.of(),
                List.of()
        );
    }

    private void await(CountDownLatch latch) {
        try {
            latch.await();
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
