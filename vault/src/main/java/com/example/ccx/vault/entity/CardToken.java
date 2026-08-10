package com.example.ccx.vault.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "card_tokens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CardToken {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(name = "pan_last4", nullable = false)
    private String panLast4;

    @Column(name = "pan_ciphertext", nullable = false)
    private byte[] panCiphertext;

    @Column(name = "pan_iv", nullable = false)
    private byte[] panIv;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
