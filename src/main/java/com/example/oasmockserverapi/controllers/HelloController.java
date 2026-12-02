package com.example.oasmockserverapi.controllers;

import com.example.oasmockserverapi.services.GraphProfileService;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HelloController {

    private final GraphProfileService graphProfileService;

    public HelloController(GraphProfileService graphProfileService) {
        this.graphProfileService = graphProfileService;
    }

    @GetMapping(value = "/hello", produces = MediaType.APPLICATION_JSON_VALUE)
    public String hello(@AuthenticationPrincipal Jwt jwt) {
        return graphProfileService.getProfile(jwt.getTokenValue());
    }
}
