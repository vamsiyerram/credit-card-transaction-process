package com.example.ccx.network.service;

import com.example.ccx.common.dto.NetworkAuthorizeRequest;
import com.example.ccx.common.dto.NetworkAuthorizeResponse;
import com.example.ccx.common.dto.NetworkReversalRequest;
import com.example.ccx.common.dto.NetworkReversalResponse;
import com.example.ccx.network.model.IssuerAuthorization;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulates the card network + issuing bank: builds an ISO 8583-style
 * authorization response and supports the auth reversal (0400) that the
 * orchestrator fires as a compensating action on a timeout.
 *
 * Authorization is idempotent per (merchantId, merchantTxnRef) - a retry
 * replays the original outcome instead of double-authorizing. Reversal is
 * idempotent per stan, which the caller (acquirer/orchestrator side) assigns
 * before the original request goes out.
 */
@Service
public class MockIssuerService {

    private final BigDecimal issuerDeclineAmount;
    private final BigDecimal issuerTimeoutAmount;
    private final long issuerTimeoutMillis;

    private final SecureRandom random = new SecureRandom();

    private final Map<String, IssuerAuthorization> byMerchantTxn = new ConcurrentHashMap<>();
    private final Map<String, IssuerAuthorization> byStan = new ConcurrentHashMap<>();

    public MockIssuerService(
            @Value("${network.issuer-decline-amount}") BigDecimal issuerDeclineAmount,
            @Value("${network.issuer-timeout-amount}") BigDecimal issuerTimeoutAmount,
            @Value("${network.issuer-timeout-millis}") long issuerTimeoutMillis) {
        this.issuerDeclineAmount = issuerDeclineAmount;
        this.issuerTimeoutAmount = issuerTimeoutAmount;
        this.issuerTimeoutMillis = issuerTimeoutMillis;
    }

    public NetworkAuthorizeResponse authorize(NetworkAuthorizeRequest request) {
        String txnKey = request.merchantId() + "|" + request.merchantTxnRef();

        IssuerAuthorization existing = byMerchantTxn.get(txnKey);
        if (existing != null) {
            return toResponse(existing);
        }

        // Magic amount: simulate the issuer approving-but-response-lost scenario.
        // The caller's own client timeout is what actually manifests this as a
        // failure; we just make the issuer slow to respond past that point.
        if (request.amount().compareTo(issuerTimeoutAmount) == 0) {
            sleepUninterruptibly(issuerTimeoutMillis);
        }

        boolean approved = request.amount().compareTo(issuerDeclineAmount) != 0;
        String rrn = nextRrn();
        String authCode = approved ? String.valueOf(100000 + random.nextInt(900000)) : null;
        String declineReason = approved ? null : "ISSUER_DECLINE_INSUFFICIENT_FUNDS";

        IssuerAuthorization authorization = new IssuerAuthorization(request.stan(), rrn, approved, authCode, declineReason);
        byMerchantTxn.put(txnKey, authorization);
        byStan.put(request.stan(), authorization);

        return toResponse(authorization);
    }

    public NetworkReversalResponse reverse(NetworkReversalRequest request) {
        IssuerAuthorization authorization = byStan.get(request.stan());

        // Unknown stan is treated as safe-to-report-reversed: either the original
        // authorization never reached the issuer, or it's outside this in-memory
        // demo's retention - either way there is nothing left to reverse.
        if (authorization == null) {
            return new NetworkReversalResponse(true, request.stan());
        }

        authorization.markReversed();
        return new NetworkReversalResponse(true, request.stan());
    }

    private NetworkAuthorizeResponse toResponse(IssuerAuthorization a) {
        return new NetworkAuthorizeResponse(a.approved(), a.authCode(), a.stan(), a.rrn(), a.declineReason());
    }

    private String nextRrn() {
        return String.format("%012d", Math.abs(random.nextLong()) % 1_000_000_000_000L);
    }

    private void sleepUninterruptibly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
