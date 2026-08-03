package com.careercompanion.rag.nana.tool;

import com.careercompanion.rag.nana.application.NanaIntentFrame;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NanaToolArgumentPolicyTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final NanaToolArgumentPolicy policy =
            new NanaToolArgumentPolicy(objectMapper);

    @Test
    void removesProfileFiltersAndPreservesOnlyExplicitNationwideSkills() throws Exception {
        NanaIntentFrame frame = new NanaIntentFrame(
                NanaIntentFrame.Intent.JOB_SEARCH,
                0.98,
                false,
                "查询全国 Java/Python 岗位",
                List.of(
                        slot(
                                "city",
                                List.of(),
                                NanaIntentFrame.Operation.CLEAR,
                                NanaIntentFrame.Source.USER_EXPLICIT,
                                NanaIntentFrame.Strength.HARD,
                                "全国"
                        ),
                        slot(
                                "skills",
                                List.of("Java", "Python"),
                                NanaIntentFrame.Operation.SET,
                                NanaIntentFrame.Source.USER_EXPLICIT,
                                NanaIntentFrame.Strength.PREFERENCE,
                                "Java/Python"
                        ),
                        slot(
                                "position",
                                List.of("Java", "Python"),
                                NanaIntentFrame.Operation.SET,
                                NanaIntentFrame.Source.USER_EXPLICIT,
                                NanaIntentFrame.Strength.CONTEXT,
                                "Java/Python岗位"
                        ),
                        slot(
                                "education",
                                List.of("BACHELOR"),
                                NanaIntentFrame.Operation.SET,
                                NanaIntentFrame.Source.PROFILE,
                                NanaIntentFrame.Strength.CONTEXT,
                                "简历"
                        )
                )
        );
        NanaToolCall proposed = new NanaToolCall(
                "call-1",
                "job_search",
                """
                {
                  "keywords":"Java 后端开发工程师",
                  "city":"上海",
                  "preferredSkills":[
                    "Java","Python","Spring Boot","MySQL","Redis","Vue3","Docker"
                  ],
                  "education":"BACHELOR",
                  "educationMode":"QUALIFIED",
                  "experience":"ONE_TO_THREE_YEARS",
                  "employmentTypes":["FULL_TIME"],
                  "size":5
                }
                """,
                "trace-1"
        );

        NanaToolCall reconciled = policy.reconcile(proposed, frame);
        JsonNode arguments = objectMapper.readTree(
                reconciled.argumentsJson()
        );

        assertThat(arguments.has("keywords")).isFalse();
        assertThat(arguments.has("city")).isFalse();
        assertThat(arguments.has("education")).isFalse();
        assertThat(arguments.has("educationMode")).isFalse();
        assertThat(arguments.has("experience")).isFalse();
        assertThat(arguments.has("employmentTypes")).isFalse();
        assertThat(arguments.path("preferredSkills"))
                .extracting(JsonNode::asText)
                .containsExactly("Java", "Python");
        assertThat(arguments.path("size").asInt()).isEqualTo(5);
    }

    @Test
    void allowsEducationOnlyWhenUserExplicitlyRequestsIt() throws Exception {
        NanaIntentFrame frame = new NanaIntentFrame(
                NanaIntentFrame.Intent.JOB_SEARCH,
                0.95,
                false,
                "只看学历要求为本科的 Java 岗位",
                List.of(
                        slot(
                                "education",
                                List.of("BACHELOR"),
                                NanaIntentFrame.Operation.SET,
                                NanaIntentFrame.Source.USER_EXPLICIT,
                                NanaIntentFrame.Strength.HARD,
                                "只看学历要求为本科"
                        ),
                        slot(
                                "skills",
                                List.of("Java"),
                                NanaIntentFrame.Operation.SET,
                                NanaIntentFrame.Source.USER_EXPLICIT,
                                NanaIntentFrame.Strength.PREFERENCE,
                                "Java"
                        )
                )
        );

        NanaToolCall reconciled = policy.reconcile(
                new NanaToolCall(
                        "call-2",
                        "job_search",
                        "{\"education\":\"MASTER\",\"size\":5}",
                        "trace-2"
                ),
                frame
        );
        JsonNode arguments = objectMapper.readTree(
                reconciled.argumentsJson()
        );

        assertThat(arguments.path("education").asText())
                .isEqualTo("BACHELOR");
        assertThat(arguments.path("educationMode").asText())
                .isEqualTo("EXACT");
        assertThat(arguments.path("preferredSkills"))
                .extracting(JsonNode::asText)
                .containsExactly("Java");
    }

    @Test
    void inheritedSkillsReplaceModelInventedDirectionOnFollowUp() throws Exception {
        NanaIntentFrame frame = new NanaIntentFrame(
                NanaIntentFrame.Intent.JOB_SEARCH,
                0.93,
                false,
                "只看上海，沿用刚才技能",
                List.of(
                        slot(
                                "city",
                                List.of("上海"),
                                NanaIntentFrame.Operation.SET,
                                NanaIntentFrame.Source.USER_EXPLICIT,
                                NanaIntentFrame.Strength.HARD,
                                "只看上海"
                        ),
                        slot(
                                "skills",
                                List.of("Java", "Python"),
                                NanaIntentFrame.Operation.KEEP,
                                NanaIntentFrame.Source.CONVERSATION,
                                NanaIntentFrame.Strength.CONTEXT,
                                "Java/Python"
                        )
                )
        );

        NanaToolCall reconciled = policy.reconcile(
                new NanaToolCall(
                        "call-3",
                        "job_search",
                        """
                        {"city":"上海","keywords":"Java/Python开发",
                        "preferredSkills":["Java","Python"],"size":5}
                        """,
                        "trace-3"
                ),
                frame
        );
        JsonNode arguments = objectMapper.readTree(
                reconciled.argumentsJson()
        );

        assertThat(arguments.path("city").asText()).isEqualTo("上海");
        assertThat(arguments.has("keywords")).isFalse();
        assertThat(arguments.path("preferredSkills"))
                .extracting(JsonNode::asText)
                .containsExactly("Java", "Python");
    }

    @Test
    void derivesExplicitJobDirectionForDirectAndMixedRequests() throws Exception {
        for (String goal : List.of(
                "找上海的 Java 后端岗位",
                "先查知识库里的简历项目写法，再找上海 Java 后端岗位"
        )) {
            NanaIntentFrame frame = new NanaIntentFrame(
                    NanaIntentFrame.Intent.JOB_SEARCH,
                    0.96,
                    false,
                    goal,
                    List.of(
                            slot(
                                    "city",
                                    List.of("上海"),
                                    NanaIntentFrame.Operation.SET,
                                    NanaIntentFrame.Source.USER_EXPLICIT,
                                    NanaIntentFrame.Strength.HARD,
                                    "上海"
                            ),
                            slot(
                                    "skills",
                                    List.of("Java"),
                                    NanaIntentFrame.Operation.SET,
                                    NanaIntentFrame.Source.USER_EXPLICIT,
                                    NanaIntentFrame.Strength.PREFERENCE,
                                    "Java"
                            ),
                            slot(
                                    "position",
                                    List.of("后端开发"),
                                    NanaIntentFrame.Operation.SET,
                                    NanaIntentFrame.Source.MODEL_INFERENCE,
                                    NanaIntentFrame.Strength.CONTEXT,
                                    "模型改写"
                            )
                    )
            );

            NanaToolCall reconciled = policy.reconcile(
                    new NanaToolCall(
                            "call-job",
                            "job_search",
                            """
                            {"city":"上海","preferredSkills":["Java"],"size":5}
                            """,
                            "trace-job"
                    ),
                    frame
            );
            JsonNode arguments = objectMapper.readTree(
                    reconciled.argumentsJson()
            );

            assertThat(arguments.path("keywords").asText())
                    .as(goal)
                    .isEqualTo("Java 后端");
        }
    }

    @Test
    void canonicalizesKnowledgeQueryAndRemovesUnrequestedTopK() throws Exception {
        NanaIntentFrame frame = new NanaIntentFrame(
                NanaIntentFrame.Intent.KNOWLEDGE_QUERY,
                0.95,
                false,
                "根据知识库说明，投递后修改简历会覆盖历史快照吗？",
                List.of()
        );

        NanaToolCall reconciled = policy.reconcile(
                new NanaToolCall(
                        "call-knowledge",
                        "knowledge_search",
                        """
                        {
                          "query":"投递之后改简历是否覆盖以前的快照？",
                          "topK":8
                        }
                        """,
                        "trace-knowledge"
                ),
                frame
        );
        JsonNode arguments = objectMapper.readTree(
                reconciled.argumentsJson()
        );

        assertThat(arguments.path("query").asText())
                .isEqualTo("投递后修改简历会覆盖历史快照吗？");
        assertThat(arguments.has("topK")).isFalse();
    }

    @Test
    void preservesKnowledgeMeaningInsteadOfMappingPilotPhrases()
            throws Exception {
        assertThat(knowledgeQuery("根据知识库，用户协议服务范围"))
                .isEqualTo("用户协议服务范围");
        assertThat(knowledgeQuery("查询一个已删除的知识库文档"))
                .isEqualTo("查询一个已删除的知识库文档");
        assertThat(knowledgeQuery("请从手册中确认企业账号注销规则"))
                .isEqualTo("确认企业账号注销规则");
    }

    @Test
    void removesUnrequestedMcpLimit() throws Exception {
        NanaIntentFrame frame = new NanaIntentFrame(
                NanaIntentFrame.Intent.MCP_ACTION,
                0.97,
                false,
                "通过 MCP 查上海公开职位市场快照",
                List.of()
        );

        NanaToolCall reconciled = policy.reconcile(
                new NanaToolCall(
                        "call-mcp",
                        "mcp_career_career_job_market_snapshot",
                        "{\"city\":\"上海\",\"limit\":10}",
                        "trace-mcp"
                ),
                frame
        );
        JsonNode arguments = objectMapper.readTree(
                reconciled.argumentsJson()
        );

        assertThat(arguments.path("city").asText()).isEqualTo("上海");
        assertThat(arguments.has("limit")).isFalse();
    }

    private String knowledgeQuery(String goal) throws Exception {
        NanaToolCall reconciled = policy.reconcile(
                new NanaToolCall(
                        "call-knowledge",
                        "knowledge_search",
                        "{\"query\":\"模型改写\"}",
                        "trace-knowledge"
                ),
                new NanaIntentFrame(
                        NanaIntentFrame.Intent.KNOWLEDGE_QUERY,
                        0.95,
                        false,
                        goal,
                        List.of()
                )
        );
        return objectMapper.readTree(reconciled.argumentsJson())
                .path("query")
                .asText();
    }

    private NanaIntentFrame.Slot slot(
            String key,
            List<String> values,
            NanaIntentFrame.Operation operation,
            NanaIntentFrame.Source source,
            NanaIntentFrame.Strength strength,
            String evidence
    ) {
        return new NanaIntentFrame.Slot(
                key,
                values,
                operation,
                source,
                strength,
                evidence
        );
    }
}
