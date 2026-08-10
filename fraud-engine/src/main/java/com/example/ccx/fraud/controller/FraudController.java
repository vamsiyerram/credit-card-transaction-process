package com.example.ccx.fraud.controller;

import com.example.ccx.common.dto.FraudScoreRequest;
import com.example.ccx.common.dto.FraudScoreResponse;
import com.example.ccx.fraud.service.RiskScoringService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FraudController {

    private final RiskScoringService riskScoringService;

    public FraudController(RiskScoringService riskScoringService) {
        this.riskScoringService = riskScoringService;
    }

    @PostMapping("/fraud/score")
    public FraudScoreResponse score(@Valid @RequestBody FraudScoreRequest request) {
        return riskScoringService.score(request);
    }
}
