package com.example.ccx.vault.service;

import com.example.ccx.common.dto.TokenizeRequest;
import com.example.ccx.common.dto.TokenizeResponse;
import com.example.ccx.vault.entity.CardToken;
import com.example.ccx.vault.repository.CardTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class TokenizationService {

    private final CardTokenRepository repository;
    private final PanCipherService cipherService;

    public TokenizationService(CardTokenRepository repository, PanCipherService cipherService) {
        this.repository = repository;
        this.cipherService = cipherService;
    }

    @Transactional
    public TokenizeResponse tokenize(TokenizeRequest request) {
        String pan = request.pan();
        PanCipherService.Encrypted encrypted = cipherService.encrypt(pan);

        CardToken cardToken = new CardToken();
        cardToken.setId(UUID.randomUUID());
        cardToken.setToken(UUID.randomUUID().toString());
        cardToken.setPanLast4(pan.substring(pan.length() - 4));
        cardToken.setPanCiphertext(encrypted.ciphertext());
        cardToken.setPanIv(encrypted.iv());
        cardToken.setCreatedAt(Instant.now());

        repository.save(cardToken);

        return new TokenizeResponse(cardToken.getToken(), cardToken.getPanLast4());
    }
}
