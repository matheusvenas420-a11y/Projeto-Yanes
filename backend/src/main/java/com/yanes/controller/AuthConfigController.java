package com.yanes.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthConfigController {
    @GetMapping("/auth/config")
    public Map<String, String> config(@Value("${FIREBASE_WEB_API_KEY:}") String chave) {
        return Map.of("apiKey", chave);
    }
}
