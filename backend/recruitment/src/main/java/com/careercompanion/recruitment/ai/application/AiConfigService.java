package com.careercompanion.recruitment.ai.application;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiClient;
import com.careercompanion.ai.AiClientException;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiStreamCancelledException;
import com.careercompanion.ai.AiStreamListener;
import com.careercompanion.ai.AiStreamOptions;
import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.recruitment.ai.persistence.AiModelConfigMapper;
import com.careercompanion.recruitment.ai.persistence.AiModelConfigMapper.ModelRow;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.Locale;
import java.util.List;
import java.util.Set;

@Service
@Profile("identity")
public class AiConfigService {

    private static final Set<String> PROVIDERS =
            Set.of("bailian", "volcengine");

    private final AiModelConfigMapper mapper;
    private final ApiKeyCipher cipher;
    private final AiClient client;
    private final AiProperties properties;

    public AiConfigService(
            AiModelConfigMapper mapper,
            ApiKeyCipher cipher,
            AiClient client,
            AiProperties properties
    ) {
        this.mapper = mapper;
        this.cipher = cipher;
        this.client = client;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public AiViews.Configuration configuration() {
        var models = mapper.findAll().stream().map(this::view).toList();
        String currentProvider = models.stream()
                .filter(AiViews.ModelConfig::current)
                .map(AiViews.ModelConfig::provider)
                .findFirst()
                .orElse(null);
        return new AiViews.Configuration(currentProvider, models);
    }

    @Transactional
    public AiViews.ModelConfig save(
            String providerValue,
            String modelNameValue,
            String baseUrlValue,
            String apiKey,
            boolean enabled
    ) {
        String provider = normalizeProvider(providerValue);
        String modelName = normalizeRequired(modelNameValue, 100);
        String baseUrl = normalizeBaseUrl(baseUrlValue);
        String encryptedKey = apiKey == null || apiKey.isBlank()
                ? null
                : cipher.encrypt(apiKey.trim());

        mapper.lockAll();
        ModelRow existing = mapper.findByProviderAndModel(provider, modelName);
        if (enabled
                && encryptedKey == null
                && !hasAvailableKey(provider, existing)) {
            throw AiException.validation();
        }

        if (existing == null) {
            mapper.insert(provider, modelName, baseUrl, encryptedKey, enabled);
            existing = mapper.findByProviderAndModel(provider, modelName);
        }
        else {
            if (existing.isCurrent()) {
                mapper.clearCurrent();
            }
            if (mapper.update(
                    existing.id(),
                    baseUrl,
                    encryptedKey,
                    enabled
            ) != 1) {
                throw AiException.modelNotFound();
            }
        }

        if (enabled) {
            mapper.clearCurrent();
            if (mapper.setCurrent(existing.id()) != 1) {
                throw AiException.modelNotFound();
            }
        }
        return view(mapper.findByProviderAndModel(provider, modelName));
    }

    @Transactional(readOnly = true)
    public AiViews.TestResult test(
            String providerValue,
            String modelNameValue,
            String messageValue
    ) {
        String provider = normalizeProvider(providerValue);
        String modelName = normalizeRequired(modelNameValue, 100);
        String message = messageValue == null || messageValue.isBlank()
                ? "你好，这是一条测试调用，请用一句话确认连接正常。"
                : messageValue.trim();
        if (message.codePointCount(0, message.length()) > 1000) {
            throw AiException.validation();
        }
        ModelRow row = mapper.findByProviderAndModel(provider, modelName);
        AiCallConfig config = callConfig(row);
        long started = System.nanoTime();
        String result = generate(config, message);
        return new AiViews.TestResult(
                result,
                Math.max(0L, (System.nanoTime() - started) / 1_000_000L)
        );
    }

    @Transactional(readOnly = true)
    public AiCallConfig currentConfig() {
        ModelRow row = mapper.findCurrent();
        if (row == null) {
            throw AiException.modelNotConfigured();
        }
        return callConfig(row);
    }

    @Transactional
    public void activateEnvironmentProviderIfAvailable() {
        mapper.lockAll();
        if (mapper.findCurrent() != null) {
            return;
        }
        if (!blank(properties.getVolcengineApiKey())) {
            activateEnvironmentModel(
                    "volcengine", "doubao-seed-2.1-turbo");
            return;
        }
        if (!blank(properties.getBailianApiKey())) {
            activateEnvironmentModel("bailian", "qwen3.7-flash");
        }
    }

    private void activateEnvironmentModel(
            String provider,
            String modelName
    ) {
        ModelRow model = mapper.findByProviderAndModel(provider, modelName);
        if (model == null) {
            throw AiException.modelNotFound();
        }
        if (mapper.update(
                model.id(),
                model.baseUrl(),
                null,
                true
        ) != 1) {
            throw AiException.modelNotFound();
        }
        mapper.clearCurrent();
        if (mapper.setCurrent(model.id()) != 1) {
            throw AiException.modelNotFound();
        }
    }

    public String generate(AiCallConfig config, String prompt) {
        try {
            return client.generate(config, prompt);
        }
        catch (AiClientException exception) {
            throw AiException.unavailable();
        }
    }

    public AiToolSelection selectTool(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            AiStreamCancellation cancellation
    ) {
        try {
            return client.selectTool(
                    config,
                    messages,
                    tools,
                    cancellation
            );
        }
        catch (AiStreamCancelledException exception) {
            throw exception;
        }
        catch (AiClientException exception) {
            throw AiException.unavailable();
        }
    }

    public List<AiToolSelection> selectTools(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            AiStreamCancellation cancellation
    ) {
        try {
            return client.selectTools(
                    config,
                    messages,
                    tools,
                    cancellation
            );
        }
        catch (AiStreamCancelledException exception) {
            throw exception;
        }
        catch (AiClientException exception) {
            throw AiException.unavailable();
        }
    }

    public AiToolSelection selectTool(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            String requiredToolName,
            int maxTokens,
            AiStreamCancellation cancellation
    ) {
        try {
            return client.selectTool(
                    config,
                    messages,
                    tools,
                    requiredToolName,
                    maxTokens,
                    cancellation
            );
        }
        catch (AiStreamCancelledException exception) {
            throw exception;
        }
        catch (AiClientException exception) {
            throw AiException.unavailable();
        }
    }

    public void stream(
            AiCallConfig config,
            List<AiChatMessage> messages,
            boolean deepThinking,
            AiStreamCancellation cancellation,
            AiStreamListener listener
    ) {
        try {
            client.stream(
                    config,
                    messages,
                    deepThinking,
                    cancellation,
                    listener
            );
        }
        catch (AiStreamCancelledException exception) {
            throw exception;
        }
        catch (AiClientException exception) {
            throw AiException.unavailable();
        }
    }

    public void stream(
            AiCallConfig config,
            List<AiChatMessage> messages,
            AiStreamOptions options,
            AiStreamCancellation cancellation,
            AiStreamListener listener
    ) {
        try {
            client.stream(
                    config,
                    messages,
                    options,
                    cancellation,
                    listener
            );
        }
        catch (AiStreamCancelledException exception) {
            throw exception;
        }
        catch (AiClientException exception) {
            throw AiException.unavailable();
        }
    }

    private AiCallConfig callConfig(ModelRow row) {
        if (row == null) {
            throw AiException.modelNotFound();
        }
        return new AiCallConfig(
                row.provider(),
                row.modelName(),
                row.baseUrl(),
                resolveApiKey(row)
        );
    }

    private AiViews.ModelConfig view(ModelRow row) {
        return new AiViews.ModelConfig(
                row.id(),
                row.provider(),
                row.modelName(),
                row.baseUrl(),
                hasAvailableKey(row.provider(), row),
                row.enabled(),
                row.isCurrent(),
                row.createdAt(),
                row.updatedAt()
        );
    }

    private String resolveApiKey(ModelRow row) {
        if (!blank(row.apiKeyCiphertext())) {
            return cipher.decrypt(row.apiKeyCiphertext());
        }
        String environmentKey = environmentApiKey(row.provider());
        if (!blank(environmentKey)) {
            return environmentKey.trim();
        }
        throw AiException.modelNotConfigured();
    }

    private boolean hasAvailableKey(String provider, ModelRow row) {
        return (row != null && !blank(row.apiKeyCiphertext()))
                || !blank(environmentApiKey(provider));
    }

    private String environmentApiKey(String provider) {
        return switch (provider) {
            case "bailian" -> properties.getBailianApiKey();
            case "volcengine" -> properties.getVolcengineApiKey();
            default -> "";
        };
    }

    private String normalizeProvider(String value) {
        String provider = normalizeRequired(value, 32).toLowerCase(Locale.ROOT);
        if (!PROVIDERS.contains(provider)) {
            throw AiException.validation();
        }
        return provider;
    }

    private String normalizeBaseUrl(String value) {
        String baseUrl = normalizeRequired(value, 500);
        try {
            URI uri = URI.create(baseUrl);
            if (uri.getHost() == null
                    || (!"http".equalsIgnoreCase(uri.getScheme())
                    && !"https".equalsIgnoreCase(uri.getScheme()))) {
                throw AiException.validation();
            }
        }
        catch (IllegalArgumentException exception) {
            throw AiException.validation();
        }
        return baseUrl;
    }

    private String normalizeRequired(String value, int maxCodePoints) {
        if (value == null) {
            throw AiException.validation();
        }
        String normalized = value.trim();
        if (normalized.isEmpty()
                || normalized.codePointCount(0, normalized.length()) > maxCodePoints) {
            throw AiException.validation();
        }
        return normalized;
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
