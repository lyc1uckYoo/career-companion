package com.careercompanion.rag.nana.tool;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

final class NanaToolSchemaValidator {

    private final ObjectMapper objectMapper;

    NanaToolSchemaValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    JsonNode parseSchema(String toolName, String rawSchema) {
        try {
            JsonNode schema = objectMapper.readTree(rawSchema);
            if (schema == null || !schema.isObject()) {
                throw new IllegalStateException(
                        "NaNa tool schema must be an object: "
                                + toolName
                );
            }
            return schema;
        }
        catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Invalid NaNa tool schema: " + toolName,
                    exception
            );
        }
    }

    Validation validate(
            JsonNode schema,
            String argumentsJson
    ) {
        JsonNode arguments;
        try {
            arguments = objectMapper.readTree(argumentsJson);
        }
        catch (JsonProcessingException exception) {
            return Validation.invalid("参数不是有效 JSON");
        }
        if (arguments == null) {
            return Validation.invalid("参数不能为空");
        }
        List<String> errors = new ArrayList<>();
        validateNode(arguments, schema, "$", errors);
        return errors.isEmpty()
                ? Validation.valid(arguments)
                : Validation.invalid(String.join("；", errors));
    }

    private void validateNode(
            JsonNode value,
            JsonNode schema,
            String path,
            List<String> errors
    ) {
        String type = schema.path("type").asText("");
        if (!type.isBlank() && !matchesType(value, type)) {
            errors.add(path + " 类型必须为 " + type);
            return;
        }
        validateEnum(value, schema, path, errors);
        if (value.isObject()) {
            validateObject(value, schema, path, errors);
        }
        else if (value.isArray()) {
            validateArray(value, schema, path, errors);
        }
        else if (value.isTextual()) {
            validateString(value, schema, path, errors);
        }
        else if (value.isNumber()) {
            validateNumber(value, schema, path, errors);
        }
    }

    private void validateObject(
            JsonNode value,
            JsonNode schema,
            String path,
            List<String> errors
    ) {
        JsonNode properties = schema.path("properties");
        Set<String> allowed = new HashSet<>();
        if (properties.isObject()) {
            properties.fieldNames().forEachRemaining(allowed::add);
        }
        JsonNode required = schema.path("required");
        if (required.isArray()) {
            for (JsonNode name : required) {
                if (name.isTextual()
                        && !value.has(name.asText())) {
                    errors.add(
                            path + "." + name.asText()
                                    + " 为必填参数"
                    );
                }
            }
        }
        boolean rejectUnknown =
                schema.path("additionalProperties").isBoolean()
                        && !schema.path("additionalProperties")
                        .asBoolean();
        Iterator<String> names = value.fieldNames();
        while (names.hasNext()) {
            String name = names.next();
            JsonNode propertySchema = properties.get(name);
            if (propertySchema == null) {
                if (rejectUnknown) {
                    errors.add(path + "." + name + " 不在参数 Schema 中");
                }
                continue;
            }
            validateNode(
                    value.get(name),
                    propertySchema,
                    path + "." + name,
                    errors
            );
        }
    }

    private void validateArray(
            JsonNode value,
            JsonNode schema,
            String path,
            List<String> errors
    ) {
        if (schema.has("minItems")
                && value.size() < schema.path("minItems").asInt()) {
            errors.add(path + " 元素数量过少");
        }
        if (schema.has("maxItems")
                && value.size() > schema.path("maxItems").asInt()) {
            errors.add(path + " 元素数量过多");
        }
        JsonNode itemSchema = schema.path("items");
        if (!itemSchema.isObject()) {
            return;
        }
        for (int index = 0; index < value.size(); index++) {
            validateNode(
                    value.get(index),
                    itemSchema,
                    path + "[" + index + "]",
                    errors
            );
        }
    }

    private void validateString(
            JsonNode value,
            JsonNode schema,
            String path,
            List<String> errors
    ) {
        int length = value.asText().codePointCount(
                0,
                value.asText().length()
        );
        if (schema.has("minLength")
                && length < schema.path("minLength").asInt()) {
            errors.add(path + " 长度过短");
        }
        if (schema.has("maxLength")
                && length > schema.path("maxLength").asInt()) {
            errors.add(path + " 长度过长");
        }
    }

    private void validateNumber(
            JsonNode value,
            JsonNode schema,
            String path,
            List<String> errors
    ) {
        if (schema.has("minimum")
                && value.decimalValue().compareTo(
                schema.path("minimum").decimalValue()
        ) < 0) {
            errors.add(path + " 小于允许的最小值");
        }
        if (schema.has("maximum")
                && value.decimalValue().compareTo(
                schema.path("maximum").decimalValue()
        ) > 0) {
            errors.add(path + " 超过允许的最大值");
        }
    }

    private void validateEnum(
            JsonNode value,
            JsonNode schema,
            String path,
            List<String> errors
    ) {
        JsonNode allowed = schema.path("enum");
        if (!allowed.isArray()) {
            return;
        }
        for (JsonNode item : allowed) {
            if (item.equals(value)) {
                return;
            }
        }
        errors.add(path + " 不在允许值范围内");
    }

    private boolean matchesType(JsonNode value, String type) {
        return switch (type) {
            case "object" -> value.isObject();
            case "array" -> value.isArray();
            case "string" -> value.isTextual();
            case "integer" -> value.isIntegralNumber();
            case "number" -> value.isNumber();
            case "boolean" -> value.isBoolean();
            case "null" -> value.isNull();
            default -> false;
        };
    }

    record Validation(
            boolean valid,
            JsonNode arguments,
            String error
    ) {
        static Validation valid(JsonNode arguments) {
            return new Validation(true, arguments, null);
        }

        static Validation invalid(String error) {
            return new Validation(false, null, error);
        }
    }
}
