package com.example.oasmockserverapi.services;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.example.oasmockserverapi.common.exceptions.SpecificationValidationException;
import com.example.oasmockserverapi.common.exceptions.SpecificationNotFoundException;
import com.example.oasmockserverapi.common.exceptions.OperationNotFoundException;
import com.example.oasmockserverapi.model.HeaderParameter;
import com.example.oasmockserverapi.model.HttpMethod;
import com.example.oasmockserverapi.model.Operation;
import com.example.oasmockserverapi.model.OperationParameter;
import com.example.oasmockserverapi.model.OperationResponse;
import com.example.oasmockserverapi.model.OperationPayload;
import com.example.oasmockserverapi.model.ParameterDetails;
import com.example.oasmockserverapi.model.PayloadDetails;
import com.example.oasmockserverapi.model.PayloadKind;
import com.example.oasmockserverapi.model.PathParameter;
import com.example.oasmockserverapi.model.QueryParameter;
import com.example.oasmockserverapi.model.Specification;
import com.example.oasmockserverapi.model.SpecificationResponse;
import com.example.oasmockserverapi.model.ValidationIssue;
import com.example.oasmockserverapi.repository.SpecificationRepository;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class SpecificationService {

    private static final Logger logger = LoggerFactory.getLogger(SpecificationService.class);
    private final SpecificationRepository repository;
    private final Path storageDirectory;

    public SpecificationService(
            SpecificationRepository repository,
            @Value("${mockserver.storage-directory}") String storageDirectory) {
        this.repository = repository;
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    public SpecificationResponse uploadSpecification(MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw invalidFile("The file must not be empty.");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null
                || !(originalName.toLowerCase(java.util.Locale.ROOT).endsWith(".yaml")
                || originalName.toLowerCase(java.util.Locale.ROOT).endsWith(".yml"))) {
            throw invalidFile("The file must have a .yaml or .yml extension.");
        }

        byte[] content = file.getBytes();
        String yaml;
        try {
            yaml = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
        } catch (CharacterCodingException ex) {
            throw invalidFile("The file must be UTF-8 encoded.");
        }

        ParseOptions options = new ParseOptions();
        options.setResolve(false);
        SwaggerParseResult result = new OpenAPIV3Parser().readContents(yaml, null, options);
        if (result.getMessages() != null && !result.getMessages().isEmpty()) {
            throw new SpecificationValidationException(result.getMessages().stream()
                    .map(message -> new ValidationIssue("file", message))
                    .toList());
        }
        if (result.getOpenAPI() == null || result.getOpenAPI().getInfo() == null
                || result.getOpenAPI().getInfo().getTitle() == null
                || result.getOpenAPI().getInfo().getTitle().isBlank()) {
            throw invalidFile("The specification must contain an info.title.");
        }

        List<Operation> operations;
        try {
            operations = extractOperations(result.getOpenAPI());
        } catch (IllegalArgumentException ex) {
            throw invalidFile(ex.getMessage());
        }

        String id = UUID.randomUUID().toString();
        String name = result.getOpenAPI().getInfo().getTitle();
        Files.createDirectories(storageDirectory);
        Path target = storageDirectory.resolve(id + ".yaml");
        try {
            Files.write(target, content, StandardOpenOption.CREATE_NEW);
        } catch (java.nio.file.FileAlreadyExistsException ex) {
            throw ex;
        } catch (IOException ex) {
            deleteAfterFailure(target, ex);
            throw ex;
        }

        try {
            Specification specification = new Specification(id, name, target.toString());
            specification.setOperations(operations);
            Specification saved = repository.saveAndFlush(specification);
            return new SpecificationResponse(saved.getId(), saved.getName());
        } catch (DataAccessException ex) {
            deleteAfterFailure(target, ex);
            throw ex;
        }
    }

    @Transactional(rollbackFor = IOException.class)
    public List<Operation> listSpecificationOperations(String specificationId) throws IOException {
        Specification specification = repository.findByIdForUpdate(specificationId)
                .orElseThrow(() -> new SpecificationNotFoundException(specificationId));

        if (specification.areOperationsIndexed() && specification.areParametersIndexed()
                && specification.arePayloadsIndexed()) {
            return specification.getOperations();
        }

        String yaml = Files.readString(Path.of(specification.getFilePath()), StandardCharsets.UTF_8);
        ParseOptions options = new ParseOptions();
        options.setResolve(false);
        SwaggerParseResult result = new OpenAPIV3Parser().readContents(yaml, null, options);
        if (result.getOpenAPI() == null || (result.getMessages() != null && !result.getMessages().isEmpty())) {
            throw new IllegalStateException("The stored specification could not be parsed: " + result.getMessages());
        }

        List<Operation> operations = extractOperations(result.getOpenAPI());
        specification.setOperations(operations);
        repository.saveAndFlush(specification);
        return specification.getOperations();
    }

    @Transactional(rollbackFor = IOException.class)
    public OperationResponse getOperationDetails(String specificationId, String operationId) throws IOException {
        List<Operation> operations = listSpecificationOperations(specificationId);
        Operation operation = operations.stream().filter(item -> operationId.equals(item.getOperationId()))
                .findFirst().orElseThrow(() -> new OperationNotFoundException(operationId));
        return new OperationResponse(operation.getOperationPath(), operation.getOperationId(), operation.getMethod(),
                operation.getSummary(), toDetails(operation.getHeaders()), toDetails(operation.getPathParams()),
                toDetails(operation.getQueryParams()), payloadDetails(operation, PayloadKind.REQUEST),
                payloadDetails(operation, PayloadKind.RESPONSE));
    }

    private static List<ParameterDetails> toDetails(List<? extends OperationParameter> parameters) {
        return parameters.stream().map(parameter -> {
            try {
                Object value = parameter.getDefaultJson() == null ? null
                        : Json.mapper().readValue(parameter.getDefaultJson(), Object.class);
                return new ParameterDetails(parameter.getName(), value, parameter.getType());
            } catch (IOException ex) {
                throw new UncheckedIOException("Invalid stored parameter default", ex);
            }

        }).toList();
    }

    private static List<PayloadDetails> payloadDetails(Operation operation, PayloadKind kind) {
        return operation.getPayloads().stream().filter(payload -> payload.getKind() == kind)
                .map(payload -> new PayloadDetails(payload.getResponseStatus(), payload.getMediaType(),
                        parseJson(payload.getSchemaJson()), parseJson(payload.getSampleJson()),
                        payload.getSampleUnavailableReason()))
                .toList();
    }

    private static Object parseJson(String json) {
        if (json == null) {
            return null;
        }
        try {
            return Json.mapper().readValue(json, Object.class);
        } catch (IOException ex) {
            throw new UncheckedIOException("Invalid stored payload JSON", ex);
        }
    }

    @Transactional(rollbackFor = IOException.class)
    public void deleteSpecification(String specificationId) throws IOException {
        Specification specification = repository.findByIdForUpdate(specificationId)
                .orElseThrow(() -> new SpecificationNotFoundException(specificationId));

        Path file = Path.of(specification.getFilePath());
        Path stagedFile = file.resolveSibling(file.getFileName() + "." + UUID.randomUUID() + ".deleting");
        try {
            Files.move(file, stagedFile);
            registerFileCleanup(file, stagedFile);
        } catch (NoSuchFileException ex) {
            logger.warn("Stored file for specification {} is already missing", specificationId);
        }

        repository.delete(specification);
        repository.flush();
    }

    private void registerFileCleanup(Path original, Path staged) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Files.delete(staged);
                } catch (IOException ex) {
                    logger.error("Specification was deleted but staged file could not be removed: {}", staged, ex);
                    throw new UncheckedIOException("Could not remove the stored specification file", ex);
                }
            }

            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                try {
                    Files.move(staged, original);
                } catch (IOException ex) {
                    logger.error("Could not restore specification file after database rollback: {}", original, ex);
                }
            }
        });
    }

    private static List<Operation> extractOperations(OpenAPI openApi) {
        List<Operation> operations = new ArrayList<>();
        Set<String> operationIds = new HashSet<>();
        if (openApi.getPaths() == null) {
            return operations;
        }
        openApi.getPaths().forEach((path, pathItem) -> {
            PathItem resolved = resolvePathItem(openApi, pathItem);
            resolved.readOperationsMap().forEach((method, operation) -> {
                String operationId = operation.getOperationId();
                if (operationId == null || operationId.isBlank() || !operationIds.add(operationId)) {
                    throw new IllegalArgumentException("Every operation must have a unique, non-empty operationId: " + path);
                }
                Operation saved = new Operation(path, operationId,
                        HttpMethod.valueOf(method.name()), operation.getSummary());
                Map<String, Parameter> parameters = new LinkedHashMap<>();
                addParameters(openApi, parameters, resolved.getParameters());
                addParameters(openApi, parameters, operation.getParameters());
                parameters.values().forEach(parameter -> addParameter(openApi, saved, parameter));
                PayloadExtractor.addPayloads(openApi, operation, saved);
                operations.add(saved);
            });
        });
        return operations;
    }

    private static void addParameters(OpenAPI api, Map<String, Parameter> destination, List<Parameter> parameters) {
        if (parameters == null) {
            return;
        }
        for (Parameter parameter : parameters) {
            parameter = resolveParameter(api, parameter);
            if (parameter.getName() == null || parameter.getIn() == null) {
                throw new IllegalArgumentException("Parameters must have a name and location.");
            }
            destination.put(parameter.getIn() + "\u0000" + parameter.getName(), parameter);
        }
    }

    private static Parameter resolveParameter(OpenAPI api, Parameter parameter) {
        Set<String> visited = new HashSet<>();
        while (parameter.get$ref() != null) {
            String ref = parameter.get$ref();
            String name = localReferenceName(ref, "#/components/parameters/", visited);
            if (api.getComponents() == null || api.getComponents().getParameters() == null
                    || (parameter = api.getComponents().getParameters().get(name)) == null) {
                throw new IllegalArgumentException("Parameter reference not found: " + ref);
            }
        }
        return parameter;
    }

    private static Schema<?> resolveSchema(OpenAPI api, Schema<?> schema) {
        Set<String> visited = new HashSet<>();
        while (schema.get$ref() != null) {
            String ref = schema.get$ref();
            String name = localReferenceName(ref, "#/components/schemas/", visited);
            if (api.getComponents() == null || api.getComponents().getSchemas() == null
                    || (schema = api.getComponents().getSchemas().get(name)) == null) {
                throw new IllegalArgumentException("Schema reference not found: " + ref);
            }
        }
        return schema;
    }

    private static String localReferenceName(String ref, String prefix, Set<String> visited) {
        if (!ref.startsWith(prefix) || !visited.add(ref)) {
            throw new IllegalArgumentException("Unsupported or cyclic reference: " + ref);
        }
        String fragment = URI.create(ref).getFragment();
        String[] parts = fragment.split("/", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Unsupported reference: " + ref);
        }
        return pointerToken(parts[3]);
    }

    private static void addParameter(OpenAPI api, Operation operation, Parameter parameter) {
        if (!Set.of("header", "path", "query").contains(parameter.getIn())) {
            return;
        }
        if (parameter.getSchema() == null) {
            throw new IllegalArgumentException("Parameter requires a schema: " + parameter.getName());
        }
        Schema<?> schema = resolveSchema(api, parameter.getSchema());
        String type = schema.getType();
        if (type == null && schema.getTypes() != null && schema.getTypes().size() == 1) {
            type = schema.getTypes().iterator().next();
        }
        if (type == null) {
            throw new IllegalArgumentException("Parameter schema must specify a single type: " + parameter.getName());
        }
        String value;
        try {
            value = schema.getDefault() == null ? null : Json.mapper().writeValueAsString(schema.getDefault());
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalArgumentException("Invalid parameter default: " + parameter.getName(), ex);
        }
        switch (parameter.getIn()) {
            case "header" -> operation.getHeaders().add(new HeaderParameter(operation, parameter.getName(), type, value));
            case "path" -> operation.getPathParams().add(new PathParameter(operation, parameter.getName(), type, value));
            case "query" -> operation.getQueryParams().add(new QueryParameter(operation, parameter.getName(), type, value));
            default -> throw new IllegalStateException("Unsupported parameter location: " + parameter.getIn());
        }
    }

    private static PathItem resolvePathItem(OpenAPI openApi, PathItem item) {
        Set<String> visited = new HashSet<>();
        while (item.get$ref() != null) {
            String reference = item.get$ref();
            if (!item.readOperationsMap().isEmpty()) {
                throw new IllegalArgumentException("Path items with both a reference and operations are not supported.");
            }
            if (!reference.startsWith("#/") || !visited.add(reference)) {
                throw new IllegalArgumentException("Unsupported or cyclic path item reference: " + reference);
            }
            String fragment = URI.create(reference).getFragment();
            String[] parts = fragment.split("/", -1);
            if (parts.length == 3 && "paths".equals(parts[1])) {
                item = openApi.getPaths().get(pointerToken(parts[2]));
            } else if (parts.length == 4 && "components".equals(parts[1])
                    && "pathItems".equals(parts[2]) && openApi.getComponents() != null
                    && openApi.getComponents().getPathItems() != null) {
                item = openApi.getComponents().getPathItems().get(pointerToken(parts[3]));
            } else {
                throw new IllegalArgumentException("Unsupported path item reference: " + reference);
            }
            if (item == null) {
                throw new IllegalArgumentException("Path item reference was not found: " + reference);
            }
        }
        return item;
    }

    private static String pointerToken(String token) {
        return token.replace("~1", "/").replace("~0", "~");
    }

    private static SpecificationValidationException invalidFile(String message) {
        return new SpecificationValidationException(List.of(new ValidationIssue("file", message)));
    }

    private static void deleteAfterFailure(Path path, Exception failure) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }
}
