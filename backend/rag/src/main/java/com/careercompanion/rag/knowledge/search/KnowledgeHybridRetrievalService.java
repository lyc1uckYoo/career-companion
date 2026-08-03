package com.careercompanion.rag.knowledge.search;

import com.careercompanion.rag.knowledge.search.KnowledgeSearchMapper.SearchRow;
import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews.ChannelTrace;
import com.careercompanion.rag.knowledge.vector.EmbeddingGateway;
import com.careercompanion.rag.knowledge.vector.KnowledgeVectorStore;
import com.careercompanion.rag.knowledge.vector.KnowledgeVectorStore.VectorMatch;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

@Service
@Profile("identity")
public class KnowledgeHybridRetrievalService {

    private static final int CHANNEL_LIMIT = 30;
    private static final double RRF_K = 60D;
    private static final Map<String, Double> CHANNEL_WEIGHTS = Map.of(
            "EXACT", 1.0D,
            "KEYWORD", 0.85D,
            "VECTOR", 0.95D
    );

    private final KnowledgeSearchMapper mapper;
    private final EmbeddingGateway embeddingGateway;
    private final KnowledgeVectorStore vectorStore;
    private final Executor executor;

    public KnowledgeHybridRetrievalService(
            KnowledgeSearchMapper mapper,
            EmbeddingGateway embeddingGateway,
            KnowledgeVectorStore vectorStore,
            @Qualifier("knowledgeRetrievalExecutor") Executor executor
    ) {
        this.mapper = mapper;
        this.embeddingGateway = embeddingGateway;
        this.vectorStore = vectorStore;
        this.executor = executor;
    }

    public RetrievalResult retrieve(
            KnowledgeQueryPlan plan,
            List<Long> knowledgeBaseIds,
            int requestedTopK
    ) {
        return retrieve(
                plan,
                knowledgeBaseIds,
                requestedTopK,
                EnumSet.allOf(Channel.class)
        );
    }

    public RetrievalResult retrieve(
            KnowledgeQueryPlan plan,
            List<Long> knowledgeBaseIds,
            int requestedTopK,
            EnumSet<Channel> enabledChannels
    ) {
        if (knowledgeBaseIds == null || knowledgeBaseIds.isEmpty()) {
            return new RetrievalResult(List.of(), List.of());
        }
        if (enabledChannels == null || enabledChannels.isEmpty()) {
            return new RetrievalResult(List.of(), List.of());
        }
        int topK = Math.max(1, Math.min(requestedTopK, 20));
        EnumSet<Channel> selection = EnumSet.copyOf(enabledChannels);
        List<CompletableFuture<ChannelResult>> futures =
                java.util.Arrays.stream(Channel.values())
                        .filter(selection::contains)
                        .map(channel -> CompletableFuture.supplyAsync(
                                () -> runChannel(
                                        channel,
                                        () -> retrieveChannel(
                                                channel,
                                                plan,
                                                knowledgeBaseIds
                                        )
                                ),
                                executor
                        ))
                        .toList();
        List<ChannelResult> channels = futures.stream()
                .map(CompletableFuture::join)
                .toList();
        return new RetrievalResult(
                fuse(channels, topK),
                channels.stream().map(ChannelResult::trace).toList()
        );
    }

    private List<SearchHit> retrieveChannel(
            Channel channel,
            KnowledgeQueryPlan plan,
            List<Long> knowledgeBaseIds
    ) {
        return switch (channel) {
            case EXACT -> exact(plan, knowledgeBaseIds);
            case KEYWORD -> keyword(plan, knowledgeBaseIds);
            case VECTOR -> vector(plan, knowledgeBaseIds);
        };
    }

    private List<SearchHit> exact(
            KnowledgeQueryPlan plan,
            List<Long> knowledgeBaseIds
    ) {
        LinkedHashSet<String> phrases = new LinkedHashSet<>();
        phrases.add(plan.standaloneQuery());
        phrases.addAll(plan.subQuestions());
        phrases.addAll(plan.keywords());
        return collectRows(
                phrases.stream().limit(8)
                        .map(query -> mapper.exact(
                                query, knowledgeBaseIds, CHANNEL_LIMIT))
                        .toList()
        );
    }

    private List<SearchHit> keyword(
            KnowledgeQueryPlan plan,
            List<Long> knowledgeBaseIds
    ) {
        LinkedHashSet<String> queries = new LinkedHashSet<>();
        queries.add(String.join(" ", plan.keywords()));
        queries.addAll(plan.subQuestions());
        return collectRows(
                queries.stream().filter(value -> !value.isBlank()).limit(5)
                        .map(query -> mapper.keyword(
                                query, knowledgeBaseIds, CHANNEL_LIMIT))
                        .toList()
        );
    }

    private List<SearchHit> vector(
            KnowledgeQueryPlan plan,
            List<Long> knowledgeBaseIds
    ) {
        LinkedHashSet<String> querySet = new LinkedHashSet<>();
        querySet.add(plan.standaloneQuery());
        querySet.addAll(plan.subQuestions());
        List<String> queries = querySet.stream().limit(4).toList();
        List<float[]> vectors = embeddingGateway.embed(queries);
        List<VectorMatch> raw = new ArrayList<>();
        for (float[] vector : vectors) {
            raw.addAll(vectorStore.search(
                    vector,
                    knowledgeBaseIds,
                    CHANNEL_LIMIT
            ));
        }
        if (raw.isEmpty()) {
            return List.of();
        }
        List<String> ids = raw.stream().map(VectorMatch::chunkId)
                .distinct().toList();
        Map<String, SearchRow> active = new HashMap<>();
        for (int from = 0; from < ids.size(); from += 100) {
            List<String> batch = ids.subList(
                    from, Math.min(ids.size(), from + 100));
            mapper.activeByIds(batch, knowledgeBaseIds).forEach(
                    row -> active.put(row.chunkId(), row));
        }
        Map<String, SearchHit> best = new LinkedHashMap<>();
        for (VectorMatch match : raw) {
            SearchRow row = active.get(match.chunkId());
            if (row == null) {
                continue;
            }
            SearchHit candidate = hit(row, match.score());
            best.merge(
                    candidate.chunkId(),
                    candidate,
                    (left, right) ->
                            left.rawScore() >= right.rawScore() ? left : right
            );
        }
        return best.values().stream()
                .sorted(Comparator.comparingDouble(SearchHit::rawScore)
                        .reversed())
                .limit(CHANNEL_LIMIT)
                .toList();
    }

    private List<SearchHit> collectRows(List<List<SearchRow>> groups) {
        Map<String, SearchHit> best = new LinkedHashMap<>();
        for (List<SearchRow> rows : groups) {
            for (SearchRow row : rows) {
                SearchHit candidate = hit(row, row.score());
                best.merge(
                        candidate.chunkId(),
                        candidate,
                        (left, right) ->
                                left.rawScore() >= right.rawScore()
                                        ? left
                                        : right
                );
            }
        }
        return best.values().stream()
                .sorted(Comparator.comparingDouble(SearchHit::rawScore)
                        .reversed())
                .limit(CHANNEL_LIMIT)
                .toList();
    }

    private SearchHit hit(SearchRow row, double score) {
        return new SearchHit(
                row.chunkId(),
                score,
                row.content(),
                row.knowledgeBaseId(),
                row.knowledgeBaseName(),
                row.documentId(),
                row.documentVersionId(),
                row.chunkIndex(),
                row.documentName(),
                row.sourceUrl()
        );
    }

    private ChannelResult runChannel(
            Channel channel,
            Supplier<List<SearchHit>> action
    ) {
        long started = System.nanoTime();
        try {
            List<SearchHit> hits = action.get();
            return new ChannelResult(
                    channel,
                    hits,
                    new ChannelTrace(
                            channel.name(),
                            "SUCCEEDED",
                            hits.size(),
                            elapsed(started),
                            null
                    )
            );
        }
        catch (RuntimeException exception) {
            return new ChannelResult(
                    channel,
                    List.of(),
                    new ChannelTrace(
                            channel.name(),
                            "FAILED",
                            0,
                            elapsed(started),
                            exception.getClass().getSimpleName()
                    )
            );
        }
    }

    private List<RankedChunk> fuse(
            List<ChannelResult> channels,
            int topK
    ) {
        Map<String, Accumulator> accumulators = new LinkedHashMap<>();
        for (ChannelResult channel : channels) {
            double weight = CHANNEL_WEIGHTS.getOrDefault(
                    channel.channel().name(), 1D);
            double maxRaw = channel.hits().stream()
                    .mapToDouble(hit -> Math.max(0D, hit.rawScore()))
                    .max().orElse(1D);
            for (int index = 0; index < channel.hits().size(); index++) {
                SearchHit hit = channel.hits().get(index);
                Accumulator accumulator = accumulators.computeIfAbsent(
                        hit.chunkId(),
                        ignored -> new Accumulator(hit)
                );
                double normalized = maxRaw == 0D
                        ? 0D
                        : Math.max(0D, hit.rawScore()) / maxRaw;
                accumulator.fusedScore +=
                        weight / (RRF_K + index + 1D)
                                + weight * normalized * 0.01D;
                accumulator.channelScores.put(
                        channel.channel().name(),
                        normalized
                );
            }
        }
        double maxFused = accumulators.values().stream()
                .mapToDouble(value -> value.fusedScore)
                .max().orElse(1D);
        return accumulators.values().stream()
                .sorted(Comparator.comparingDouble(
                        (Accumulator value) -> value.fusedScore).reversed())
                .limit(topK)
                .map(value -> new RankedChunk(
                        value.hit,
                        maxFused == 0D ? 0D : value.fusedScore / maxFused,
                        Map.copyOf(value.channelScores)
                ))
                .toList();
    }

    private long elapsed(long started) {
        return Math.max(0L, (System.nanoTime() - started) / 1_000_000L);
    }

    private static final class Accumulator {
        private final SearchHit hit;
        private final Map<String, Double> channelScores =
                new LinkedHashMap<>();
        private double fusedScore;

        private Accumulator(SearchHit hit) {
            this.hit = hit;
        }
    }

    private record ChannelResult(
            Channel channel,
            List<SearchHit> hits,
            ChannelTrace trace
    ) {
    }

    public enum Channel {
        EXACT,
        KEYWORD,
        VECTOR
    }

    public record RetrievalResult(
            List<RankedChunk> chunks,
            List<ChannelTrace> channels
    ) {
        public RetrievalResult {
            chunks = List.copyOf(chunks);
            channels = List.copyOf(channels);
        }
    }

    public record RankedChunk(
            SearchHit hit,
            double fusedScore,
            Map<String, Double> channelScores
    ) {
        public RankedChunk {
            channelScores = Map.copyOf(channelScores);
        }
    }

    public record SearchHit(
            String chunkId,
            double rawScore,
            String content,
            long knowledgeBaseId,
            String knowledgeBaseName,
            long documentId,
            long documentVersionId,
            int chunkIndex,
            String documentName,
            String sourceUrl
    ) {
    }
}
