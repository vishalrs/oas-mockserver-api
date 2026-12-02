package com.example.oasmockserverapi.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "operation_headers")
public class HeaderParameter extends OperationParameter {
    protected HeaderParameter() {}
    public HeaderParameter(Operation operation, String name, String type, String defaultJson) {
        super(operation, name, type, defaultJson);
    }
}
