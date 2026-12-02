package com.example.oasmockserverapi.services;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.example.oasmockserverapi.common.exceptions.SampleUnavailableException;
import com.example.oasmockserverapi.model.Operation;
import com.example.oasmockserverapi.model.OperationPayload;
import com.example.oasmockserverapi.model.PayloadKind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.core.util.Json31;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;

public final class PayloadExtractor {

    private static final int MAX_DEPTH = 32;

    private PayloadExtractor() {
    }

    public static void addPayloads(OpenAPI api, io.swagger.v3.oas.models.Operation source, Operation target) {
        boolean openApi31 = api.getOpenapi() != null && api.getOpenapi().startsWith("3.1.");
        JsonNode document = openApi31 ? Json31.mapper().valueToTree(api) : Json.mapper().valueToTree(api);
        RequestBody request = source.getRequestBody();
        if (request != null) {
            request = resolveRequest(api, request);
            addContent(document, target, PayloadKind.REQUEST, null, request.getContent(), openApi31);
        }
        if (source.getResponses() != null) {
            source.getResponses().forEach((status, response) ->
                    addContent(document, target, PayloadKind.RESPONSE, status,
                            resolveResponse(api, response).getContent(), openApi31));
        }
    }

    private static RequestBody resolveRequest(OpenAPI api, RequestBody body) {
        Set<String> seen = new HashSet<>();
        while (body.get$ref() != null) {
            String ref = body.get$ref();
            String name = componentName(ref, "#/components/requestBodies/", seen);
            if (api.getComponents() == null || api.getComponents().getRequestBodies() == null
                    || (body = api.getComponents().getRequestBodies().get(name)) == null) {
                throw new IllegalArgumentException("Request body reference not found: " + ref);
            }
        }
        return body;
    }

    private static ApiResponse resolveResponse(OpenAPI api, ApiResponse response) {
        Set<String> seen = new HashSet<>();
        while (response.get$ref() != null) {
            String ref = response.get$ref();
            String name = componentName(ref, "#/components/responses/", seen);
            if (api.getComponents() == null || api.getComponents().getResponses() == null
                    || (response = api.getComponents().getResponses().get(name)) == null) {
                throw new IllegalArgumentException("Response reference not found: " + ref);
            }
        }
        return response;
    }

    private static String componentName(String ref, String prefix, Set<String> seen) {
        if (!ref.startsWith(prefix) || !seen.add(ref)) {
            throw new IllegalArgumentException("Unsupported or cyclic payload reference: " + ref);
        }
        String fragment = java.net.URI.create(ref).getFragment();
        String[] parts = fragment.split("/", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Unsupported payload reference: " + ref);
        }
        return parts[3].replace("~1", "/").replace("~0", "~");
    }

    private static void addContent(JsonNode document, Operation operation, PayloadKind kind,
                                   String status, Content content, boolean openApi31) {
        if (content == null) {
            return;
        }
        content.forEach((mediaType, media) -> addPayload(document, operation, kind, status, mediaType, media, openApi31));
    }

    private static void addPayload(JsonNode document, Operation operation, PayloadKind kind,
                                   String status, String mediaType, MediaType media, boolean openApi31) {
        JsonNode schema = media.getSchema() == null ? null
                : openApi31 ? Json31.mapper().valueToTree(media.getSchema()) : Json.mapper().valueToTree(media.getSchema());
        String schemaJson = null;
        String sampleJson = null;
        String reason = null;
        if (schema == null || schema.isNull()) {
            reason = "The media type has no schema.";
        } else {
            ObjectNode bundle = Json.mapper().createObjectNode();
            bundle.set("schema", schema);
            JsonNode schemas = document.path("components").path("schemas");
            if (!schemas.isMissingNode()) {
                bundle.putObject("components").set("schemas", schemas);
            }
            try {
                schemaJson = Json.mapper().writeValueAsString(bundle);
                Object sample = sample(schema, document, new HashSet<>(), 0);
                sampleJson = Json.mapper().writeValueAsString(sample);
            } catch (SampleUnavailableException ex) {
                reason = ex.getMessage();
            } catch (IOException ex) {
                throw new IllegalStateException("Could not serialize payload schema or sample", ex);
            }
        }
        operation.getPayloads().add(new OperationPayload(operation, kind, status, mediaType,
                schemaJson, sampleJson, reason));
    }

    private static Object sample(JsonNode schema, JsonNode document, Set<String> refs, int depth) {
        if (depth > MAX_DEPTH) {
            throw unavailable("Schema exceeds the sample generation depth limit.");
        }
        if (schema.has("$ref")) {
            for (String keyword : List.of("type", "allOf", "oneOf", "anyOf", "not", "enum", "const",
                    "properties", "required", "items", "minimum", "maximum", "minLength", "maxLength",
                    "pattern", "format", "nullable", "default")) {
                if (schema.has(keyword)) {
                    throw unavailable("Schema references with sibling constraints are not supported: " + keyword);
                }
            }
            String ref = schema.path("$ref").asText();
            if (!ref.startsWith("#/components/schemas/") || !refs.add(ref)) {
                throw unavailable("External or recursive schema reference: " + ref);
            }
            JsonNode resolved;
            try {
                resolved = document.at(java.net.URI.create(ref).getFragment());
            } catch (IllegalArgumentException ex) {
                throw unavailable("Invalid schema reference: " + ref);
            }
            if (resolved.isMissingNode()) {
                throw unavailable("Schema reference not found: " + ref);
            }
            Object value = sample(resolved, document, refs, depth + 1);
            refs.remove(ref);
            return value;
        }
        for (String keyword : List.of("allOf", "oneOf", "anyOf", "not", "pattern",
                "minLength", "maxLength", "minItems", "maxItems", "uniqueItems",
                "minProperties", "maxProperties", "additionalProperties", "const",
                "readOnly", "writeOnly", "discriminator", "if", "then", "else",
                "patternProperties", "propertyNames", "dependentRequired", "dependentSchemas",
                "contains", "minContains", "maxContains", "prefixItems", "unevaluatedItems",
                "unevaluatedProperties", "contentEncoding", "contentMediaType")) {
            if (schema.has(keyword)) {
                throw unavailable("Sample generation does not support schema keyword: " + keyword);
            }
        }
        if (schema.has("enum")) {
            JsonNode values = schema.get("enum");
            if (!values.isArray() || values.isEmpty()) {
                throw unavailable("The schema has an empty enum.");
            }
            return Json.mapper().convertValue(values.get(0), Object.class);
        }
        JsonNode typeNode = schema.get("type");
        if (typeNode != null && typeNode.isArray()) {
            List<String> types = new ArrayList<>();
            typeNode.forEach(type -> types.add(type.asText()));
            types.remove("null");
            if (types.size() == 1) {
                typeNode = Json.mapper().getNodeFactory().textNode(types.get(0));
            } else if (types.isEmpty()) {
                return null;
            }
        }
        if (typeNode == null || !typeNode.isTextual()) {
            throw unavailable("The schema does not specify a single supported type.");
        }
        return switch (typeNode.asText()) {
            case "object" -> {
                Map<String, Object> object = new LinkedHashMap<>();
                JsonNode properties = schema.path("properties");
                if (properties.isObject()) {
                    properties.properties().forEach(entry ->
                            object.put(entry.getKey(), sample(entry.getValue(), document, refs, depth + 1)));
                }
                for (JsonNode required : schema.path("required")) {
                    if (!object.containsKey(required.asText())) {
                        throw unavailable("A required property does not have a schema: " + required.asText());
                    }
                }
                yield object;
            }
            case "array" -> {
                if (!schema.has("items")) {
                    throw unavailable("Array schema has no items schema.");
                }
                List<Object> values = new ArrayList<>();
                values.add(sample(schema.get("items"), document, refs, depth + 1));
                yield values;
            }
            case "string" -> stringSample(schema);
            case "integer" -> numberSample(schema, true);
            case "number" -> numberSample(schema, false);
            case "boolean" -> false;
            case "null" -> null;
            default -> throw unavailable("Unsupported schema type: " + typeNode.asText());
        };
    }

    private static String stringSample(JsonNode schema) {
        if (!schema.has("format")) {
            return "string";
        }
        return switch (schema.path("format").asText()) {
            case "uuid" -> "00000000-0000-4000-8000-000000000000";
            case "date-time" -> "2000-01-01T00:00:00Z";
            case "date" -> "2000-01-01";
            case "time" -> "00:00:00Z";
            case "email", "idn-email" -> "user@example.com";
            case "uri", "url", "iri" -> "https://example.com/";
            case "hostname", "idn-hostname" -> "example.com";
            case "ipv4" -> "192.0.2.1";
            case "ipv6" -> "2001:db8::1";
            case "password" -> "password";
            default -> throw unavailable("Unsupported string format: " + schema.path("format").asText());
        };
    }

    private static BigDecimal numberSample(JsonNode schema, boolean integer) {
        BigDecimal lower = decimal(schema, "minimum");
        BigDecimal upper = decimal(schema, "maximum");
        JsonNode exclusiveLower = schema.path("exclusiveMinimum");
        JsonNode exclusiveUpper = schema.path("exclusiveMaximum");
        boolean lowerExclusive = exclusiveLower.isBoolean() && exclusiveLower.asBoolean();
        boolean upperExclusive = exclusiveUpper.isBoolean() && exclusiveUpper.asBoolean();
        if (exclusiveLower.isNumber()) {
            BigDecimal bound = exclusiveLower.decimalValue();
            if (lower == null || bound.compareTo(lower) >= 0) {
                lower = bound;
                lowerExclusive = true;
            }
        }
        if (exclusiveUpper.isNumber()) {
            BigDecimal bound = exclusiveUpper.decimalValue();
            if (upper == null || bound.compareTo(upper) <= 0) {
                upper = bound;
                upperExclusive = true;
            }
        }
        BigDecimal step = decimal(schema, "multipleOf");
        if (step != null && step.signum() <= 0) {
            throw unavailable("Invalid multipleOf constraint.");
        }
        if (integer && step != null) {
            BigDecimal normalized = step.stripTrailingZeros();
            BigDecimal multiplier = BigDecimal.TEN.pow(Math.max(0, normalized.scale()));
            step = normalized.multiply(multiplier).stripTrailingZeros();
        } else if (integer) {
            step = BigDecimal.ONE;
        }
        BigDecimal candidate = BigDecimal.ZERO;
        if (lower != null && (candidate.compareTo(lower) < 0
                || lowerExclusive && candidate.compareTo(lower) == 0)) {
            candidate = lower;
            if (step == null && lowerExclusive) {
                candidate = candidate.add(BigDecimal.ONE.scaleByPowerOfTen(-Math.max(1, lower.scale() + 1)));
            } else if (step != null) {
                candidate = lower.divide(step, 0, RoundingMode.CEILING).multiply(step);
                if (lowerExclusive && candidate.compareTo(lower) == 0) {
                    candidate = candidate.add(step);
                }
            }
        } else if (upper != null && (candidate.compareTo(upper) > 0
                || upperExclusive && candidate.compareTo(upper) == 0)) {
            candidate = upper;
            if (step == null && upperExclusive) {
                candidate = candidate.subtract(BigDecimal.ONE.scaleByPowerOfTen(-Math.max(1, upper.scale() + 1)));
            } else if (step != null) {
                candidate = upper.divide(step, 0, RoundingMode.FLOOR).multiply(step);
                if (upperExclusive && candidate.compareTo(upper) == 0) {
                    candidate = candidate.subtract(step);
                }
            }
        }
        if (lower != null && (candidate.compareTo(lower) < 0 || lowerExclusive && candidate.compareTo(lower) == 0)
                || upper != null && (candidate.compareTo(upper) > 0 || upperExclusive && candidate.compareTo(upper) == 0)) {
            throw unavailable("No sample can be generated within the numeric bounds.");
        }
        return candidate;
    }

    private static BigDecimal decimal(JsonNode schema, String name) {
        JsonNode node = schema.get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isNumber()) {
            throw unavailable("Invalid numeric constraint: " + name);
        }
        return node.decimalValue();
    }

    private static SampleUnavailableException unavailable(String reason) {
        return new SampleUnavailableException(reason);
    }

}
