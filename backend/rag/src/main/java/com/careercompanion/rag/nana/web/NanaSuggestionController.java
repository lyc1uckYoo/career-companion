package com.careercompanion.rag.nana.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.rag.nana.tool.NanaToolService;
import com.careercompanion.rag.nana.tool.NanaToolSuggestion;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/nana/suggestions")
@RequirePermission(Permission.IDENTITY_SELF_READ)
@Profile("identity")
public class NanaSuggestionController {

    private final NanaToolService toolService;

    public NanaSuggestionController(NanaToolService toolService) {
        this.toolService = toolService;
    }

    @GetMapping
    public NanaApiResponse<SuggestionList> opening() {
        return NanaApiResponse.success(
                new SuggestionList(toolService.suggestions(
                        PrincipalContext.require(),
                        List.of()
                )),
                UUID.randomUUID().toString()
        );
    }

    public record SuggestionList(List<NanaToolSuggestion> items) {
        public SuggestionList {
            items = List.copyOf(items);
        }
    }
}
