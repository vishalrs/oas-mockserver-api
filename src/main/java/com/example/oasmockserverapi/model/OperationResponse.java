package com.example.oasmockserverapi.model;

import java.util.List;

public record OperationResponse(String operationPath, String operationId, HttpMethod method, String summary,
                                List<ParameterDetails> headers, List<ParameterDetails> pathParams,
                                List<ParameterDetails> queryParams, List<PayloadDetails> requestPayloads,
                                List<PayloadDetails> responsePayloads) {
}
