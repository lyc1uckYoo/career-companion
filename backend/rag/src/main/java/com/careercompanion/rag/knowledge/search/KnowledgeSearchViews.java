package com.careercompanion.rag.knowledge.search;

import java.util.List;
import java.util.Map;

public final class KnowledgeSearchViews {

    private KnowledgeSearchViews() {
    }

    public record Response(
            String answer,
            KnowledgeQueryPlan queryPlan,
            List<Citation> citations,
            List<ChannelTrace> channels,
            long elapsedMs
    ) {
        public Response {
            citations = List.copyOf(citations);
            channels = List.copyOf(channels);
        }
    }

    public record Citation(
            int citationNumber,
            String chunkId,
            double score,
            String snippet,
            long knowledgeBaseId,
            String knowledgeBaseName,
            long documentId,
            long documentVersionId,
            int chunkIndex,
            String documentName,
            String sourceUrl,
            Map<String, Double> channelScores
    ) {
        public Citation {
            channelScores = Map.copyOf(channelScores);
        }
    }

    public record ChannelTrace(
            String channel,
            String status,
            int hitCount,
            long elapsedMs,
            String error
    ) {
    }
}
