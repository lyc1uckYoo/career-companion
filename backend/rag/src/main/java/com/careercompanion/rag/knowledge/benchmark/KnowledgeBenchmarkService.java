package com.careercompanion.rag.knowledge.benchmark;

import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.rag.knowledge.access.KnowledgeAccessService;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.RankedChunk;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.RetrievalResult;
import com.careercompanion.rag.knowledge.search.KnowledgeQueryPlan;
import com.careercompanion.rag.knowledge.search.KnowledgeQueryUnderstandingService;
import com.careercompanion.rag.knowledge.search.KnowledgeReranker;
import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews.ChannelTrace;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@Profile("benchmark")
public class KnowledgeBenchmarkService {

    private static final int MAX_HISTORY_MESSAGES = 12;

    private final KnowledgeQueryUnderstandingService understandingService;
    private final KnowledgeHybridRetrievalService retrievalService;
    private final KnowledgeReranker reranker;
    private final KnowledgeAccessService accessService;

    public KnowledgeBenchmarkService(
            KnowledgeQueryUnderstandingService understandingService,
            KnowledgeHybridRetrievalService retrievalService,
            KnowledgeReranker reranker,
            KnowledgeAccessService accessService
    ) {
        this.understandingService = understandingService;
        this.retrievalService = retrievalService;
        this.reranker = reranker;
        this.accessService = accessService;
    }

    public Response evaluate(
            AuthenticatedPrincipal principal,
            Request request
    ) {
        if (principal == null) {
            throw new IllegalArgumentException("principal is required");
        }
        if (request == null || request.query() == null
                || request.query().isBlank()) {
            throw new IllegalArgumentException("query is required");
        }
        long started = System.nanoTime();
        List<Long> authorizedBaseIds = accessService.resolve(
                principal,
                request.knowledgeBaseIds()
        );
        KnowledgeQueryPlan queryPlan = understandingService.understand(
                request.query().trim(),
                history(request.history())
        );
        int topK = Math.max(1, Math.min(request.topK(), 12));
        int retrievalLimit = request.mode().rerank()
                ? Math.max(topK, 12)
                : topK;
        RetrievalResult retrieved = retrievalService.retrieve(
                queryPlan,
                authorizedBaseIds,
                retrievalLimit,
                request.mode().channels()
        );
        List<RankedChunk> ranked = request.mode().rerank()
                ? reranker.rerank(queryPlan, retrieved.chunks())
                : retrieved.chunks();
        List<Chunk> chunks = ranked.stream()
                .limit(topK)
                .map(this::chunk)
                .toList();
        return new Response(
                queryPlan,
                chunks,
                retrieved.channels(),
                Math.max(
                        0L,
                        (System.nanoTime() - started) / 1_000_000L
                )
        );
    }

    private List<AiChatMessage> history(List<AiChatMessage> history) {
        if (history == null || history.isEmpty()) {
            return List.of();
        }
        int from = Math.max(0, history.size() - MAX_HISTORY_MESSAGES);
        return List.copyOf(history.subList(from, history.size()));
    }

    private Chunk chunk(RankedChunk ranked) {
        var hit = ranked.hit();
        return new Chunk(
                hit.chunkId(),
                ranked.fusedScore(),
                hit.content(),
                hit.knowledgeBaseId(),
                hit.knowledgeBaseName(),
                hit.documentId(),
                hit.documentVersionId(),
                hit.chunkIndex(),
                hit.documentName(),
                hit.sourceUrl(),
                ranked.channelScores()
        );
    }

    public record Request(
            @NotBlank @Size(max = 1000) String query,
            @Size(max = 50) List<Long> knowledgeBaseIds,
            @Min(1) @Max(12) int topK,
            @NotNull KnowledgeBenchmarkMode mode,
            @Size(max = MAX_HISTORY_MESSAGES) List<AiChatMessage> history
    ) {
        public Request {
            knowledgeBaseIds = knowledgeBaseIds == null
                    ? List.of()
                    : List.copyOf(knowledgeBaseIds);
            history = history == null ? List.of() : List.copyOf(history);
        }
    }

    public record Response(
            KnowledgeQueryPlan queryPlan,
            List<Chunk> chunks,
            List<ChannelTrace> channels,
            long elapsedMs
    ) {
        public Response {
            chunks = List.copyOf(chunks);
            channels = List.copyOf(channels);
        }
    }

    public record Chunk(
            String chunkId,
            double score,
            String content,
            long knowledgeBaseId,
            String knowledgeBaseName,
            long documentId,
            long documentVersionId,
            int chunkIndex,
            String documentName,
            String sourceUrl,
            Map<String, Double> channelScores
    ) {
        public Chunk {
            channelScores = Map.copyOf(channelScores);
        }
    }
}
