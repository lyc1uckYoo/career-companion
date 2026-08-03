package com.careercompanion.rag.knowledge.search;

import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.rag.knowledge.access.KnowledgeAccessService;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.RankedChunk;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.RetrievalResult;
import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews.Citation;
import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews.Response;
import com.careercompanion.rag.nana.application.NanaConversationService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@Profile("identity")
public class KnowledgeQueryService {

    private final NanaConversationService conversationService;
    private final KnowledgeQueryUnderstandingService understandingService;
    private final KnowledgeHybridRetrievalService retrievalService;
    private final KnowledgeReranker reranker;
    private final KnowledgeAnswerService answerService;
    private final KnowledgeAccessService accessService;

    public KnowledgeQueryService(
            NanaConversationService conversationService,
            KnowledgeQueryUnderstandingService understandingService,
            KnowledgeHybridRetrievalService retrievalService,
            KnowledgeReranker reranker,
            KnowledgeAnswerService answerService,
            KnowledgeAccessService accessService
    ) {
        this.conversationService = conversationService;
        this.understandingService = understandingService;
        this.retrievalService = retrievalService;
        this.reranker = reranker;
        this.answerService = answerService;
        this.accessService = accessService;
    }

    public Response query(
            AuthenticatedPrincipal principal,
            String query,
            String conversationId,
            List<Long> knowledgeBaseIds,
            Integer requestedTopK
    ) {
        long started = System.nanoTime();
        List<Long> authorizedBaseIds = accessService.resolve(
                principal,
                knowledgeBaseIds
        );
        List<AiChatMessage> history =
                conversationId == null || conversationId.isBlank()
                        ? List.of()
                        : conversationService.context(
                                principal,
                                conversationId.trim()
                        );
        KnowledgeQueryPlan plan = understandingService.understand(
                query,
                history
        );
        int topK = requestedTopK == null ? 8 : requestedTopK;
        RetrievalResult retrieved = retrievalService.retrieve(
                plan,
                authorizedBaseIds,
                Math.max(topK, 12)
        );
        List<RankedChunk> reranked = reranker.rerank(
                plan,
                retrieved.chunks()
        ).stream().limit(Math.max(1, Math.min(topK, 12))).toList();
        List<Citation> citations = citations(reranked);
        String answer = answerService.answer(plan, citations);
        return new Response(
                answer,
                plan,
                citations,
                retrieved.channels(),
                Math.max(
                        0L,
                        (System.nanoTime() - started) / 1_000_000L
                )
        );
    }

    private List<Citation> citations(List<RankedChunk> chunks) {
        List<Citation> citations = new ArrayList<>();
        for (int index = 0; index < chunks.size(); index++) {
            RankedChunk chunk = chunks.get(index);
            citations.add(new Citation(
                    index + 1,
                    chunk.hit().chunkId(),
                    round(chunk.fusedScore()),
                    snippet(chunk.hit().content()),
                    chunk.hit().knowledgeBaseId(),
                    chunk.hit().knowledgeBaseName(),
                    chunk.hit().documentId(),
                    chunk.hit().documentVersionId(),
                    chunk.hit().chunkIndex(),
                    chunk.hit().documentName(),
                    chunk.hit().sourceUrl(),
                    chunk.channelScores()
            ));
        }
        return List.copyOf(citations);
    }

    private String snippet(String content) {
        String value = content == null ? "" : content.trim();
        int count = value.codePointCount(0, value.length());
        if (count <= 1200) {
            return value;
        }
        return value.substring(0, value.offsetByCodePoints(0, 1200)) + "…";
    }

    private double round(double value) {
        return Math.round(value * 10_000D) / 10_000D;
    }
}
