package com.careercompanion.rag.nana.tool;

import com.careercompanion.rag.nana.application.NanaIntentFrame;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class NanaToolArgumentPolicy {

    private static final Set<String> EXPLICIT_ONLY = Set.of(
            "city",
            "company",
            "salaryMin",
            "salaryMax",
            "education",
            "employmentTypes",
            "experience"
    );

    private final ObjectMapper objectMapper;

    public NanaToolArgumentPolicy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public NanaToolCall reconcile(
            NanaToolCall call,
            NanaIntentFrame intent
    ) {
        if (call == null || intent == null) {
            return call;
        }
        try {
            JsonNode parsed = objectMapper.readTree(
                    call.argumentsJson() == null
                            ? "{}"
                            : call.argumentsJson()
            );
            if (!(parsed instanceof ObjectNode arguments)) {
                return call;
            }
            if ("job_search".equals(call.toolName())) {
                reconcileJob(arguments, intent);
            }
            else if ("knowledge_search".equals(call.toolName())) {
                reconcileKnowledge(arguments, intent);
            }
            else if (call.toolName().startsWith("mcp_")) {
                reconcileMcp(arguments, intent);
            }
            return new NanaToolCall(
                    call.toolCallId(),
                    call.toolName(),
                    objectMapper.writeValueAsString(arguments),
                    call.traceNodeId(),
                    call.conversationId(),
                    call.decisionSource()
            );
        }
        catch (JsonProcessingException exception) {
            return call;
        }
    }

    private void reconcileJob(
            ObjectNode arguments,
            NanaIntentFrame intent
    ) {
        for (String field : EXPLICIT_ONLY) {
            applyExplicitSlot(arguments, intent, field);
        }
        applyEducationMode(arguments, intent);
        applySkills(arguments, intent);
        applyPosition(arguments, intent);
    }

    private void reconcileKnowledge(
            ObjectNode arguments,
            NanaIntentFrame intent
    ) {
        String grounded = canonicalKnowledgeQuery(
                intent.normalizedGoal()
        );
        if (grounded.isBlank()) {
            JsonNode query = arguments.get("query");
            grounded = query != null && query.isTextual()
                    ? canonicalKnowledgeQuery(query.asText())
                    : "";
        }
        arguments.put("query", grounded);
        arguments.remove("topK");
    }

    private void reconcileMcp(
            ObjectNode arguments,
            NanaIntentFrame intent
    ) {
        if (!explicitCountRequest(intent.normalizedGoal())) {
            arguments.remove("limit");
        }
    }

    private void applyExplicitSlot(
            ObjectNode arguments,
            NanaIntentFrame intent,
            String field
    ) {
        NanaIntentFrame.Slot slot = intent.slot(field);
        boolean authorized = authorizedHardFilter(slot)
                || ("city".equals(field)
                && authorizedPreference(slot));
        if (!authorized) {
            arguments.remove(field);
            return;
        }
        if ("employmentTypes".equals(field)) {
            putArray(arguments, field, slot.values());
            return;
        }
        String value = slot.values().isEmpty()
                ? null
                : slot.values().get(0);
        if (value == null) {
            arguments.remove(field);
        }
        else if ("salaryMin".equals(field)
                || "salaryMax".equals(field)) {
            try {
                arguments.put(field, Integer.parseInt(
                        value.replaceAll("[^0-9]", "")
                ));
            }
            catch (NumberFormatException exception) {
                arguments.remove(field);
            }
        }
        else {
            arguments.put(field, value);
        }
    }

    private void applyEducationMode(
            ObjectNode arguments,
            NanaIntentFrame intent
    ) {
        NanaIntentFrame.Slot education = intent.slot("education");
        if (!authorizedHardFilter(education)) {
            arguments.remove("educationMode");
            return;
        }
        boolean exact = education.evidence().contains("只看")
                || education.evidence().contains("要求为");
        arguments.put(
                "educationMode",
                exact ? "EXACT" : "QUALIFIED"
        );
    }

    private void applySkills(
            ObjectNode arguments,
            NanaIntentFrame intent
    ) {
        NanaIntentFrame.Slot required =
                intent.slot("requiredSkills");
        if (authorizedHardFilter(required)) {
            putArray(arguments, "requiredSkills", required.values());
            arguments.remove("preferredSkills");
            arguments.remove("skills");
            return;
        }
        arguments.remove("requiredSkills");
        NanaIntentFrame.Slot preferred = intent.slot("skills");
        if (preferred == null
                || (preferred.operation()
                != NanaIntentFrame.Operation.SET
                && preferred.operation()
                != NanaIntentFrame.Operation.KEEP)
                || preferred.values().isEmpty()
                || (preferred.source()
                == NanaIntentFrame.Source.MODEL_INFERENCE)) {
            return;
        }
        putArray(arguments, "preferredSkills", preferred.values());
        arguments.remove("skills");
    }

    private void applyPosition(
            ObjectNode arguments,
            NanaIntentFrame intent
    ) {
        String groundedDirection = directionFromGoal(
                intent.normalizedGoal()
        );
        NanaIntentFrame.Slot skills = intent.slot("skills");
        if (!groundedDirection.isBlank()
                && (skills == null
                || !redundantSkillPosition(
                List.of(groundedDirection),
                skills.values()
        ))) {
            arguments.put("keywords", groundedDirection);
            return;
        }
        NanaIntentFrame.Slot position = intent.slot("position");
        if (position != null
                && position.operation()
                == NanaIntentFrame.Operation.CLEAR) {
            arguments.remove("keywords");
            return;
        }
        if (position != null
                && position.operation()
                == NanaIntentFrame.Operation.SET
                && !position.values().isEmpty()
                && explicitOrInherited(position)) {
            String keyword = canonicalDirection(
                    position.values().get(0)
            );
            if (skills != null
                    && skills.operation()
                    == NanaIntentFrame.Operation.SET
                    && redundantSkillPosition(
                    position.values(),
                    skills.values()
            )) {
                arguments.remove("keywords");
                return;
            }
            if (!keyword.isBlank()) {
                arguments.put("keywords", keyword);
            }
            return;
        }
        if (skills != null
                && (skills.operation()
                == NanaIntentFrame.Operation.SET
                || skills.operation()
                == NanaIntentFrame.Operation.KEEP)
                && !skills.values().isEmpty()
                && explicitOrInherited(skills)) {
            // The user supplied technologies, not an inferred job title.
            arguments.remove("keywords");
        }
    }

    private String canonicalKnowledgeQuery(String value) {
        String query = value == null ? "" : value.trim();
        for (String prefix : List.of(
                "根据知识库说明，",
                "根据知识库说明,",
                "根据知识库，",
                "根据知识库,",
                "根据知识库",
                "查询知识库中的",
                "查询知识库里的",
                "查知识库中的",
                "查知识库里的",
                "查知识库",
                "请从手册中",
                "从手册中"
        )) {
            if (query.startsWith(prefix)) {
                query = query.substring(prefix.length()).trim();
                break;
            }
        }
        query = query.replaceFirst("^[，,:：\\s]+", "");
        return query;
    }

    private boolean explicitCountRequest(String goal) {
        if (goal == null || goal.isBlank()) {
            return false;
        }
        String normalized = goal.toLowerCase(Locale.ROOT);
        return normalized.contains("limit")
                || normalized.matches(".*(?:前|返回|限制)\\s*\\d+\\s*条.*");
    }

    private String directionFromGoal(String goal) {
        if (goal == null || goal.isBlank()) {
            return "";
        }
        String candidate = goal.trim();
        if (!candidate.contains("岗位")
                && !candidate.contains("职位")
                && !candidate.contains("工作")) {
            return "";
        }
        int marker = Math.max(
                candidate.lastIndexOf("再找"),
                candidate.lastIndexOf("找")
        );
        marker = Math.max(marker, candidate.lastIndexOf("推荐"));
        marker = Math.max(marker, candidate.lastIndexOf("查询"));
        if (marker >= 0) {
            int length = candidate.startsWith("再找", marker)
                    ? 2
                    : candidate.startsWith("推荐", marker)
                    || candidate.startsWith("查询", marker)
                    ? 2
                    : 1;
            candidate = candidate.substring(marker + length);
        }
        for (String place : List.of(
                "北京", "上海", "广州", "深圳", "杭州", "成都",
                "南京", "武汉", "西安", "苏州", "重庆", "天津",
                "全国", "所有城市", "城市不限", "地点不限"
        )) {
            candidate = candidate.replace(place, "");
        }
        candidate = candidate.replaceFirst("^[\\s，,、的]+", "");
        int end = candidate.length();
        for (String suffix : List.of("岗位", "职位", "工作")) {
            int index = candidate.indexOf(suffix);
            if (index >= 0) {
                end = Math.min(end, index);
            }
        }
        return canonicalDirection(candidate.substring(0, end));
    }

    private String canonicalDirection(String value) {
        return value == null
                ? ""
                : value.trim()
                .replaceFirst("(岗位|职位|工作)$", "")
                .trim();
    }

    private boolean redundantSkillPosition(
            List<String> positions,
            List<String> skills
    ) {
        Set<String> normalizedPositions = positions.stream()
                .flatMap(value ->
                        java.util.Arrays.stream(value.split(
                                "[\\s,，、/|]+"
                        )))
                .map(this::normalizeDirectionTerm)
                .filter(value -> !value.isBlank())
                .collect(java.util.stream.Collectors.toSet());
        Set<String> normalizedSkills = skills.stream()
                .flatMap(value ->
                        java.util.Arrays.stream(value.split(
                                "[\\s,，、/|]+"
                        )))
                .map(this::normalizeDirectionTerm)
                .filter(value -> !value.isBlank())
                .collect(java.util.stream.Collectors.toSet());
        return !normalizedPositions.isEmpty()
                && normalizedPositions.equals(normalizedSkills);
    }

    private String normalizeDirectionTerm(String value) {
        return value
                .replace("岗位", "")
                .replace("职位", "")
                .replace("工作", "")
                .toLowerCase(java.util.Locale.ROOT);
    }

    private boolean authorizedHardFilter(NanaIntentFrame.Slot slot) {
        return slot != null
                && (slot.operation() == NanaIntentFrame.Operation.SET
                || slot.operation() == NanaIntentFrame.Operation.KEEP)
                && slot.strength() == NanaIntentFrame.Strength.HARD
                && !slot.values().isEmpty()
                && explicitOrInherited(slot);
    }

    private boolean authorizedPreference(NanaIntentFrame.Slot slot) {
        return slot != null
                && (slot.operation() == NanaIntentFrame.Operation.SET
                || slot.operation() == NanaIntentFrame.Operation.KEEP)
                && slot.strength() == NanaIntentFrame.Strength.PREFERENCE
                && !slot.values().isEmpty()
                && explicitOrInherited(slot);
    }

    private boolean explicitOrInherited(NanaIntentFrame.Slot slot) {
        return slot.source() == NanaIntentFrame.Source.USER_EXPLICIT
                || slot.source() == NanaIntentFrame.Source.CONVERSATION;
    }

    private void putArray(
            ObjectNode arguments,
            String field,
            List<String> values
    ) {
        ArrayNode array = arguments.putArray(field);
        values.forEach(array::add);
    }
}
