package com.example.oasmockserverapi.model;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.FetchType;
import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
public abstract class OperationParameter {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String name;

    @Column(name = "parameter_type", columnDefinition = "TEXT")
    private String type;

    @Column(name = "default_json", columnDefinition = "TEXT")
    private String defaultJson;

    protected OperationParameter() {
    }

    protected OperationParameter(Operation operation, String name, String type, String defaultJson) {
        this.operation = operation;
        this.name = name;
        this.type = type;
        this.defaultJson = defaultJson;
    }

    public String getName() { return name; }
    public String getType() { return type; }
    public String getDefaultJson() { return defaultJson; }
}
