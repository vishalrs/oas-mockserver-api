package com.example.oasmockserverapi.common.exceptions;

public class OperationNotFoundException extends RuntimeException {
    public OperationNotFoundException(String operationId) {
        super("Operation not found: " + operationId);
    }
}
