package com.example.oasmockserverapi.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "operation_query_parameters")
public class QueryParameter extends OperationParameter {
    protected QueryParameter() {}
    public QueryParameter(Operation operation, String name, String type, String defaultJson) {
        super(operation, name, type, defaultJson);
    }
}
