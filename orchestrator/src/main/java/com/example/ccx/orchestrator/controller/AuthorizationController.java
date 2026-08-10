package com.example.ccx.orchestrator.controller;

import com.example.ccx.common.dto.AuthorizationRequest;
import com.example.ccx.common.dto.AuthorizationResponse;
import com.example.ccx.common.dto.HoldResponse;
import com.example.ccx.orchestrator.saga.AuthorizationSagaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/v1/payments")
public class AuthorizationController {

    private final AuthorizationSagaService sagaService;

    public AuthorizationController(AuthorizationSagaService sagaService) {
        this.sagaService = sagaService;
    }

    @PostMapping("/authorize")
    @ResponseStatus(HttpStatus.OK)
    public AuthorizationResponse authorize(@Valid @RequestBody AuthorizationRequest request) {
        return sagaService.authorize(request);
    }

    @PostMapping("/{transactionId}/capture")
    public HoldResponse capture(@PathVariable UUID transactionId) {
        return sagaService.capture(transactionId);
    }
}
