package com.careercompanion.ai;

public interface AiStreamListener {

    void onReasoning(String delta);

    void onContent(String delta);
}
