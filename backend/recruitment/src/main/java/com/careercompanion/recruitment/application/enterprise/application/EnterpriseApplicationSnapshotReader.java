package com.careercompanion.recruitment.application.enterprise.application;

import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.SnapshotRow;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

final class EnterpriseApplicationSnapshotReader {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    EnterpriseApplicationViews.ResumeSnapshot toView(SnapshotRow row) {
        try {
            JsonNode root = objectMapper.readTree(row.snapshotJson());
            return new EnterpriseApplicationViews.ResumeSnapshot(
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
                    education(root.path("education")),
                    experiences(root.path("experiences")),
                    skills(root.path("skills")),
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

    private List<EnterpriseApplicationViews.Education> education(
            JsonNode array
    ) {
        requireArray(array, "education");
        List<EnterpriseApplicationViews.Education> result = new ArrayList<>();
        array.forEach(item -> result.add(
                new EnterpriseApplicationViews.Education(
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

    private List<EnterpriseApplicationViews.Experience> experiences(
            JsonNode array
    ) {
        requireArray(array, "experiences");
        List<EnterpriseApplicationViews.Experience> result = new ArrayList<>();
        array.forEach(item -> result.add(
                new EnterpriseApplicationViews.Experience(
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

    private List<EnterpriseApplicationViews.Skill> skills(JsonNode array) {
        requireArray(array, "skills");
        List<EnterpriseApplicationViews.Skill> result = new ArrayList<>();
        array.forEach(item -> result.add(
                new EnterpriseApplicationViews.Skill(
                        item.path("id").longValue(),
                        requiredText(item, "name"),
                        item.path("sortOrder").intValue()
                )
        ));
        return result;
    }

    private void requireArray(JsonNode value, String name) {
        if (!value.isArray()) {
            throw new IllegalStateException(
                    "Stored application snapshot field is invalid: " + name
            );
        }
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
}
