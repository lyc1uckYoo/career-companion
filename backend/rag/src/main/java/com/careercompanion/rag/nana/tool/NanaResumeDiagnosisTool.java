package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.ai.application.AiViews;
import com.careercompanion.recruitment.ai.application.CareerAiService;
import com.careercompanion.recruitment.resume.application.ApplicantResumeService;
import com.careercompanion.recruitment.resume.application.ResumeSummaryView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@Profile("identity")
public class NanaResumeDiagnosisTool implements NanaTool {

    private static final Set<String> ALLOWED_ARGUMENTS =
            Set.of("resumeId", "resumeTitle");

    private final ApplicantResumeService resumeService;
    private final CareerAiService careerAiService;
    private final ObjectMapper objectMapper;
    private final NanaResumeSelector resumeSelector;

    @Autowired
    public NanaResumeDiagnosisTool(
            ApplicantResumeService resumeService,
            CareerAiService careerAiService,
            ObjectMapper objectMapper,
            NanaResumeSelector resumeSelector
    ) {
        this.resumeService = resumeService;
        this.careerAiService = careerAiService;
        this.objectMapper = objectMapper;
        this.resumeSelector = resumeSelector;
    }

    NanaResumeDiagnosisTool(
            ApplicantResumeService resumeService,
            CareerAiService careerAiService,
            ObjectMapper objectMapper
    ) {
        this(
                resumeService,
                careerAiService,
                objectMapper,
                new NanaResumeSelector(resumeService)
        );
    }

    @Override
    public String name() {
        return "resume_diagnosis";
    }

    @Override
    public boolean availableTo(AuthenticatedPrincipal principal) {
        return principal != null
                && principal.principalType() == PrincipalType.USER;
    }

    @Override
    public String plannerInstruction() {
        return """
                用途：读取当前求职者本人已保存的真实简历并生成专业诊断。
                参数：resumeId:long，resumeTitle:string，二者均可省略。
                - 用户说“诊断我的简历/默认简历”时直接调用且不传参数，
                  工具会自动选择默认简历；不得要求用户提供内部 ID。
                - 用户明确说出简历名称时传 resumeTitle。
                - 只有用户明确给出 resumeId 时才传 resumeId。
                - 仅讨论通用简历写法、不要求读取本人简历时选择 CHAT。
                """;
    }

    @Override
    public String inputSchema() {
        return """
                {
                  "type":"object",
                  "additionalProperties":false,
                  "properties":{
                    "resumeId":{"type":"integer","minimum":1},
                    "resumeTitle":{"type":"string"}
                  }
                }
                """;
    }

    @Override
    public String callSummary() {
        return "正在读取并诊断你的简历";
    }

    @Override
    public NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call
    ) {
        if (principal == null
                || principal.principalType() != PrincipalType.USER) {
            return NanaToolResult.error(
                    name(),
                    "简历诊断只对求职者账号开放",
                    call.traceNodeId(),
                    "NANA_RESUME_USER_REQUIRED"
            );
        }
        try {
            JsonNode arguments = objectMapper.readTree(
                    call.argumentsJson()
            );
            validate(arguments);
            NanaResumeSelector.Selection selection =
                    resumeSelector.select(
                    principal.principalId(),
                    arguments
            );
            if (selection.required()) {
                return NanaToolResult.success(
                        name(),
                        selection.options().isEmpty()
                                ? "你还没有可诊断的简历"
                                : "检测到多份简历，请先选择要诊断的一份",
                        new ResumeDiagnosisData(
                                null,
                                null,
                                null,
                                true,
                                selection.options().stream()
                                        .map(this::choice)
                                        .toList()
                        ),
                        call.traceNodeId()
                );
            }
            ResumeSummaryView resume = selection.resume();
            AiViews.Diagnosis diagnosis =
                    careerAiService.diagnoseNow(
                            principal.principalId(),
                            resume.id()
                    );
            return NanaToolResult.success(
                    name(),
                    "已完成「%s」的简历诊断".formatted(resume.title()),
                    new ResumeDiagnosisData(
                            resume.id(),
                            resume.title(),
                            diagnosis.markdown(),
                            false,
                            List.of()
                    ),
                    call.traceNodeId()
            );
        }
        catch (JsonProcessingException | RuntimeException exception) {
            return NanaToolResult.error(
                    name(),
                    "这次简历诊断没有顺利完成，请稍后重试",
                    call.traceNodeId(),
                    "NANA_RESUME_DIAGNOSIS_FAILED"
            );
        }
    }

    @Override
    public String resultAnalysis(NanaToolResult result) {
        if (!(result.data() instanceof ResumeDiagnosisData data)) {
            return result.summary();
        }
        if (data.selectionRequired()) {
            return data.options().isEmpty()
                    ? "当前账号还没有可读取的简历，我会引导你先创建并完善一份简历"
                    : "当前账号有多份简历且没有唯一默认项，我会列出可选简历，避免诊断错误版本";
        }
        return "已读取「%s」并完成结构化诊断，我会保留完整报告，"
                .formatted(data.resumeTitle())
                + "再提炼最值得优先修改的问题";
    }

    @Override
    public String modelInstruction() {
        return """
                data.markdown 是基于用户本人简历生成的完整诊断报告，可以总结和引用，
                但不得补造简历中没有的经历、学历或技能。selectionRequired=true 时
                只引导用户选择或创建简历，不得声称已经完成诊断。
                """;
    }

    @Override
    public String directAnswer(NanaToolResult result) {
        if (!(result.data() instanceof ResumeDiagnosisData data)) {
            return null;
        }
        if (data.selectionRequired()) {
            return data.options().isEmpty()
                    ? "你还没有可诊断的简历。可以点击下方推荐，先创建并完善一份简历。"
                    : "我找到了多份可用简历。请点击下方对应的简历，我会继续完成诊断。";
        }
        return "「%s」的完整诊断报告已经生成。建议先处理报告中优先级最高的两到三项，再查看修改后的整体呈现。"
                .formatted(data.resumeTitle());
    }

    @Override
    public List<NanaToolSuggestion> openingSuggestions(
            AuthenticatedPrincipal principal
    ) {
        if (principal.principalType() != PrincipalType.USER) {
            return List.of();
        }
        return List.of(
                NanaToolSuggestion.prompt(
                        "diagnose-resume",
                        "诊断我的简历",
                        "读取默认简历并给出可执行的优化建议",
                        "请诊断我的默认简历"
                ),
                NanaToolSuggestion.route(
                        "open-resumes",
                        "管理我的简历",
                        "在左侧查看、编辑或新建简历",
                        "/app/resumes"
                )
        );
    }

    @Override
    public List<NanaToolSuggestion> suggestions(
            AuthenticatedPrincipal principal,
            NanaToolResult result
    ) {
        if (!(result.data() instanceof ResumeDiagnosisData data)) {
            return List.of(
                    NanaToolSuggestion.prompt(
                            "retry-resume-diagnosis",
                            "重新诊断",
                            "再次尝试读取默认简历",
                            "请重新诊断我的默认简历"
                    ),
                    NanaToolSuggestion.route(
                            "open-resumes",
                            "管理我的简历",
                            "检查简历内容和默认状态",
                            "/app/resumes"
                    )
            );
        }
        if (data.selectionRequired()) {
            if (data.options().isEmpty()) {
                return List.of(NanaToolSuggestion.route(
                        "create-resume",
                        "新建一份简历",
                        "先在左侧完善基础信息、经历和技能",
                        "/app/resumes/new"
                ));
            }
            return data.options().stream()
                    .limit(3)
                    .map(option -> NanaToolSuggestion.prompt(
                            "diagnose-resume-" + option.resumeId(),
                            "诊断「" + option.title() + "」",
                            option.defaultResume()
                                    ? "当前默认简历"
                                    : "选择这份简历继续诊断",
                            "请诊断我的「" + option.title() + "」简历"
                    ))
                    .toList();
        }
        String resumeId = String.valueOf(data.resumeId());
        return List.of(
                NanaToolSuggestion.route(
                        "edit-diagnosed-resume",
                        "按建议修改简历",
                        "在左侧打开刚刚诊断的简历",
                        "/app/resumes/" + resumeId + "/edit"
                ),
                NanaToolSuggestion.prompt(
                        "find-jobs-from-resume",
                        "根据诊断找岗位",
                        "把简历优势转成真实岗位筛选条件",
                        "根据刚才的简历诊断，帮我查找匹配的真实在招岗位"
                ),
                NanaToolSuggestion.route(
                        "preview-diagnosed-resume",
                        "查看简历预览",
                        "在左侧查看最终呈现效果",
                        "/app/resumes/" + resumeId + "/preview"
                )
        );
    }

    private void validate(JsonNode arguments) {
        if (arguments == null || !arguments.isObject()) {
            throw new IllegalArgumentException("arguments");
        }
        arguments.fieldNames().forEachRemaining(field -> {
            if (!ALLOWED_ARGUMENTS.contains(field)) {
                throw new IllegalArgumentException(field);
            }
        });
    }

    private ResumeChoice choice(NanaResumeSelector.Choice choice) {
        return new ResumeChoice(
                choice.resumeId(),
                choice.title(),
                choice.defaultResume(),
                choice.completeness()
        );
    }

    public record ResumeChoice(
            long resumeId,
            String title,
            boolean defaultResume,
            int completeness
    ) {
    }

    public record ResumeDiagnosisData(
            Long resumeId,
            String resumeTitle,
            String markdown,
            boolean selectionRequired,
            List<ResumeChoice> options
    ) {
        public ResumeDiagnosisData {
            options = options == null ? List.of() : List.copyOf(options);
        }
    }
}
