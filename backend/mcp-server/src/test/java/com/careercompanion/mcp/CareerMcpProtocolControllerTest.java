package com.careercompanion.mcp;

import com.careercompanion.recruitment.job.publicview.application.PublicJobPageView;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQueryService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CareerMcpProtocolControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PublicJobQueryService jobQueryService =
            mock(PublicJobQueryService.class);
    private final HttpServletRequest servletRequest =
            mock(HttpServletRequest.class);
    private CareerMcpProtocolController controller;

    @BeforeEach
    void setUp() {
        when(servletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
        when(jobQueryService.list(any())).thenReturn(
                new PublicJobPageView(List.of(), 1, 5, 12)
        );
        controller = new CareerMcpProtocolController(
                objectMapper,
                jobQueryService,
                "",
                true
        );
    }

    @Test
    void rejectsLoopbackWhenTokenIsMissingAndLocalBypassIsDisabled() {
        controller = new CareerMcpProtocolController(
                objectMapper,
                jobQueryService,
                "",
                false
        );

        ResponseEntity<JsonNode> response = call(
                1,
                "initialize",
                """
                {"protocolVersion":"2025-11-25","capabilities":{},
                 "clientInfo":{"name":"test","version":"1"}}
                """,
                null
        );

        assertThat(response.getStatusCode().value()).isEqualTo(401);
        assertThat(response.getBody().path("error").path("code").asInt())
                .isEqualTo(-32001);
    }

    @Test
    void exposesCompleteLifecycleToolsResourcesAndPrompts() {
        JsonNode initialized = result(call(
                1,
                "initialize",
                """
                {"protocolVersion":"2025-11-25","capabilities":{},
                 "clientInfo":{"name":"test","version":"1"}}
                """,
                null
        ));
        assertThat(initialized.path("protocolVersion").asText())
                .isEqualTo("2025-11-25");
        assertThat(initialized.path("capabilities").has("tools")).isTrue();
        assertThat(initialized.path("capabilities").has("resources")).isTrue();
        assertThat(initialized.path("capabilities").has("prompts")).isTrue();

        assertThat(result(call(
                2, "tools/list", "{}", "2025-11-25"
        )).path("tools").get(0).path("name").asText())
                .isEqualTo("career_job_market_snapshot");
        assertThat(result(call(
                3, "resources/list", "{}", "2025-11-25"
        )).path("resources").get(0).path("uri").asText())
                .isEqualTo("career://job-market/usage-guide");
        assertThat(result(call(
                4, "prompts/list", "{}", "2025-11-25"
        )).path("prompts").get(0).path("name").asText())
                .isEqualTo("career_market_analysis");
    }

    @Test
    void callsRealReadOnlyRecruitmentCapabilityThroughJsonRpc() {
        JsonNode result = result(call(
                5,
                "tools/call",
                """
                {"name":"career_job_market_snapshot",
                 "arguments":{"city":"上海","skills":["Java"],"limit":5}}
                """,
                "2025-11-25"
        ));

        assertThat(result.path("isError").asBoolean()).isFalse();
        assertThat(result.at("/structuredContent/total").asLong())
                .isEqualTo(12);
        assertThat(result.at("/structuredContent/city").asText())
                .isEqualTo("上海");
    }

    private ResponseEntity<JsonNode> call(
            int id,
            String method,
            String params,
            String protocolVersion
    ) {
        try {
            JsonNode request = objectMapper.readTree("""
                    {"jsonrpc":"2.0","id":%d,"method":"%s","params":%s}
                    """.formatted(id, method, params));
            return controller.post(
                    request,
                    protocolVersion,
                    null,
                    null,
                    servletRequest
            );
        }
        catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }

    private JsonNode result(ResponseEntity<JsonNode> response) {
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().has("error")).isFalse();
        return response.getBody().path("result");
    }
}
