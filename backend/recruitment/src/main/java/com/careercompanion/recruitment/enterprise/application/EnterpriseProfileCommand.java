package com.careercompanion.recruitment.enterprise.application;

public record EnterpriseProfileCommand(
        String name,
        String logoUrl,
        String industry,
        String city,
        String address,
        String websiteUrl,
        String recruitmentUrl,
        Integer scaleCode,
        String description,
        long version
) {

    public EnterpriseProfileCommand {
        name = nullableTrim(name);
        logoUrl = nullableTrim(logoUrl);
        industry = nullableTrim(industry);
        city = nullableTrim(city);
        address = nullableTrim(address);
        websiteUrl = nullableTrim(websiteUrl);
        recruitmentUrl = nullableTrim(recruitmentUrl);
        description = nullableTrim(description);
    }

    private static String nullableTrim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
