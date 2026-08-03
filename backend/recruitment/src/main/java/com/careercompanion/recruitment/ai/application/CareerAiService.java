package com.careercompanion.recruitment.ai.application;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.recruitment.resume.application.ApplicantResumeService;
import com.careercompanion.recruitment.resume.application.ResumeDetailView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;

@Service
@Profile("identity")
public class CareerAiService {

    private static final String DIAGNOSIS_PROMPT = """
            你是一名资深互联网招聘专家，请根据候选人简历画像进行专业诊断。
            使用中文和 Markdown 输出，从用人方视角给出真实、可执行的建议。
            内容依次包含：综合评分、简历亮点、存在的问题、修改建议。
            不要输出 Markdown 代码块外壳。

            候选人简历画像：
            %s
            """;

    private final ApplicantResumeService resumeService;
    private final AiConfigService configService;
    private final ObjectMapper objectMapper;
    private final Executor executor;

    public CareerAiService(
            ApplicantResumeService resumeService,
            AiConfigService configService,
            ObjectMapper objectMapper,
            @Qualifier("careerAiExecutor") Executor executor
    ) {
        this.resumeService = resumeService;
        this.configService = configService;
        this.objectMapper = objectMapper;
        this.executor = executor;
    }

    public CompletableFuture<AiViews.Diagnosis> diagnose(
            long applicantId,
            long resumeId
    ) {
        return submit(() -> diagnoseNow(applicantId, resumeId));
    }

    public AiViews.Diagnosis diagnoseNow(
            long applicantId,
            long resumeId
    ) {
        ResumeDetailView resume = resumeService.get(applicantId, resumeId);
        AiCallConfig config = configService.currentConfig();
        String profile = profileJson(resume);
        return new AiViews.Diagnosis(
                configService.generate(
                        config,
                        DIAGNOSIS_PROMPT.formatted(profile)
                )
        );
    }

    private <T> CompletableFuture<T> submit(Supplier<T> task) {
        try {
            return CompletableFuture.supplyAsync(task, executor);
        }
        catch (RejectedExecutionException exception) {
            throw AiException.busy();
        }
    }

    private String profileJson(ResumeDetailView resume) {
        ResumeProfile profile = new ResumeProfile(
                trim(resume.name()),
                trim(resume.targetPosition()),
                resume.education().stream().map(item ->
                        "%s %s %s（%s 至 %s）".formatted(
                                trim(item.schoolName()),
                                trim(item.majorName()),
                                trim(item.degree()),
                                item.startMonth(),
                                item.current() ? "至今" : item.endMonth()
                        )
                ).toList(),
                resume.experience().stream().map(item ->
                        "%s / %s（%s 至 %s）：%s".formatted(
                                trim(item.companyName()),
                                trim(item.position()),
                                item.startMonth(),
                                item.current() ? "至今" : item.endMonth(),
                                trim(item.description())
                        )
                ).toList(),
                resume.skills().stream().map(item -> trim(item.name()))
                        .filter(item -> !item.isBlank())
                        .toList()
        );
        try {
            return objectMapper.writeValueAsString(profile);
        }
        catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize resume profile", exception);
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private record ResumeProfile(
            String name,
            String targetPosition,
            List<String> education,
            List<String> experience,
            List<String> skills
    ) {
    }
}
