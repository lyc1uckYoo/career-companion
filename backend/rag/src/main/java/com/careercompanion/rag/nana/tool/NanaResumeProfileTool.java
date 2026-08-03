package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.resume.application.ApplicantResumeService;
import com.careercompanion.recruitment.resume.application.ResumeDetailView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Profile("identity")
public class NanaResumeProfileTool implements NanaTool {

    private final ApplicantResumeService resumeService;
    private final NanaResumeSelector resumeSelector;
    private final ObjectMapper objectMapper;

    public NanaResumeProfileTool(
            ApplicantResumeService resumeService,
            NanaResumeSelector resumeSelector,
            ObjectMapper objectMapper
    ) {
        this.resumeService = resumeService;
        this.resumeSelector = resumeSelector;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "resume_profile";
    }

    @Override
    public boolean availableTo(AuthenticatedPrincipal principal) {
        return principal != null
                && principal.principalType() == PrincipalType.USER;
    }

    @Override
    public String plannerInstruction() {
        return """
                用途：在求职者要求“直接推荐岗位”“按我的情况找岗位”而当前会话
                缺少可用岗位方向或技能时，读取本人默认或指定简历，形成只读求职画像。
                参数：resumeId:integer、resumeTitle:string，均可省略。
                - 明确要求直接智能推荐时，应先调用本工具利用已有简历，不得机械地
                  逐项追问城市、学历、经验和薪资；
                - 用户已说城市不限/所有城市都可以时，不能再次追问城市；
                - 工具返回画像后，继续选择合适的岗位查询能力，以 targetPosition
                  作为方向、skills 作为偏好技能；用户明确取消的条件不得重新加入；
                - 只有无法唯一选择简历或没有简历时才需要用户补充。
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
                    "resumeTitle":{"type":"string","minLength":1,"maxLength":128}
                  }
                }
                """;
    }

    @Override
    public String callSummary() {
        return "正在读取你的求职画像";
    }

    @Override
    public String modelInstruction() {
        return """
                这是当前用户本人简历提取的受控求职画像，不含联系方式。
                selectionRequired=false 时，应继续调用岗位查询能力：
                targetPosition 作为岗位方向；将画像 skills 与用户在当前会话中
                明确说过的技能合并为 preferredSkills，
                但用户当前会话明确给出的技能必须优先。education、experience、
                employmentTypes、city、salary 只能作为回答背景，除非用户本人在
                会话中明确要求筛选，否则严禁传给岗位查询。不要把画像技能改成
                缺一不可的 requiredSkills。用户已明确“所有城市都行”时不要传 city。
                selectionRequired=true 时不得猜测简历，只引导选择或创建。
                """;
    }

    @Override
    public NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call
    ) {
        if (!availableTo(principal)) {
            return NanaToolResult.error(
                    name(),
                    "求职画像只对求职者账号开放",
                    call.traceNodeId(),
                    "NANA_RESUME_USER_REQUIRED"
            );
        }
        try {
            JsonNode arguments =
                    objectMapper.readTree(call.argumentsJson());
            NanaResumeSelector.Selection selection =
                    resumeSelector.select(
                            principal.principalId(),
                            arguments
                    );
            if (selection.required()) {
                return NanaToolResult.success(
                        name(),
                        selection.options().isEmpty()
                                ? "你还没有可用于推荐岗位的简历"
                                : "检测到多份简历，请先选择用于推荐的一份",
                        new ResumeProfileData(
                                null,
                                null,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                true,
                                selection.options()
                        ),
                        call.traceNodeId()
                );
            }
            ResumeDetailView resume = resumeService.get(
                    principal.principalId(),
                    selection.resume().id()
            );
            return NanaToolResult.success(
                    name(),
                    "已从「%s」提取求职画像".formatted(
                            resume.title()
                    ),
                    new ResumeProfileData(
                            resume.id(),
                            resume.title(),
                            resume.targetPosition(),
                            resume.skills().stream()
                                    .map(item -> item.name())
                                    .toList(),
                            resume.education().stream()
                                    .map(item -> new Education(
                                            item.degree(),
                                            item.majorName()
                                    ))
                                    .toList(),
                            resume.experience().stream()
                                    .map(item -> new Experience(
                                            item.position(),
                                            item.employmentType().name(),
                                            item.current()
                                    ))
                                    .toList(),
                            false,
                            List.of()
                    ),
                    call.traceNodeId()
            );
        }
        catch (JsonProcessingException | RuntimeException exception) {
            return NanaToolResult.error(
                    name(),
                    "这次没有成功读取求职画像，请稍后重试",
                    call.traceNodeId(),
                    "NANA_RESUME_PROFILE_FAILED"
            );
        }
    }

    @Override
    public List<NanaToolSuggestion> suggestions(
            AuthenticatedPrincipal principal,
            NanaToolResult result
    ) {
        if (!(result.data() instanceof ResumeProfileData data)
                || !data.selectionRequired()) {
            return List.of();
        }
        if (data.options().isEmpty()) {
            return List.of(NanaToolSuggestion.route(
                    "create-resume-for-jobs",
                    "新建一份简历",
                    "先完善岗位方向和技能",
                    "/app/resumes/new"
            ));
        }
        return data.options().stream()
                .limit(3)
                .map(choice -> NanaToolSuggestion.prompt(
                        "recommend-from-resume-" + choice.resumeId(),
                        "按「" + choice.title() + "」推荐",
                        choice.defaultResume()
                                ? "使用当前默认简历"
                                : "使用这份简历形成求职画像",
                        "请根据我的「" + choice.title()
                                + "」简历直接推荐岗位，城市不限"
                ))
                .toList();
    }

    public record ResumeProfileData(
            Long resumeId,
            String resumeTitle,
            String targetPosition,
            List<String> skills,
            List<Education> education,
            List<Experience> experience,
            boolean selectionRequired,
            List<NanaResumeSelector.Choice> options
    ) {
        public ResumeProfileData {
            skills = skills == null ? List.of() : List.copyOf(skills);
            education = education == null
                    ? List.of()
                    : List.copyOf(education);
            experience = experience == null
                    ? List.of()
                    : List.copyOf(experience);
            options = options == null
                    ? List.of()
                    : List.copyOf(options);
        }
    }

    public record Education(
            String degree,
            String major
    ) {
    }

    public record Experience(
            String position,
            String employmentType,
            boolean current
    ) {
    }
}
