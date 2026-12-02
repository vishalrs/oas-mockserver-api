package com.example.oasmockserverapi.common.exceptions;

import java.util.List;

import com.example.oasmockserverapi.model.ValidationIssue;

public class RequestValidationException extends RuntimeException {

    private final List<ValidationIssue> issues;

    public RequestValidationException(String message, List<ValidationIssue> issues) {
        super(message);
        this.issues = List.copyOf(issues);
    }

    public List<ValidationIssue> getIssues() {
        return issues;
    }
}
