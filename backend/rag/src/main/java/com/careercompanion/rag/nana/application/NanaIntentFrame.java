package com.careercompanion.rag.nana.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public record NanaIntentFrame(
        Intent intent,
        double confidence,
        boolean ambiguous,
        String normalizedGoal,
        List<Slot> slots
) {

    public NanaIntentFrame {
        intent = intent == null ? Intent.GENERAL_CHAT : intent;
        confidence = Math.max(0D, Math.min(1D, confidence));
        normalizedGoal = normalizedGoal == null
                || normalizedGoal.isBlank()
                ? "理解并完成当前用户请求"
                : normalizedGoal.trim();
        slots = slots == null ? List.of() : List.copyOf(slots);
    }

    public List<NanaAgentPlan.Constraint> planConstraints() {
        return slots.stream()
                .filter(slot -> slot.operation() != Operation.KEEP
                        || !slot.values().isEmpty())
                .map(slot -> new NanaAgentPlan.Constraint(
                        slot.key(),
                        slot.operation() == Operation.CLEAR
                                ? "不限"
                                : String.join("、", slot.values()),
                        slot.source().displayName(),
                        slot.strength().name(),
                        slot.operation().name()
                ))
                .toList();
    }

    public Map<String, Slot> effectiveSlots() {
        Map<String, Slot> result = new LinkedHashMap<>();
        for (Slot slot : slots) {
            result.put(slot.key().toLowerCase(Locale.ROOT), slot);
        }
        return Map.copyOf(result);
    }

    public Slot slot(String key) {
        if (key == null) {
            return null;
        }
        return effectiveSlots().get(key.toLowerCase(Locale.ROOT));
    }

    public String contextSummary() {
        StringBuilder result = new StringBuilder("""
                当前轮已经过结构化对话理解。以下状态是工具决策与参数生成的唯一\
                约束来源；不得从简历或常识把未列出的字段升级为筛选条件。
                意图：%s
                规范化目标：%s
                置信度：%.2f
                是否存在真实歧义：%s
                状态更新：
                """.formatted(
                intent.name(),
                normalizedGoal,
                confidence,
                ambiguous
        ));
        if (slots.isEmpty()) {
            result.append("- 无明确槽位更新\n");
        }
        for (Slot slot : slots) {
            result.append("- ")
                    .append(slot.key())
                    .append(" ")
                    .append(slot.operation())
                    .append(" ")
                    .append(slot.values())
                    .append(" [")
                    .append(slot.source())
                    .append("/")
                    .append(slot.strength())
                    .append("] 证据：")
                    .append(slot.evidence())
                    .append("\n");
        }
        result.append("""
                规则：USER_EXPLICIT 的 SET/CLEAR 优先级最高；CLEAR 表示不得传入\
                对应工具参数；PROFILE 只能作为偏好或上下文，不能成为学历、经验、\
                薪资、城市、用工类型等硬筛选。可选字段缺失不构成澄清理由。
                """);
        return result.toString();
    }

    public enum Intent {
        JOB_SEARCH,
        RESUME_DIAGNOSIS,
        KNOWLEDGE_QUERY,
        MCP_ACTION,
        GENERAL_CHAT,
        UNKNOWN
    }

    public enum Operation {
        SET,
        CLEAR,
        KEEP
    }

    public enum Source {
        USER_EXPLICIT("用户明确表达"),
        CONVERSATION("会话继承"),
        PROFILE("用户画像"),
        TOOL("工具结果"),
        MODEL_INFERENCE("模型推断");

        private final String displayName;

        Source(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }
    }

    public enum Strength {
        HARD,
        PREFERENCE,
        CONTEXT
    }

    public record Slot(
            String key,
            List<String> values,
            Operation operation,
            Source source,
            Strength strength,
            String evidence
    ) {

        public Slot {
            key = key == null || key.isBlank()
                    ? "unknown"
                    : key.trim();
            values = normalized(values);
            operation = operation == null ? Operation.KEEP : operation;
            source = source == null ? Source.MODEL_INFERENCE : source;
            strength = strength == null ? Strength.CONTEXT : strength;
            evidence = evidence == null ? "" : evidence.trim();
            if (operation == Operation.CLEAR) {
                values = List.of();
                strength = Strength.HARD;
            }
        }

        private static List<String> normalized(List<String> values) {
            if (values == null || values.isEmpty()) {
                return List.of();
            }
            List<String> result = new ArrayList<>();
            for (String value : values) {
                if (value != null
                        && !value.isBlank()
                        && !result.contains(value.trim())) {
                    result.add(value.trim());
                }
            }
            return List.copyOf(result);
        }
    }
}
