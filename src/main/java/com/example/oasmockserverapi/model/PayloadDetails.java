package com.example.oasmockserverapi.model;

public record PayloadDetails(String statusCode, String mediaType, Object schema, Object sample,
                             String sampleUnavailableReason) {
}
