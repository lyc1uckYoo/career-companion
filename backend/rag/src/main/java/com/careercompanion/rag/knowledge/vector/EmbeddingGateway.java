package com.careercompanion.rag.knowledge.vector;

import java.util.List;

public interface EmbeddingGateway {

    List<float[]> embed(List<String> texts);
}
