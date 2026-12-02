package com.example.oasmockserverapi.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "operation_path_parameters")
public class PathParameter extends OperationParameter {
    protected PathParameter() {}
    public PathParameter(Operation operation, String name, String type, String defaultJson) {
        super(operation, name, type, defaultJson);
    }
}
