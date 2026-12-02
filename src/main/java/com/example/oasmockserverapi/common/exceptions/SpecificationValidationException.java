package com.example.oasmockserverapi.common.exceptions;

import java.util.List;

import com.example.oasmockserverapi.model.ValidationIssue;

public class SpecificationValidationException extends RequestValidationException {

    public SpecificationValidationException(List<ValidationIssue> issues) {
        super("The uploaded specification is invalid.", issues);
    }
}
