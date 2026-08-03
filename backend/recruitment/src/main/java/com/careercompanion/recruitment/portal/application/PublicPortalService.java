package com.careercompanion.recruitment.portal.application;

import com.careercompanion.recruitment.portal.persistence.PublicPortalMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

@Service
@Profile("identity")
public class PublicPortalService {
    private final PublicPortalMapper mapper;

    public PublicPortalService(PublicPortalMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PublicPortalViews.Page<PublicPortalViews.CompanySummary> companies(
            String pageValue, String sizeValue, String keywords, String industry, String city) {
        int page = number(pageValue, 1, 1, Integer.MAX_VALUE);
        int size = number(sizeValue, 20, 1, 100);
        String normalizedKeywords = text(keywords, 100);
        String normalizedIndustry = text(industry, 100);
        String normalizedCity = text(city, 50);
        long total = mapper.countCompanies(normalizedKeywords, normalizedIndustry, normalizedCity);
        List<PublicPortalViews.CompanySummary> items = (long) (page - 1) * size >= total
                ? List.of()
                : mapper.companies(normalizedKeywords, normalizedIndustry, normalizedCity,
                size, (page - 1) * size);
        return new PublicPortalViews.Page<>(items, page, size, total);
    }

    @Transactional(readOnly = true)
    public PublicPortalViews.CompanyDetail company(long id) {
        if (id <= 0) {
            throw PublicPortalException.companyNotFound();
        }
        PublicPortalViews.CompanyDetail company = mapper.company(id);
        if (company == null) {
            throw PublicPortalException.companyNotFound();
        }
        return company;
    }

    @Transactional(readOnly = true)
    public PublicPortalViews.CompanySummary companySummary(long id) {
        PublicPortalViews.CompanyDetail value = company(id);
        return new PublicPortalViews.CompanySummary(
                value.id(), value.name(), value.logoUrl(), value.industry(),
                value.city(), value.scaleCode(), value.description(),
                value.openJobCount(), value.followCount());
    }

    @Transactional(readOnly = true)
    public List<PublicPortalViews.CompanySummary> similar(long id, String limitValue) {
        company(id);
        return mapper.similarCompanies(id, number(limitValue, 3, 1, 10));
    }

    @Transactional(readOnly = true)
    public List<PublicPortalViews.School> schools() {
        return mapper.schools();
    }

    @Transactional(readOnly = true)
    public List<PublicPortalViews.MajorGroup> majors() {
        LinkedHashMap<String, List<PublicPortalViews.Major>> groups = new LinkedHashMap<>();
        mapper.majors().forEach(row -> groups.computeIfAbsent(row.category(),
                ignored -> new ArrayList<>()).add(new PublicPortalViews.Major(row.id(), row.name())));
        return groups.entrySet().stream()
                .map(entry -> new PublicPortalViews.MajorGroup(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> blessings() {
        return mapper.blessings();
    }

    @Transactional(readOnly = true)
    public List<PublicPortalViews.Testimonial> testimonials() {
        return mapper.testimonials();
    }

    @Transactional(readOnly = true)
    public List<PublicPortalViews.CompanySummary> homeCompanies(String sizeValue) {
        return mapper.homeCompanies(number(sizeValue, 6, 1, 20));
    }

    @Transactional(readOnly = true)
    public PublicPortalViews.Stats stats() {
        return mapper.stats();
    }

    @Transactional(readOnly = true)
    public List<PublicPortalViews.Count> categories(String limit) {
        return mapper.categories(number(limit, 8, 1, 20));
    }

    @Transactional(readOnly = true)
    public List<String> hotTags(String limit) {
        return mapper.hotTags(number(limit, 5, 1, 20)).stream()
                .map(PublicPortalViews.Count::name).toList();
    }

    private int number(String value, int defaultValue, int min, int max) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < min || parsed > max) {
                throw PublicPortalException.validation();
            }
            return parsed;
        } catch (NumberFormatException ignored) {
            throw PublicPortalException.validation();
        }
    }

    private String text(String value, int maxCodePoints) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.codePointCount(0, normalized.length()) > maxCodePoints) {
            throw PublicPortalException.validation();
        }
        return normalized;
    }
}
