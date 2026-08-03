package com.careercompanion.rag.nana.tool;

import java.util.List;
import java.util.Set;

public record NanaToolScope(
        String scopeId,
        Set<String> allowedToolNames,
        List<String> loadedSkills,
        List<String> skillInstructions,
        String reason
) {
    public NanaToolScope {
        allowedToolNames = Set.copyOf(allowedToolNames);
        loadedSkills = List.copyOf(loadedSkills);
        skillInstructions = List.copyOf(skillInstructions);
        reason = reason == null ? "" : reason;
    }

    public boolean allows(String toolName) {
        return allowedToolNames.contains(toolName);
    }

    public String contextSummary() {
        StringBuilder summary = new StringBuilder()
                .append("本轮动态 Tool Scope：")
                .append(allowedToolNames)
                .append("\n选择依据：")
                .append(reason);
        if (!loadedSkills.isEmpty()) {
            summary.append("\n已渐进加载 Skill：")
                    .append(loadedSkills);
        }
        for (String instruction : skillInstructions) {
            summary.append("\nSkill Policy：")
                    .append(instruction);
        }
        summary.append("\n不得调用 Scope 以外的工具。");
        return summary.toString();
    }
}
