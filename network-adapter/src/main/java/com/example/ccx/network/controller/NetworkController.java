package com.example.ccx.network.controller;

import com.example.ccx.common.dto.NetworkAuthorizeRequest;
import com.example.ccx.common.dto.NetworkAuthorizeResponse;
import com.example.ccx.common.dto.NetworkReversalRequest;
import com.example.ccx.common.dto.NetworkReversalResponse;
import com.example.ccx.network.service.MockIssuerService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/network")
public class NetworkController {

    private final MockIssuerService mockIssuerService;

    public NetworkController(MockIssuerService mockIssuerService) {
        this.mockIssuerService = mockIssuerService;
    }

    @PostMapping("/authorizations")
    public NetworkAuthorizeResponse authorize(@Valid @RequestBody NetworkAuthorizeRequest request) {
        return mockIssuerService.authorize(request);
    }

    @PostMapping("/reversals")
    public NetworkReversalResponse reverse(@Valid @RequestBody NetworkReversalRequest request) {
        return mockIssuerService.reverse(request);
    }
}
