package com.careercompanion.rag.nana.tool;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@Profile("identity")
public class NanaSkillCatalog {

    private final List<Skill> skills = List.of(new Skill(
            "knowledge-research",
            "知识库研究",
            "需要查询已入库文档、手册、规范、项目资料或返回引用时加载",
            Set.of("knowledge_search"),
            """
            该 Skill 只允许只读 knowledge_search；必须保留 citations 中的编号、
            文档名和 sourceUrl，不得把模型常识伪装成知识库事实。
            """
    ));

    public List<Skill> metadata() {
        return skills;
    }

    public List<Skill> loadForTools(Set<String> toolNames) {
        return skills.stream()
                .filter(skill -> skill.toolNames().stream()
                        .anyMatch(toolNames::contains))
                .toList();
    }

    public record Skill(
            String id,
            String name,
            String description,
            Set<String> toolNames,
            String instructions
    ) {
        public Skill {
            toolNames = Set.copyOf(toolNames);
        }
    }
}
