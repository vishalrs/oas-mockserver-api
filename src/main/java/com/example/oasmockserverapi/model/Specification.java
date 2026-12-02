package com.example.oasmockserverapi.model;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "specifications")
public class Specification {

    @Id
    @Column(nullable = false, updatable = false, length = 36)
    private String id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String filePath;

    private Boolean operationsIndexed;
    private Boolean parametersIndexed;
    private Boolean payloadsIndexed;
    private Integer payloadIndexVersion;

    @OneToMany(mappedBy = "specification", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Operation> operations = new ArrayList<>();

    protected Specification() {
    }

    public Specification(String id, String name, String filePath) {
        this.id = id;
        this.name = name;
        this.filePath = filePath;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getFilePath() {
        return filePath;
    }

    public boolean areOperationsIndexed() {
        return Boolean.TRUE.equals(operationsIndexed);
    }

    public List<Operation> getOperations() {
        return List.copyOf(operations);
    }

    public void setOperations(List<Operation> operations) {
        this.operations.clear();
        operations.forEach(operation -> operation.setSpecification(this));
        this.operations.addAll(operations);
        this.operationsIndexed = true;
        this.parametersIndexed = true;
        this.payloadsIndexed = true;
        this.payloadIndexVersion = 2;
    }

    public boolean areParametersIndexed() {
        return Boolean.TRUE.equals(parametersIndexed);
    }

    public boolean arePayloadsIndexed() {
        return Boolean.TRUE.equals(payloadsIndexed) && Integer.valueOf(2).equals(payloadIndexVersion);
    }
}
