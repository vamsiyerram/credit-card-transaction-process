package com.example.ccx.ledger.controller;

import com.example.ccx.common.dto.HoldRequest;
import com.example.ccx.common.dto.HoldResponse;
import com.example.ccx.ledger.service.LedgerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/ledger/holds")
public class HoldController {

    private final LedgerService ledgerService;

    public HoldController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HoldResponse placeHold(@Valid @RequestBody HoldRequest request) {
        return ledgerService.placeHold(request);
    }

    @PostMapping("/{holdId}/release")
    public HoldResponse releaseHold(@PathVariable UUID holdId) {
        return ledgerService.releaseHold(holdId);
    }

    @PostMapping("/{holdId}/capture")
    public HoldResponse captureHold(@PathVariable UUID holdId) {
        return ledgerService.capture(holdId);
    }
}
