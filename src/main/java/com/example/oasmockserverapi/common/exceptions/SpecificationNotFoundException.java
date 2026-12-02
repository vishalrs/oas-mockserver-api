package com.example.oasmockserverapi.common.exceptions;

public class SpecificationNotFoundException extends RuntimeException {

    public SpecificationNotFoundException(String id) {
        super("No specification was found for the given ID: " + id);
    }
}
