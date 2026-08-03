package com.careercompanion.recruitment.dashboard.application;

import com.careercompanion.recruitment.account.application.AccountAuxiliaryException;
import com.careercompanion.recruitment.dashboard.persistence.DashboardMapper;
import com.careercompanion.recruitment.dashboard.persistence.DashboardMapper.ApplicationCounts;
import com.careercompanion.recruitment.dashboard.persistence.DashboardMapper.InterviewCounts;
import com.careercompanion.recruitment.dashboard.persistence.DashboardMapper.JobCounts;
import com.careercompanion.recruitment.dashboard.persistence.DashboardMapper.OfferCounts;
import com.careercompanion.recruitment.dashboard.persistence.DashboardMapper.PeriodCount;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Profile("identity")
public class DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardService.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final Duration ENTERPRISE_TTL = Duration.ofSeconds(300);

    private final DashboardMapper mapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public DashboardService(
            DashboardMapper mapper,
            StringRedisTemplate redis,
            ObjectMapper objectMapper
    ) {
        this.mapper = mapper;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public DashboardViews.Enterprise enterprise(long enterprisePrincipalId) {
        Long companyId = mapper.findCompanyId(enterprisePrincipalId);
        if (companyId == null) {
            throw AccountAuxiliaryException.accountNotFound();
        }
        String key = "cc:enterprise-dashboard:" + companyId;
        DashboardViews.Enterprise cached = readCache(key);
        if (cached != null) {
            return cached;
        }

        Instant asOf = Instant.now();
        ZonedDateTime localNow = asOf.atZone(SHANGHAI);
        Instant monthStart = localNow.withDayOfMonth(1)
                .toLocalDate().atStartOfDay(SHANGHAI).toInstant();
        Instant monthEnd = localNow.toLocalDate().withDayOfMonth(1)
                .plusMonths(1).atStartOfDay(SHANGHAI).toInstant();
        JobCounts jobs = mapper.countJobs(companyId, asOf);
        ApplicationCounts applications = mapper.countApplications(companyId);
        InterviewCounts interviews = mapper.countInterviews(
                companyId, monthStart, monthEnd
        );
        OfferCounts offers = mapper.countOffers(companyId);

        DashboardViews.Enterprise result = new DashboardViews.Enterprise(
                jobs.activeJobs(),
                applications.totalApplications(),
                applications.pendingApplications(),
                interviews.monthlyInterviews(),
                ratio(jobs.activeJobs(), jobs.totalJobs()),
                ratio(
                        applications.processedApplications(),
                        applications.totalApplications()
                ),
                ratio(
                        interviews.completedInterviews(),
                        interviews.totalInterviews()
                ),
                ratio(
                        offers.offeredApplications(),
                        offers.interviewedApplications()
                ),
                asOf
        );
        writeCache(key, result);
        return result;
    }

    @Transactional(readOnly = true)
    public DashboardViews.Admin admin(String rangeValue) {
        DashboardRange range = DashboardRange.parse(rangeValue);
        ZonedDateTime localNow = ZonedDateTime.now(SHANGHAI);
        PeriodWindow window = range.window(localNow);
        Map<String, Long> users = periodMap(mapper.countCreatedByPeriod(
                "applicant_account", range.granularity,
                window.start, window.end
        ));
        Map<String, Long> jobs = periodMap(mapper.countCreatedByPeriod(
                "job_position", range.granularity,
                window.start, window.end
        ));
        Map<String, Long> enterprises = periodMap(mapper.countCreatedByPeriod(
                "company", range.granularity,
                window.start, window.end
        ));
        List<DashboardViews.TrendPoint> points = range.periods(localNow).stream()
                .map(period -> new DashboardViews.TrendPoint(
                        period,
                        users.getOrDefault(period, 0L),
                        jobs.getOrDefault(period, 0L),
                        enterprises.getOrDefault(period, 0L)
                ))
                .toList();

        long totalUsers = mapper.countUsers();
        long totalResumes = mapper.countResumes();
        long totalJobs = mapper.countAllJobs();
        long totalEnterprises = mapper.countEnterprises();
        return new DashboardViews.Admin(
                totalUsers,
                totalResumes,
                totalJobs,
                totalEnterprises,
                new DashboardViews.Trend(range.granularity, points),
                List.of(
                        new DashboardViews.Distribution("USER", totalUsers),
                        new DashboardViews.Distribution("JOB", totalJobs),
                        new DashboardViews.Distribution(
                                "ENTERPRISE", totalEnterprises
                        )
                )
        );
    }

    private DashboardViews.Enterprise readCache(String key) {
        try {
            String value = redis.opsForValue().get(key);
            return value == null ? null
                    : objectMapper.readValue(value, DashboardViews.Enterprise.class);
        }
        catch (RuntimeException | JsonProcessingException exception) {
            log.warn("enterpriseDashboard cacheReadFailed key={}", key);
            return null;
        }
    }

    private void writeCache(String key, DashboardViews.Enterprise value) {
        try {
            redis.opsForValue().set(
                    key,
                    objectMapper.writeValueAsString(value),
                    ENTERPRISE_TTL
            );
        }
        catch (RuntimeException | JsonProcessingException exception) {
            log.warn("enterpriseDashboard cacheWriteFailed key={}", key);
        }
    }

    private BigDecimal ratio(long numerator, long denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO.setScale(4);
        }
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private Map<String, Long> periodMap(List<PeriodCount> rows) {
        Map<String, Long> values = new LinkedHashMap<>();
        for (PeriodCount row : rows) {
            values.put(row.period(), row.value());
        }
        return values;
    }

    private record PeriodWindow(Instant start, Instant end) {
    }

    private enum DashboardRange {
        DAYS_7("7_DAYS", "DAY", 7),
        DAYS_30("30_DAYS", "DAY", 30),
        MONTHS_3("3_MONTHS", "MONTH", 3);

        private final String wireValue;
        private final String granularity;
        private final int count;

        DashboardRange(String wireValue, String granularity, int count) {
            this.wireValue = wireValue;
            this.granularity = granularity;
            this.count = count;
        }

        static DashboardRange parse(String value) {
            for (DashboardRange candidate : values()) {
                if (candidate.wireValue.equals(value)) {
                    return candidate;
                }
            }
            throw AccountAuxiliaryException.validation();
        }

        PeriodWindow window(ZonedDateTime now) {
            if ("MONTH".equals(granularity)) {
                YearMonth first = YearMonth.from(now).minusMonths(count - 1L);
                return new PeriodWindow(
                        first.atDay(1).atStartOfDay(SHANGHAI).toInstant(),
                        YearMonth.from(now).plusMonths(1).atDay(1)
                                .atStartOfDay(SHANGHAI).toInstant()
                );
            }
            LocalDate today = now.toLocalDate();
            return new PeriodWindow(
                    today.minusDays(count - 1L)
                            .atStartOfDay(SHANGHAI).toInstant(),
                    today.plusDays(1).atStartOfDay(SHANGHAI).toInstant()
            );
        }

        List<String> periods(ZonedDateTime now) {
            List<String> values = new ArrayList<>(count);
            if ("MONTH".equals(granularity)) {
                YearMonth first = YearMonth.from(now).minusMonths(count - 1L);
                for (int index = 0; index < count; index++) {
                    values.add(first.plusMonths(index).toString());
                }
                return values;
            }
            LocalDate first = now.toLocalDate().minusDays(count - 1L);
            DateTimeFormatter format = DateTimeFormatter.ISO_LOCAL_DATE;
            for (int index = 0; index < count; index++) {
                values.add(first.plusDays(index).format(format));
            }
            return values;
        }
    }
}
