package com.example.ccx.vault.controller;

import com.example.ccx.common.dto.TokenizeRequest;
import com.example.ccx.common.dto.TokenizeResponse;
import com.example.ccx.vault.service.TokenizationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TokenController {

    private final TokenizationService tokenizationService;

    public TokenController(TokenizationService tokenizationService) {
        this.tokenizationService = tokenizationService;
    }

    @PostMapping("/vault/tokens")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenizeResponse tokenize(@Valid @RequestBody TokenizeRequest request) {
        return tokenizationService.tokenize(request);
    }
}
