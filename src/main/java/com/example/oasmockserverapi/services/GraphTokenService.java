package com.example.oasmockserverapi.services;

import java.util.Objects;

import com.azure.core.credential.AccessToken;
import com.azure.core.credential.TokenRequestContext;
import com.azure.identity.OnBehalfOfCredential;
import com.azure.identity.OnBehalfOfCredentialBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class GraphTokenService {

    private final String tenantId;
    private final String clientId;
    private final String clientSecret;

    public GraphTokenService(
            @Value("${entra.tenant-id}") String tenantId,
            @Value("${entra.client-id}") String clientId,
            @Value("${entra.client-secret}") String clientSecret) {
        this.tenantId = tenantId;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public AccessToken getGraphToken(String userAssertion) {
        OnBehalfOfCredential credential = new OnBehalfOfCredentialBuilder()
                .tenantId(tenantId)
                .clientId(clientId)
                .clientSecret(clientSecret)
                .userAssertion(userAssertion)
                .build();

        TokenRequestContext request = new TokenRequestContext()
                .addScopes("https://graph.microsoft.com/.default");

        return Objects.requireNonNull(
                credential.getToken(request).block(),
                "Entra did not return a Graph access token");
    }
}