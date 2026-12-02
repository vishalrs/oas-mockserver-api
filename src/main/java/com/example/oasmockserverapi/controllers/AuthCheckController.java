package com.example.oasmockserverapi.controllers;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthCheckController {

    @GetMapping("/auth-check")
    public String authCheck() {
        return "Token accepted";
    }
}