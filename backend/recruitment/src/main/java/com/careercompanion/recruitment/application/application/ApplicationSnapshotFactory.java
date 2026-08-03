package com.careercompanion.recruitment.application.application;

import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ApplicationSnapshotFactory {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    Snapshot create(
            ApplicantApplicationMapper.ResumeRow resume,
            List<ApplicantApplicationMapper.EducationRow> education,
            List<ApplicantApplicationMapper.ExperienceRow> experiences,
            List<ApplicantApplicationMapper.SkillRow> skills
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", resume.title());
        payload.put("description", resume.description());
        payload.put("templateCode", resume.templateCode());
        payload.put("name", resume.name());
        payload.put("phone", resume.phone());
        payload.put("email", resume.email());
        payload.put("targetPosition", resume.targetPosition());
        payload.put("avatarUrl", resume.avatarUrl());
        payload.put("completeness", resume.completeness());
        payload.put("education", educationPayload(education));
        payload.put("experiences", experiencePayload(experiences));
        payload.put("skills", skillPayload(skills));
        try {
            String json = objectMapper.writeValueAsString(payload);
            return new Snapshot(json, sha256(json));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Could not serialize application resume snapshot",
                    exception
            );
        }
    }

    String requestHash(long jobId, long resumeId) {
        return sha256(
                "{\"jobId\":" + jobId + ",\"resumeId\":" + resumeId + "}"
        );
    }

    ApplicantApplicationViews.ResumeSnapshot toView(
            ApplicantApplicationMapper.SnapshotRow row
    ) {
        try {
            JsonNode root = objectMapper.readTree(row.snapshotJson());
            return new ApplicantApplicationViews.ResumeSnapshot(
                    row.schemaVersion(),
                    requiredText(root, "title"),
                    nullableText(root, "description"),
                    requiredText(root, "templateCode"),
                    requiredText(root, "name"),
                    requiredText(root, "phone"),
                    requiredText(root, "email"),
                    nullableText(root, "targetPosition"),
                    nullableText(root, "avatarUrl"),
                    root.path("completeness").intValue(),
                    educationViews(root.path("education")),
                    experienceViews(root.path("experiences")),
                    skillViews(root.path("skills")),
                    row.contentHash(),
                    row.createdAt()
            );
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Stored application resume snapshot is invalid",
                    exception
            );
        }
    }

    private List<Map<String, Object>> educationPayload(
            List<ApplicantApplicationMapper.EducationRow> rows
    ) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApplicantApplicationMapper.EducationRow row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.id());
            item.put("schoolName", row.schoolName());
            item.put("majorName", row.majorName());
            item.put("degree", row.degree());
            item.put("startMonth", row.startMonth());
            item.put("endMonth", row.endMonth());
            item.put("current", row.current());
            item.put("description", row.description());
            item.put("sortOrder", row.sortOrder());
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> experiencePayload(
            List<ApplicantApplicationMapper.ExperienceRow> rows
    ) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApplicantApplicationMapper.ExperienceRow row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.id());
            item.put("companyName", row.companyName());
            item.put("position", row.position());
            item.put("employmentType", row.employmentType());
            item.put("startMonth", row.startMonth());
            item.put("endMonth", row.endMonth());
            item.put("current", row.current());
            item.put("description", row.description());
            item.put("sortOrder", row.sortOrder());
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> skillPayload(
            List<ApplicantApplicationMapper.SkillRow> rows
    ) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApplicantApplicationMapper.SkillRow row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.id());
            item.put("name", row.name());
            item.put("sortOrder", row.sortOrder());
            result.add(item);
        }
        return result;
    }

    private List<ApplicantApplicationViews.Education> educationViews(
            JsonNode array
    ) {
        List<ApplicantApplicationViews.Education> result = new ArrayList<>();
        array.forEach(item -> result.add(
                new ApplicantApplicationViews.Education(
                        item.path("id").longValue(),
                        requiredText(item, "schoolName"),
                        requiredText(item, "majorName"),
                        nullableText(item, "degree"),
                        requiredText(item, "startMonth"),
                        nullableText(item, "endMonth"),
                        item.path("current").booleanValue(),
                        nullableText(item, "description"),
                        item.path("sortOrder").intValue()
                )
        ));
        return result;
    }

    private List<ApplicantApplicationViews.Experience> experienceViews(
            JsonNode array
    ) {
        List<ApplicantApplicationViews.Experience> result = new ArrayList<>();
        array.forEach(item -> result.add(
                new ApplicantApplicationViews.Experience(
                        item.path("id").longValue(),
                        requiredText(item, "companyName"),
                        requiredText(item, "position"),
                        requiredText(item, "employmentType"),
                        requiredText(item, "startMonth"),
                        nullableText(item, "endMonth"),
                        item.path("current").booleanValue(),
                        nullableText(item, "description"),
                        item.path("sortOrder").intValue()
                )
        ));
        return result;
    }

    private List<ApplicantApplicationViews.Skill> skillViews(JsonNode array) {
        List<ApplicantApplicationViews.Skill> result = new ArrayList<>();
        array.forEach(item -> result.add(
                new ApplicantApplicationViews.Skill(
                        item.path("id").longValue(),
                        requiredText(item, "name"),
                        item.path("sortOrder").intValue()
                )
        ));
        return result;
    }

    private String requiredText(JsonNode root, String name) {
        JsonNode value = root.get(name);
        if (value == null || !value.isTextual()) {
            throw new IllegalStateException(
                    "Stored application snapshot field is invalid: " + name
            );
        }
        return value.textValue();
    }

    private String nullableText(JsonNode root, String name) {
        JsonNode value = root.get(name);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw new IllegalStateException(
                    "Stored application snapshot field is invalid: " + name
            );
        }
        return value.textValue();
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    record Snapshot(String json, String contentHash) {
    }
}
