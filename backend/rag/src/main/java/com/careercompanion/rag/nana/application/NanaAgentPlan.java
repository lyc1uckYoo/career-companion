package com.careercompanion.rag.nana.application;

import java.util.List;

public record NanaAgentPlan(
        String goal,
        List<Constraint> constraints,
        List<Step> steps,
        PlannerSource plannerSource,
        String plannerFallbackReason
) {

    public NanaAgentPlan(
            String goal,
            List<Constraint> constraints,
            List<Step> steps
    ) {
        this(goal, constraints, steps, PlannerSource.NATIVE, null);
    }

    public NanaAgentPlan {
        goal = normalize(goal, "完成当前用户请求");
        constraints = constraints == null
                ? List.of()
                : List.copyOf(constraints);
        steps = steps == null || steps.isEmpty()
                ? List.of(new Step(
                        "respond",
                        "根据当前信息回答用户",
                        Action.RESPOND,
                        null,
                        "给出与用户目标一致且不补造事实的回答"
                ))
                : List.copyOf(steps);
        plannerSource = plannerSource == null
                ? PlannerSource.NATIVE
                : plannerSource;
        plannerFallbackReason =
                plannerSource == PlannerSource.FALLBACK
                        ? normalize(
                                plannerFallbackReason,
                                "UNKNOWN"
                        )
                        : null;
    }

    public NanaAgentPlan asFallback(String reason) {
        return new NanaAgentPlan(
                goal,
                constraints,
                steps,
                PlannerSource.FALLBACK,
                reason
        );
    }

    public NanaAgentPlan asPolicyRepaired() {
        return new NanaAgentPlan(
                goal,
                constraints,
                steps,
                PlannerSource.POLICY_REPAIRED,
                null
        );
    }

    public String contextSummary() {
        StringBuilder result = new StringBuilder(
                "当前持久化执行计划：\n目标："
        ).append(goal);
        if (!constraints.isEmpty()) {
            result.append("\n已确认约束：");
            for (Constraint constraint : constraints) {
                result.append("\n- ")
                        .append(constraint.name())
                        .append("=")
                        .append(constraint.value())
                        .append("（")
                        .append(constraint.source())
                        .append("/")
                        .append(constraint.strength())
                        .append("/")
                        .append(constraint.operation())
                        .append("）");
            }
        }
        result.append("\n计划步骤：");
        for (int index = 0; index < steps.size(); index++) {
            Step step = steps.get(index);
            result.append("\n")
                    .append(index + 1)
                    .append(". ")
                    .append(step.title())
                    .append(" [")
                    .append(step.action());
            if (step.toolName() != null) {
                result.append(":").append(step.toolName());
            }
            result.append("]");
        }
        result.append("""

                必须保留用户已明确给出的约束；“不限、都行、无需”等表示取消对应限制。
                不得为了可选字段重复提问。优先执行计划中下一个尚未完成的步骤；
                工具失败时基于返回错误调整动作，不得原样重复相同调用。
                """);
        return result.toString();
    }

    private static String normalize(
            String value,
            String fallback
    ) {
        return value == null || value.isBlank()
                ? fallback
                : value.trim();
    }

    public record Constraint(
            String name,
            String value,
            String source,
            String strength,
            String operation
    ) {
        public Constraint(
                String name,
                String value,
                String source
        ) {
            this(name, value, source, "HARD", "SET");
        }

        public Constraint {
            name = normalize(name, "约束");
            value = normalize(value, "未说明");
            source = normalize(source, "用户当前会话");
            strength = normalize(strength, "HARD");
            operation = normalize(operation, "SET");
        }
    }

    public record Step(
            String stepKey,
            String title,
            Action action,
            String toolName,
            String successCriteria
    ) {
        public Step {
            stepKey = normalize(stepKey, "step");
            title = normalize(title, "处理当前请求");
            action = action == null ? Action.RESPOND : action;
            toolName = toolName == null || toolName.isBlank()
                    ? null
                    : toolName.trim();
            successCriteria = normalize(
                    successCriteria,
                    "完成本步骤且不补造事实"
            );
        }
    }

    public enum Action {
        DECIDE,
        TOOL,
        CLARIFY,
        RESPOND
    }

    public enum PlannerSource {
        NATIVE,
        POLICY_REPAIRED,
        FALLBACK
    }
}
