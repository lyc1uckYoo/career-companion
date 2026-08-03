package com.careercompanion.recruitment.job.publicview.application;

import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobRuleException;
import com.careercompanion.recruitment.job.domain.JobTag;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public record PublicJobQuery(
        int page,
        int size,
        int offset,
        String keywords,
        List<String> cities,
        List<String> skills,
        Integer salaryMin,
        Integer salaryMax,
        EducationLevel education,
        String company,
        List<EmploymentType> employmentTypes,
        ExperienceLevel experience,
        PublicJobSort sort
) {
    public PublicJobQuery {
        cities = List.copyOf(cities);
        skills = List.copyOf(skills);
        employmentTypes = List.copyOf(employmentTypes);
    }

    public static PublicJobQuery parse(
            String pageValue,
            String sizeValue,
            String keywordsValue,
            List<String> cityValues,
            List<String> skillValues,
            String salaryMinValue,
            String salaryMaxValue,
            String educationValue,
            String companyValue,
            List<String> employmentTypeValues,
            String experienceValue,
            String sortValue
    ) {
        try {
            int page = parseRequiredInteger(pageValue);
            int size = parseRequiredInteger(sizeValue);
            if (page < 1 || size < 1 || size > 50) {
                throw PublicJobException.validationFailed();
            }
            Integer salaryMin = parseOptionalInteger(salaryMinValue);
            Integer salaryMax = parseOptionalInteger(salaryMaxValue);
            if (salaryMin != null
                    && salaryMax != null
                    && salaryMin > salaryMax) {
                throw PublicJobException.validationFailed();
            }
            return new PublicJobQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    escapeLike(normalizeOptional(keywordsValue, 100)),
                    normalizeTextList(cityValues, 10, 50),
                    normalizeSkills(skillValues),
                    salaryMin,
                    salaryMax,
                    parseEnum(educationValue, EducationLevel.class),
                    escapeLike(normalizeOptional(companyValue, 100)),
                    parseEmploymentTypes(employmentTypeValues),
                    parseEnum(experienceValue, ExperienceLevel.class),
                    parseSort(sortValue)
            );
        } catch (PublicJobException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw PublicJobException.validationFailed();
        }
    }

    public boolean salarySort() {
        return sort == PublicJobSort.SALARY_DESC;
    }

    public boolean hotSort() {
        return sort == PublicJobSort.HOT;
    }

    private static int parseRequiredInteger(String value) {
        return Integer.parseInt(value);
    }

    private static Integer parseOptionalInteger(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        int parsed = Integer.parseInt(value.trim());
        if (parsed < 0 || parsed > 1_000_000) {
            throw PublicJobException.validationFailed();
        }
        return parsed;
    }

    private static List<String> normalizeTextList(
            List<String> values,
            int maxItems,
            int maxLength
    ) {
        if (values == null) {
            return List.of();
        }
        if (values.size() > maxItems) {
            throw PublicJobException.validationFailed();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String value : values) {
            if (value == null) {
                throw PublicJobException.validationFailed();
            }
            String normalized = Normalizer.normalize(
                    value,
                    Normalizer.Form.NFKC
            ).trim();
            if (normalized.isEmpty() || normalized.length() > maxLength) {
                throw PublicJobException.validationFailed();
            }
            unique.putIfAbsent(
                    normalized.toLowerCase(Locale.ROOT),
                    normalized
            );
        }
        return List.copyOf(unique.values());
    }

    private static List<String> normalizeSkills(List<String> values) {
        if (values == null) {
            return List.of();
        }
        if (values.size() > 10) {
            throw PublicJobException.validationFailed();
        }
        try {
            return JobTag.normalizeAll(values).stream()
                    .map(JobTag::normalizedValue)
                    .toList();
        } catch (JobRuleException exception) {
            throw PublicJobException.validationFailed();
        }
    }

    private static List<EmploymentType> parseEmploymentTypes(
            List<String> values
    ) {
        if (values == null) {
            return List.of();
        }
        if (values.size() > 4) {
            throw PublicJobException.validationFailed();
        }
        List<EmploymentType> parsed = new ArrayList<>();
        for (String value : values) {
            EmploymentType type = parseEnum(value, EmploymentType.class);
            if (type == null || parsed.contains(type)) {
                if (type == null) {
                    throw PublicJobException.validationFailed();
                }
                continue;
            }
            parsed.add(type);
        }
        return List.copyOf(parsed);
    }

    private static String normalizeOptional(String value, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = Normalizer.normalize(
                value,
                Normalizer.Form.NFKC
        ).trim();
        if (normalized.length() > maxLength) {
            throw PublicJobException.validationFailed();
        }
        return normalized;
    }

    private static String escapeLike(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("=", "==")
                .replace("%", "=%")
                .replace("_", "=_");
    }

    private static PublicJobSort parseSort(String value) {
        String normalized = value == null || value.trim().isEmpty()
                ? PublicJobSort.NEWEST.name()
                : value.trim().toUpperCase(Locale.ROOT);
        try {
            return PublicJobSort.valueOf(normalized);
        } catch (IllegalArgumentException exception) {
            throw PublicJobException.validationFailed();
        }
    }

    private static <E extends Enum<E>> E parseEnum(
            String value,
            Class<E> enumType
    ) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Enum.valueOf(
                    enumType,
                    value.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw PublicJobException.validationFailed();
        }
    }
}
