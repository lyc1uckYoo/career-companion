package com.careercompanion.rag.knowledge.benchmark;

import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.Channel;

import java.util.EnumSet;

public enum KnowledgeBenchmarkMode {
    EXACT(EnumSet.of(Channel.EXACT), false),
    KEYWORD(EnumSet.of(Channel.KEYWORD), false),
    VECTOR(EnumSet.of(Channel.VECTOR), false),
    HYBRID(EnumSet.allOf(Channel.class), false),
    HYBRID_RERANK(EnumSet.allOf(Channel.class), true);

    private final EnumSet<Channel> channels;
    private final boolean rerank;

    KnowledgeBenchmarkMode(
            EnumSet<Channel> channels,
            boolean rerank
    ) {
        this.channels = EnumSet.copyOf(channels);
        this.rerank = rerank;
    }

    public EnumSet<Channel> channels() {
        return EnumSet.copyOf(channels);
    }

    public boolean rerank() {
        return rerank;
    }
}
