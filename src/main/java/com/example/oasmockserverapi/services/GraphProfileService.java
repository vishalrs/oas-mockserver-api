package com.example.oasmockserverapi.services;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GraphProfileService {

    private final GraphTokenService graphTokenService;
    private final RestClient graphClient;

    public GraphProfileService(GraphTokenService graphTokenService) {
        this.graphTokenService = graphTokenService;
        this.graphClient = RestClient.create("https://graph.microsoft.com");
    }

    public String getProfile(String userAssertion) {
        String graphToken = graphTokenService.getGraphToken(userAssertion).getToken();

        return graphClient.get()
                .uri("/v1.0/me")
                .headers(headers -> headers.setBearerAuth(graphToken))
                .retrieve()
                .body(String.class);
    }
}
