package com.example.oasmockserverapi.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.CascadeType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.FetchType;
import jakarta.persistence.Table;

@Entity
@Table(name = "operations")
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Operation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonIgnore
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specification_id", nullable = false)
    @JsonIgnore
    private Specification specification;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String operationPath;

    @Column(columnDefinition = "TEXT")
    private String operationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HttpMethod method;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @OneToMany(mappedBy = "operation", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<HeaderParameter> headers = new ArrayList<>();

    @OneToMany(mappedBy = "operation", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<PathParameter> pathParams = new ArrayList<>();

    @OneToMany(mappedBy = "operation", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<QueryParameter> queryParams = new ArrayList<>();

    @OneToMany(mappedBy = "operation", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<OperationPayload> payloads = new ArrayList<>();

    protected Operation() {
    }

    public Operation(String operationPath, String operationId, HttpMethod method, String summary) {
        this.operationPath = operationPath;
        this.operationId = operationId;
        this.method = method;
        this.summary = summary;
    }

    public String getOperationPath() {
        return operationPath;
    }

    public String getOperationId() {
        return operationId;
    }

    public HttpMethod getMethod() {
        return method;
    }

    public String getSummary() {
        return summary;
    }

    void setSpecification(Specification specification) {
        this.specification = specification;
    }

    public List<HeaderParameter> getHeaders() { return headers; }
    public List<PathParameter> getPathParams() { return pathParams; }
    public List<QueryParameter> getQueryParams() { return queryParams; }
    public List<OperationPayload> getPayloads() { return payloads; }
}
