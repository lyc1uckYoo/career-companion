package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.publicview.application.PublicJobDetailView;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQuery;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQueryService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
@Profile("identity")
public class NanaJobSearchTool implements NanaTool {

    private static final int MAX_RESULT_SIZE = 8;
    private static final int CANDIDATE_SIZE = 50;
    private static final int MAX_RECALL_TERMS = 8;
    private static final Set<String> ALLOWED_ARGUMENTS = Set.of(
            "keywords",
            "city",
            "skills",
            "preferredSkills",
            "requiredSkills",
            "salaryMin",
            "salaryMax",
            "education",
            "educationMode",
            "company",
            "employmentTypes",
            "experience",
            "page",
            "size"
    );
    private static final Set<String> GENERIC_TERMS = Set.of(
            "岗位",
            "职位",
            "工作",
            "招聘",
            "在招",
            "工程师",
            "开发",
            "job",
            "jobs",
            "role",
            "roles",
            "position",
            "positions",
            "engineer",
            "developer",
            "find",
            "search",
            "looking",
            "for",
            "or",
            "and"
    );

    private final PublicJobQueryService queryService;
    private final ObjectMapper objectMapper;

    public NanaJobSearchTool(
            PublicJobQueryService queryService,
            ObjectMapper objectMapper
    ) {
        this.queryService = queryService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "job_search";
    }

    @Override
    public NanaToolExecutionPolicy executionPolicy() {
        return NanaToolExecutionPolicy.retryableReadOnly(2);
    }

    @Override
    public String plannerInstruction() {
        return """
                用途：查询、筛选或推荐平台真实在招职位。
                参数：keywords:string，city:string，
                preferredSkills:string[]，requiredSkills:string[]，
                salaryMin:integer，salaryMax:integer，
                education:ANY|COLLEGE|BACHELOR|MASTER|DOCTORATE，
                educationMode:EXACT|QUALIFIED，company:string，
                employmentTypes:FULL_TIME|PART_TIME|INTERNSHIP|
                  CAMPUS_FULL_TIME 数组，
                experience:ANY|FRESH_GRADUATE|LESS_THAN_ONE_YEAR|
                  ONE_TO_THREE_YEARS|THREE_TO_FIVE_YEARS|
                  FIVE_PLUS_YEARS，page:integer，size:integer。
                语义：
                - “我会/熟悉 Java、Python”放 preferredSkills，任一命中；
                - 只有“必须、同时要求、缺一不可”放 requiredSkills；
                - 只有用户在当前会话明确要求按本人学历匹配时，才可使用
                  educationMode=QUALIFIED；简历画像中的学历绝不能自动成为参数；
                - “只看学历要求为本科”使用 educationMode=EXACT；
                - city、学历、经验、薪资、用工类型和公司均须有用户会话原话；
                  画像和模型推断不得生成这些筛选参数；
                - keywords 只放岗位方向，size 默认 5 且不超过 8；
                - 只有“查岗位/找工作/推荐职位”等宽泛意图，且会话中没有方向、
                  技能、城市、企业、薪资、学历等可用条件时不要调用，
                  应选择 CLARIFY 并优先询问岗位方向或技能；
                - 不得输出未列出的身份、审核或生命周期参数。
                """;
    }

    @Override
    public String inputSchema() {
        return """
                {
                  "type":"object",
                  "additionalProperties":false,
                  "properties":{
                    "keywords":{"type":"string"},
                    "city":{"type":"string"},
                    "preferredSkills":{
                      "type":"array","items":{"type":"string"}
                    },
                    "requiredSkills":{
                      "type":"array","items":{"type":"string"}
                    },
                    "salaryMin":{"type":"integer","minimum":0},
                    "salaryMax":{"type":"integer","minimum":0},
                    "education":{
                      "type":"string",
                      "enum":["ANY","COLLEGE","BACHELOR","MASTER","DOCTORATE"]
                    },
                    "educationMode":{
                      "type":"string","enum":["EXACT","QUALIFIED"]
                    },
                    "company":{"type":"string"},
                    "employmentTypes":{
                      "type":"array",
                      "items":{
                        "type":"string",
                        "enum":["FULL_TIME","PART_TIME","INTERNSHIP","CAMPUS_FULL_TIME"]
                      }
                    },
                    "experience":{
                      "type":"string",
                      "enum":["ANY","FRESH_GRADUATE","LESS_THAN_ONE_YEAR",
                        "ONE_TO_THREE_YEARS","THREE_TO_FIVE_YEARS",
                        "FIVE_PLUS_YEARS"]
                    },
                    "page":{"type":"integer","minimum":1},
                    "size":{"type":"integer","minimum":1,"maximum":8}
                  }
                }
                """;
    }

    @Override
    public String callSummary() {
        return "正在召回并分析平台真实在招职位";
    }

    @Override
    public String resultAnalysis(NanaToolResult result) {
        if (!(result.data() instanceof JobSearchData data)) {
            return result.summary();
        }
        if (data.items().isEmpty()) {
            return result.summary()
                    + (data.interpretation().hardConstraints().isEmpty()
                    ? "。本轮没有用户明确的硬筛选条件，不能虚构“放宽城市、学历或经验”等建议"
                    : "。只能建议调整 interpretation.hardConstraints 中真实生效的条件");
        }
        MatchedJob first = data.items().get(0);
        String reasons = first.matchReasons().stream()
                .limit(2)
                .reduce((left, right) -> left + "、" + right)
                .orElse("综合条件更接近");
        return "工具已返回 %d 个可展示职位；当前最高匹配为「%s」，"
                .formatted(data.items().size(), first.title())
                + "主要依据是" + reasons
                + "。我会继续核对其余结果，再给出简洁结论";
    }

    @Override
    public String modelInstruction() {
        return """
                工具返回的职位是本轮唯一职位事实来源。只能引用 data.items 中的
                职位，不得补造职位、薪资、公司或链接。优先解释 matchScore、
                matchReasons、matchedSkills 和 relaxation；结果为空时如实说明。
                只能建议放宽 data.interpretation.hardConstraints 中真实存在的条件；
                没有城市、学历、经验等硬条件时，严禁说“放宽”这些条件。
                """;
    }

    @Override
    public List<NanaToolSuggestion> openingSuggestions(
            AuthenticatedPrincipal principal
    ) {
        return List.of(NanaToolSuggestion.prompt(
                "find-real-jobs",
                "查找真实岗位",
                "按方向、城市和技能匹配平台在招职位",
                "帮我查找适合我的真实在招岗位"
        ));
    }

    @Override
    public List<NanaToolSuggestion> suggestions(
            AuthenticatedPrincipal principal,
            NanaToolResult result
    ) {
        List<NanaToolSuggestion> items = new ArrayList<>();
        items.add(NanaToolSuggestion.prompt(
                        "refine-job-search",
                        "继续缩小范围",
                        "根据刚才的结果筛出最值得看的岗位",
                        "根据刚才的结果，继续帮我缩小到最值得看的 3 个岗位"
                ));
        if (principal.principalType()
                == com.careercompanion.framework.auth.PrincipalType.USER) {
            items.add(NanaToolSuggestion.prompt(
                        "diagnose-after-jobs",
                        "诊断我的简历",
                        "看看简历与目标岗位之间还差什么",
                        "请诊断我的默认简历，并结合刚才的岗位方向给建议"
                ));
        }
        items.add(NanaToolSuggestion.route(
                        "open-job-hall",
                        "打开职位大厅",
                        "在左侧继续浏览全部真实职位",
                        "/jobs"
                ));
        return List.copyOf(items);
    }

    @Override
    public NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call
    ) {
        if (principal == null) {
            return NanaToolResult.error(
                    name(),
                    "登录后才能查询真实职位",
                    call.traceNodeId(),
                    "NANA_TOOL_AUTH_REQUIRED"
            );
        }
        try {
            JsonNode arguments = objectMapper.readTree(
                    call.argumentsJson()
            );
            validateShape(arguments);
            ParsedArguments parsed = parseArguments(arguments);
            Map<Long, PublicJobDetailView> candidates =
                    recallCandidates(parsed);
            List<ScoredJob> scored = candidates.values().stream()
                    .filter(job -> educationCompatible(job, parsed))
                    .filter(job -> requiredSkillsMatch(job, parsed))
                    .map(job -> score(job, parsed))
                    .filter(item -> matchesRequestedDirection(
                            item,
                            parsed
                    ))
                    .sorted(Comparator
                            .comparingInt(ScoredJob::matchScore)
                            .reversed()
                            .thenComparing(
                                    item -> item.job().publishedAt(),
                                    Comparator.reverseOrder()
                            )
                            .thenComparing(
                                    item -> item.job().jobId(),
                                    Comparator.reverseOrder()
                            ))
                    .toList();
            int from = Math.min(
                    Math.multiplyExact(parsed.page() - 1, parsed.size()),
                    scored.size()
            );
            int to = Math.min(from + parsed.size(), scored.size());
            List<MatchedJob> items = scored.subList(from, to).stream()
                    .map(this::toMatchedJob)
                    .toList();
            String summary = items.isEmpty()
                    ? "本轮没有找到真正匹配当前条件的在招职位"
                    : "按相关度找到 %d 个真实匹配职位，本轮展示 %d 个"
                    .formatted(scored.size(), items.size());
            return NanaToolResult.success(
                    name(),
                    summary,
                    new JobSearchData(
                            filters(parsed),
                            items,
                            parsed.page(),
                            parsed.size(),
                            scored.size(),
                            interpretation(parsed),
                            new Relaxation(false, List.of())
                    ),
                    call.traceNodeId()
            );
        }
        catch (ApiException | JsonProcessingException
                | IllegalArgumentException exception) {
            return NanaToolResult.error(
                    name(),
                    "职位查询条件不完整，请换一种说法后重试",
                    call.traceNodeId(),
                    "NANA_TOOL_ARGUMENT_INVALID"
            );
        }
    }

    private Map<Long, PublicJobDetailView> recallCandidates(
            ParsedArguments arguments
    ) {
        Map<Long, PublicJobDetailView> candidates =
                new LinkedHashMap<>();
        addCandidates(candidates, candidateQuery(arguments, null));
        LinkedHashSet<String> recallTerms = new LinkedHashSet<>();
        recallTerms.addAll(keywordTerms(arguments.keywords()));
        recallTerms.addAll(arguments.preferredSkills());
        recallTerms.addAll(arguments.requiredSkills());
        for (String term : recallTerms.stream()
                .limit(MAX_RECALL_TERMS)
                .toList()) {
            addCandidates(
                    candidates,
                    candidateQuery(arguments, term)
            );
        }
        return candidates;
    }

    private void addCandidates(
            Map<Long, PublicJobDetailView> target,
            PublicJobQuery query
    ) {
        queryService.matchingCandidates(query)
                .forEach(job -> target.putIfAbsent(job.jobId(), job));
    }

    private PublicJobQuery candidateQuery(
            ParsedArguments arguments,
            String keyword
    ) {
        String exactEducation =
                arguments.educationMode() == EducationMode.EXACT
                        ? arguments.education()
                        : null;
        return PublicJobQuery.parse(
                "1",
                String.valueOf(CANDIDATE_SIZE),
                keyword,
                arguments.city() == null
                        ? List.of()
                        : List.of(arguments.city()),
                List.of(),
                integerText(arguments.salaryMin()),
                integerText(arguments.salaryMax()),
                exactEducation,
                arguments.company(),
                arguments.employmentTypes(),
                arguments.experience(),
                "NEWEST"
        );
    }

    private ScoredJob score(
            PublicJobDetailView job,
            ParsedArguments arguments
    ) {
        int semanticScore = 0;
        int directionScore = 0;
        LinkedHashSet<String> reasons = new LinkedHashSet<>();
        List<String> keywordMatches = new ArrayList<>();
        for (String term : keywordTerms(arguments.keywords())) {
            FieldMatch match = match(job, term);
            semanticScore += match.score();
            directionScore += match.score();
            if (match.score() > 0) {
                keywordMatches.add(term);
            }
        }
        if (!keywordMatches.isEmpty()) {
            reasons.add("岗位方向匹配 "
                    + String.join("、", keywordMatches));
        }

        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        for (String skill : arguments.preferredSkills()) {
            FieldMatch match = match(job, skill);
            if (match.score() > 0) {
                matchedSkills.add(skill);
                semanticScore += match.score();
                if (match.requirements()) {
                    reasons.add("任职要求提到 " + skill);
                }
            }
            else {
                missingSkills.add(skill);
            }
        }
        if (!matchedSkills.isEmpty()) {
            reasons.add("技能匹配 "
                    + String.join("、", matchedSkills));
            semanticScore += Math.min(12, matchedSkills.size() * 4);
        }

        int structureScore = 0;
        if (arguments.city() != null) {
            structureScore += 8;
            reasons.add("工作地点符合 " + arguments.city());
        }
        if (arguments.salaryMin() != null
                && job.salaryMax() != null) {
            structureScore += job.salaryMin() != null
                    && job.salaryMin() >= arguments.salaryMin()
                    ? 10
                    : 5;
            reasons.add("薪资区间覆盖期望");
        }
        if (arguments.salaryMax() != null
                && job.salaryMin() != null) {
            structureScore += 4;
        }
        if (arguments.education() != null) {
            structureScore += 6;
            reasons.add("学历要求可满足");
        }
        if (arguments.experience() != null) {
            structureScore += 5;
            reasons.add("经验要求符合");
        }
        if (!arguments.employmentTypes().isEmpty()) {
            structureScore += 4;
            reasons.add("用工类型符合");
        }
        int freshness = freshnessScore(job.publishedAt());
        int matchScore;
        if (hasSoftTerms(arguments)) {
            matchScore = semanticScore == 0
                    ? 0
                    : Math.min(
                            99,
                            45 + Math.min(40, semanticScore)
                                    + structureScore + freshness
                    );
        }
        else {
            matchScore = Math.min(
                    90,
                    55 + structureScore + freshness
            );
        }
        if (job.urgent()) {
            matchScore = Math.min(99, matchScore + 2);
        }
        return new ScoredJob(
                job,
                matchScore,
                semanticScore,
                directionScore,
                List.copyOf(reasons),
                List.copyOf(matchedSkills),
                List.copyOf(missingSkills)
        );
    }

    private boolean matchesRequestedDirection(
            ScoredJob item,
            ParsedArguments arguments
    ) {
        if (!keywordTerms(arguments.keywords()).isEmpty()) {
            return item.directionScore() > 0;
        }
        if (!arguments.preferredSkills().isEmpty()) {
            return !item.matchedSkills().isEmpty();
        }
        return true;
    }

    private FieldMatch match(
            PublicJobDetailView job,
            String rawTerm
    ) {
        List<String> aliases = aliases(rawTerm);
        boolean title = containsAny(job.title(), aliases);
        boolean tags = job.tags().stream()
                .anyMatch(value -> containsAny(value, aliases));
        boolean requirements = containsAny(job.requirements(), aliases);
        boolean description = containsAny(job.description(), aliases);
        boolean responsibilities = containsAny(
                job.responsibilities(),
                aliases
        );
        boolean major = containsAny(job.majorRequirement(), aliases);
        int score = 0;
        if (title) score += 24;
        if (tags) score += 22;
        if (requirements) score += 16;
        if (description) score += 10;
        if (responsibilities) score += 8;
        if (major) score += 5;
        return new FieldMatch(score, requirements);
    }

    private boolean requiredSkillsMatch(
            PublicJobDetailView job,
            ParsedArguments arguments
    ) {
        return arguments.requiredSkills().stream()
                .allMatch(skill -> match(job, skill).score() > 0);
    }

    private boolean educationCompatible(
            PublicJobDetailView job,
            ParsedArguments arguments
    ) {
        if (arguments.education() == null
                || arguments.educationMode() == EducationMode.EXACT) {
            return true;
        }
        EducationLevel user = EducationLevel.valueOf(
                arguments.education()
        );
        return educationRank(job.educationLevel())
                <= educationRank(user);
    }

    private int educationRank(EducationLevel education) {
        return switch (education) {
            case ANY -> 0;
            case COLLEGE -> 1;
            case BACHELOR -> 2;
            case MASTER -> 3;
            case DOCTORATE -> 4;
        };
    }

    private int freshnessScore(Instant publishedAt) {
        if (publishedAt == null) {
            return 0;
        }
        long days = Math.max(
                0,
                Duration.between(publishedAt, Instant.now()).toDays()
        );
        if (days <= 3) return 5;
        if (days <= 7) return 4;
        if (days <= 14) return 3;
        if (days <= 30) return 2;
        return 1;
    }

    private MatchedJob toMatchedJob(ScoredJob item) {
        PublicJobDetailView job = item.job();
        return new MatchedJob(
                job.jobId(),
                job.companyId(),
                job.companyName(),
                job.companyLogoUrl(),
                job.title(),
                job.employmentType().name(),
                job.city(),
                job.salaryMin(),
                job.salaryMax(),
                job.salaryDescription(),
                job.experienceLevel().name(),
                job.educationLevel().name(),
                job.tags(),
                excerpt(job.description()),
                excerpt(job.requirements()),
                excerpt(job.responsibilities()),
                job.urgent(),
                job.publishedAt(),
                job.expiresAt(),
                item.matchScore(),
                item.matchReasons(),
                item.matchedSkills(),
                item.missingPreferredSkills()
        );
    }

    private String excerpt(String value) {
        if (value == null) {
            return null;
        }
        int codePoints = value.codePointCount(0, value.length());
        if (codePoints <= 160) {
            return value;
        }
        return value.substring(0, value.offsetByCodePoints(0, 160));
    }

    private Interpretation interpretation(ParsedArguments arguments) {
        List<String> hardConstraints = new ArrayList<>();
        putDescription(hardConstraints, "城市", arguments.city());
        putDescription(
                hardConstraints,
                "最低薪资",
                arguments.salaryMin()
        );
        putDescription(
                hardConstraints,
                "最高薪资",
                arguments.salaryMax()
        );
        putDescription(hardConstraints, "企业", arguments.company());
        if (!arguments.requiredSkills().isEmpty()) {
            hardConstraints.add("必须技能："
                    + String.join("、", arguments.requiredSkills()));
        }
        List<String> preferences = new ArrayList<>();
        putDescription(preferences, "岗位方向", arguments.keywords());
        if (!arguments.preferredSkills().isEmpty()) {
            preferences.add("偏好技能："
                    + String.join("、", arguments.preferredSkills()));
        }
        String summary = preferences.isEmpty()
                ? "先应用明确条件，再按职位新鲜度稳定排序"
                : "偏好技能采用任一命中召回，并按多字段相关度排序";
        return new Interpretation(
                summary,
                List.copyOf(hardConstraints),
                List.copyOf(preferences),
                arguments.requiredSkills().isEmpty()
                        ? "ANY_PREFERENCE"
                        : "ALL_REQUIRED"
        );
    }

    private void putDescription(
            List<String> target,
            String label,
            Object value
    ) {
        if (value != null) {
            target.add(label + "：" + value);
        }
    }

    private Map<String, Object> filters(ParsedArguments arguments) {
        Map<String, Object> filters = new LinkedHashMap<>();
        put(filters, "keywords", arguments.keywords());
        put(filters, "city", arguments.city());
        if (!arguments.preferredSkills().isEmpty()) {
            filters.put(
                    "preferredSkills",
                    arguments.preferredSkills()
            );
        }
        if (!arguments.requiredSkills().isEmpty()) {
            filters.put("requiredSkills", arguments.requiredSkills());
        }
        put(filters, "salaryMin", arguments.salaryMin());
        put(filters, "salaryMax", arguments.salaryMax());
        put(filters, "education", arguments.education());
        if (arguments.education() != null) {
            put(
                    filters,
                    "educationMode",
                    arguments.educationMode().name()
            );
        }
        put(filters, "company", arguments.company());
        if (!arguments.employmentTypes().isEmpty()) {
            filters.put(
                    "employmentTypes",
                    arguments.employmentTypes()
            );
        }
        put(filters, "experience", arguments.experience());
        return Map.copyOf(filters);
    }

    private void validateShape(JsonNode arguments) {
        if (arguments == null || !arguments.isObject()) {
            throw new IllegalArgumentException("arguments");
        }
        Iterator<String> fields = arguments.fieldNames();
        while (fields.hasNext()) {
            if (!ALLOWED_ARGUMENTS.contains(fields.next())) {
                throw new IllegalArgumentException(
                        "unsupported argument"
                );
            }
        }
    }

    private ParsedArguments parseArguments(JsonNode arguments) {
        int page = integer(arguments, "page", 1);
        int size = integer(arguments, "size", 5);
        if (page < 1 || size < 1 || size > MAX_RESULT_SIZE) {
            throw new IllegalArgumentException("page");
        }
        List<String> preferredSkills = mergeSkills(
                stringList(arguments, "skills"),
                stringList(arguments, "preferredSkills")
        );
        return new ParsedArguments(
                text(arguments, "keywords"),
                text(arguments, "city"),
                preferredSkills,
                stringList(arguments, "requiredSkills"),
                optionalInteger(arguments, "salaryMin"),
                optionalInteger(arguments, "salaryMax"),
                education(text(arguments, "education")),
                educationMode(text(arguments, "educationMode")),
                text(arguments, "company"),
                enumList(arguments, "employmentTypes", Set.of(
                        "FULL_TIME",
                        "PART_TIME",
                        "INTERNSHIP",
                        "CAMPUS_FULL_TIME"
                )),
                experience(text(arguments, "experience")),
                page,
                size
        );
    }

    private List<String> mergeSkills(
            List<String> first,
            List<String> second
    ) {
        LinkedHashMap<String, String> merged =
                new LinkedHashMap<>();
        for (String value : first) {
            merged.putIfAbsent(normalize(value), value);
        }
        for (String value : second) {
            merged.putIfAbsent(normalize(value), value);
        }
        return List.copyOf(merged.values());
    }

    private List<String> keywordTerms(String keywords) {
        if (keywords == null) {
            return List.of();
        }
        LinkedHashMap<String, String> terms = new LinkedHashMap<>();
        for (String value : keywords.split("[\\s,，、/|]+")) {
            String term = value.trim();
            String normalized = normalize(term);
            if (!normalized.isEmpty()
                    && !GENERIC_TERMS.contains(normalized)) {
                terms.putIfAbsent(normalized, term);
            }
        }
        return List.copyOf(terms.values());
    }

    private List<String> aliases(String raw) {
        String normalized = normalize(raw);
        LinkedHashSet<String> values = new LinkedHashSet<>();
        values.add(normalized);
        if (normalized.contains("后端")
                || normalized.contains("backend")) {
            values.add("后端");
            values.add("服务端");
            values.add("backend");
        }
        if (normalized.contains("前端")
                || normalized.contains("frontend")) {
            values.add("前端");
            values.add("web");
            values.add("frontend");
        }
        if (normalized.contains("运维")
                || normalized.contains("devops")
                || normalized.equals("sre")) {
            values.add("运维");
            values.add("devops");
            values.add("sre");
        }
        if (normalized.equals("ai")
                || normalized.contains("人工智能")) {
            values.add("ai");
            values.add("人工智能");
            values.add("大模型");
        }
        return List.copyOf(values);
    }

    private boolean containsAny(String value, List<String> terms) {
        if (value == null) {
            return false;
        }
        String normalized = normalize(value);
        return terms.stream().anyMatch(normalized::contains);
    }

    private String normalize(String value) {
        return Normalizer.normalize(
                value,
                Normalizer.Form.NFKC
        ).trim().toLowerCase(Locale.ROOT);
    }

    private boolean hasSoftTerms(ParsedArguments arguments) {
        return !keywordTerms(arguments.keywords()).isEmpty()
                || !arguments.preferredSkills().isEmpty();
    }

    private String text(JsonNode arguments, String field) {
        JsonNode value = arguments.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw new IllegalArgumentException(field);
        }
        String normalized = value.asText().trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private List<String> stringList(
            JsonNode arguments,
            String field
    ) {
        JsonNode value = arguments.get(field);
        if (value == null || value.isNull()) {
            return List.of();
        }
        if (!value.isArray() || value.size() > 10) {
            throw new IllegalArgumentException(field);
        }
        LinkedHashMap<String, String> result =
                new LinkedHashMap<>();
        for (JsonNode item : value) {
            if (!item.isTextual() || item.asText().isBlank()) {
                throw new IllegalArgumentException(field);
            }
            String display = item.asText().trim();
            result.putIfAbsent(normalize(display), display);
        }
        return List.copyOf(result.values());
    }

    private List<String> enumList(
            JsonNode arguments,
            String field,
            Set<String> allowed
    ) {
        List<String> values = stringList(arguments, field).stream()
                .map(value -> value.toUpperCase(Locale.ROOT))
                .toList();
        if (!allowed.containsAll(values)) {
            throw new IllegalArgumentException(field);
        }
        return values;
    }

    private Integer optionalInteger(
            JsonNode arguments,
            String field
    ) {
        JsonNode value = arguments.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.canConvertToInt()) {
            throw new IllegalArgumentException(field);
        }
        return value.intValue();
    }

    private int integer(
            JsonNode arguments,
            String field,
            int fallback
    ) {
        Integer value = optionalInteger(arguments, field);
        return value == null ? fallback : value;
    }

    private String education(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.trim().toUpperCase(Locale.ROOT)) {
            case "不限", "ANY" -> null;
            case "大专", "COLLEGE" -> "COLLEGE";
            case "本科", "BACHELOR" -> "BACHELOR";
            case "硕士", "MASTER" -> "MASTER";
            case "博士", "DOCTORATE" -> "DOCTORATE";
            default -> throw new IllegalArgumentException("education");
        };
    }

    private EducationMode educationMode(String value) {
        if (value == null) {
            return EducationMode.EXACT;
        }
        try {
            return EducationMode.valueOf(
                    value.toUpperCase(Locale.ROOT)
            );
        }
        catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "educationMode",
                    exception
            );
        }
    }

    private String experience(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.toUpperCase(Locale.ROOT);
        if ("ANY".equals(normalized)) {
            return null;
        }
        if (!Set.of(
                "FRESH_GRADUATE",
                "LESS_THAN_ONE_YEAR",
                "ONE_TO_THREE_YEARS",
                "THREE_TO_FIVE_YEARS",
                "FIVE_PLUS_YEARS"
        ).contains(normalized)) {
            throw new IllegalArgumentException("experience");
        }
        return normalized;
    }

    private void put(
            Map<String, Object> target,
            String key,
            Object value
    ) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private String integerText(Integer value) {
        return value == null ? null : String.valueOf(value);
    }

    private enum EducationMode {
        EXACT,
        QUALIFIED
    }

    private record ParsedArguments(
            String keywords,
            String city,
            List<String> preferredSkills,
            List<String> requiredSkills,
            Integer salaryMin,
            Integer salaryMax,
            String education,
            EducationMode educationMode,
            String company,
            List<String> employmentTypes,
            String experience,
            int page,
            int size
    ) {
    }

    private record FieldMatch(
            int score,
            boolean requirements
    ) {
    }

    private record ScoredJob(
            PublicJobDetailView job,
            int matchScore,
            int semanticScore,
            int directionScore,
            List<String> matchReasons,
            List<String> matchedSkills,
            List<String> missingPreferredSkills
    ) {
    }

    public record MatchedJob(
            long jobId,
            long companyId,
            String companyName,
            String companyLogoUrl,
            String title,
            String employmentType,
            String city,
            Integer salaryMin,
            Integer salaryMax,
            String salaryDescription,
            String experienceLevel,
            String educationLevel,
            List<String> tags,
            String descriptionExcerpt,
            String requirementsExcerpt,
            String responsibilitiesExcerpt,
            boolean urgent,
            Instant publishedAt,
            Instant expiresAt,
            int matchScore,
            List<String> matchReasons,
            List<String> matchedSkills,
            List<String> missingPreferredSkills
    ) {
        public MatchedJob {
            tags = List.copyOf(tags);
            matchReasons = List.copyOf(matchReasons);
            matchedSkills = List.copyOf(matchedSkills);
            missingPreferredSkills =
                    List.copyOf(missingPreferredSkills);
        }
    }

    public record Interpretation(
            String summary,
            List<String> hardConstraints,
            List<String> preferences,
            String skillMode
    ) {
        public Interpretation {
            hardConstraints = List.copyOf(hardConstraints);
            preferences = List.copyOf(preferences);
        }
    }

    public record Relaxation(
            boolean applied,
            List<String> details
    ) {
        public Relaxation {
            details = List.copyOf(details);
        }
    }

    public record JobSearchData(
            Map<String, Object> filters,
            List<MatchedJob> items,
            int page,
            int size,
            long total,
            Interpretation interpretation,
            Relaxation relaxation
    ) {
        public JobSearchData {
            filters = Map.copyOf(filters);
            items = List.copyOf(items);
        }
    }
}
