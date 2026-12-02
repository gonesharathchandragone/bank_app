package com.bank.transaction;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

/** HTTP client for the account-service internal API. */
@Component
public class AccountClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AccountDto(Long id, Long ownerId, String accountNumber, BigDecimal balance, String currency) {}

    public record AmountRequest(BigDecimal amount) {}

    private final RestClient client;

    public AccountClient(@Value("${services.account-url}") @NonNull String baseUrl) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
    }

    public AccountDto get(Long id) {
        return client.get().uri("/internal/accounts/{id}", id).retrieve().body(AccountDto.class);
    }

    public void debit(Long id, BigDecimal amount) {
        client.post().uri("/internal/accounts/{id}/debit", id)
                .body(new AmountRequest(amount)).retrieve().toBodilessEntity();
    }

    public void credit(Long id, BigDecimal amount) {
        client.post().uri("/internal/accounts/{id}/credit", id)
                .body(new AmountRequest(amount)).retrieve().toBodilessEntity();
    }
}
