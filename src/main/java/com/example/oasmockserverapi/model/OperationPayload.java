package com.example.oasmockserverapi.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "operation_payloads")
public class OperationPayload {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PayloadKind kind;

    @Column(name = "response_status")
    private String responseStatus;

    @Column(nullable = false)
    private String mediaType;

    @Column(columnDefinition = "TEXT")
    private String schemaJson;

    @Column(columnDefinition = "TEXT")
    private String sampleJson;

    @Column(columnDefinition = "TEXT")
    private String sampleUnavailableReason;

    protected OperationPayload() {
    }

    public OperationPayload(Operation operation, PayloadKind kind, String responseStatus, String mediaType,
                            String schemaJson, String sampleJson, String sampleUnavailableReason) {
        this.operation = operation;
        this.kind = kind;
        this.responseStatus = responseStatus;
        this.mediaType = mediaType;
        this.schemaJson = schemaJson;
        this.sampleJson = sampleJson;
        this.sampleUnavailableReason = sampleUnavailableReason;
    }

    public PayloadKind getKind() { return kind; }
    public String getResponseStatus() { return responseStatus; }
    public String getMediaType() { return mediaType; }
    public String getSchemaJson() { return schemaJson; }
    public String getSampleJson() { return sampleJson; }
    public String getSampleUnavailableReason() { return sampleUnavailableReason; }
}
