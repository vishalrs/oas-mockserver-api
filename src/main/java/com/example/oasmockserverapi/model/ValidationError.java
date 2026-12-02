package com.example.oasmockserverapi.model;

import java.util.List;

public record ValidationError(String code, String message, List<ValidationIssue> details) {
}
