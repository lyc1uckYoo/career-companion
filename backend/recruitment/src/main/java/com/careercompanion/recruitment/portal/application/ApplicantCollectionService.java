package com.careercompanion.recruitment.portal.application;

import com.careercompanion.recruitment.portal.persistence.ApplicantCollectionMapper;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQueryService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("identity")
public class ApplicantCollectionService {
    private final ApplicantCollectionMapper mapper;
    private final PublicJobQueryService jobService;
    private final PublicPortalService portalService;

    public ApplicantCollectionService(ApplicantCollectionMapper mapper,
                                      PublicJobQueryService jobService,
                                      PublicPortalService portalService) {
        this.mapper = mapper;
        this.jobService = jobService;
        this.portalService = portalService;
    }

    @Transactional
    public PublicPortalViews.RelationStatus setJob(long applicantId, long id, boolean active) {
        if (active) {
            require(mapper.visibleJob(id));
            mapper.collectJob(applicantId, id);
        } else if (mapper.uncollectJob(applicantId, id) == 0) {
            return new PublicPortalViews.RelationStatus(id, false, null);
        }
        return mapper.jobStatus(applicantId, id);
    }

    @Transactional
    public PublicPortalViews.RelationStatus setCompany(long applicantId, long id, boolean active) {
        if (active) {
            require(mapper.visibleCompany(id));
            mapper.followCompany(applicantId, id);
        } else if (mapper.unfollowCompany(applicantId, id) == 0) {
            return new PublicPortalViews.RelationStatus(id, false, null);
        }
        return mapper.companyStatus(applicantId, id);
    }

    @Transactional(readOnly = true)
    public PublicPortalViews.RelationStatus jobStatus(long applicantId, long id) {
        require(mapper.visibleJob(id));
        PublicPortalViews.RelationStatus status = mapper.jobStatus(applicantId, id);
        return status == null ? new PublicPortalViews.RelationStatus(id, false, null) : status;
    }

    @Transactional(readOnly = true)
    public PublicPortalViews.RelationStatus companyStatus(long applicantId, long id) {
        require(mapper.visibleCompany(id));
        PublicPortalViews.RelationStatus status = mapper.companyStatus(applicantId, id);
        return status == null ? new PublicPortalViews.RelationStatus(id, false, null) : status;
    }

    @Transactional(readOnly = true)
    public int recentCount(long applicantId, int days) {
        if (days < 1 || days > 30) {
            throw PublicPortalException.validation();
        }
        return mapper.recentCount(applicantId, days);
    }

    @Transactional(readOnly = true)
    public PublicPortalViews.Page<PublicPortalViews.CollectedJob> jobs(
            long applicantId, int page, int size, String city,
            String employmentType, String companyScale, String sort) {
        validatePage(page, size);
        String normalizedCity = text(city, 50);
        String normalizedEmploymentType = employmentType(employmentType);
        Integer normalizedCompanyScale = positiveInteger(companyScale);
        String normalizedSort = collectionSort(sort);
        long total = mapper.collectedJobCount(
                applicantId, normalizedCity, normalizedEmploymentType, normalizedCompanyScale);
        var items = mapper.collectedJobs(
                        applicantId, normalizedCity, normalizedEmploymentType,
                        normalizedCompanyScale, normalizedSort, size, (page - 1) * size)
                .stream().map(row -> new PublicPortalViews.CollectedJob(
                        jobService.summary(row.targetId()), row.createdAt())).toList();
        return new PublicPortalViews.Page<>(items, page, size, total);
    }

    @Transactional(readOnly = true)
    public PublicPortalViews.Page<PublicPortalViews.FollowedCompany> companies(
            long applicantId, int page, int size, String city,
            String employmentType, String companyScale) {
        validatePage(page, size);
        String normalizedCity = text(city, 50);
        String normalizedEmploymentType = employmentType(employmentType);
        Integer normalizedCompanyScale = positiveInteger(companyScale);
        long total = mapper.followedCompanyCount(
                applicantId, normalizedCity, normalizedEmploymentType, normalizedCompanyScale);
        var items = mapper.followedCompanies(
                        applicantId, normalizedCity, normalizedEmploymentType,
                        normalizedCompanyScale, size, (page - 1) * size)
                .stream().map(row -> new PublicPortalViews.FollowedCompany(
                        portalService.companySummary(row.targetId()), row.createdAt(),
                        row.hasNewJob())).toList();
        return new PublicPortalViews.Page<>(items, page, size, total);
    }

    private void validatePage(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw PublicPortalException.validation();
        }
    }

    private void require(boolean visible) {
        if (!visible) {
            throw PublicPortalException.targetNotFound();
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

    private String employmentType(String value) {
        String normalized = text(value, 30);
        if (normalized == null) {
            return null;
        }
        try {
            return com.careercompanion.recruitment.job.domain.EmploymentType
                    .valueOf(normalized.toUpperCase()).name();
        } catch (IllegalArgumentException ignored) {
            throw PublicPortalException.validation();
        }
    }

    private Integer positiveInteger(String value) {
        String normalized = text(value, 10);
        if (normalized == null) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(normalized);
            if (parsed < 0) {
                throw PublicPortalException.validation();
            }
            return parsed;
        } catch (NumberFormatException ignored) {
            throw PublicPortalException.validation();
        }
    }

    private String collectionSort(String value) {
        String normalized = text(value, 20);
        if (normalized == null) {
            return "COLLECTED_AT";
        }
        normalized = normalized.toUpperCase();
        if (!java.util.Set.of("COLLECTED_AT", "SALARY", "DEADLINE").contains(normalized)) {
            throw PublicPortalException.validation();
        }
        return normalized;
    }
}
