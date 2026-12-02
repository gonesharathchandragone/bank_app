package com.bank.transaction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class TransferService {
    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    private final AccountClient accounts;
    private final NotificationClient notifications;
    private final TransactionRepository repo;

    public TransferService(AccountClient accounts, NotificationClient notifications, TransactionRepository repo) {
        this.accounts = accounts;
        this.notifications = notifications;
        this.repo = repo;
    }

    public Transaction transfer(Long userId, Long fromId, Long toId, BigDecimal rawAmount) {
        BigDecimal amount = rawAmount.setScale(2, RoundingMode.HALF_UP);
        if (fromId.equals(toId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot transfer to the same account");
        }

        AccountClient.AccountDto from = fetch(fromId, "Source account");
        AccountClient.AccountDto to = fetch(toId, "Destination account");
        if (!from.ownerId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Source account is not yours");
        }

        try {
            accounts.debit(fromId, amount);
        } catch (RestClientResponseException e) {
            repo.save(new Transaction(userId, fromId, toId, amount, "FAILED", "Debit rejected"));
            throw new ResponseStatusException(e.getStatusCode(),
                    e.getStatusCode().value() == 422 ? "Insufficient funds" : "Debit failed");
        } catch (ResourceAccessException e) {
            throw unavailable();
        }

        try {
            accounts.credit(toId, amount);
        } catch (Exception e) {
            // Compensate: put the money back on the source account.
            try {
                accounts.credit(fromId, amount);
            } catch (Exception ce) {
                log.error("COMPENSATION FAILED for debit of {} on account {}", amount, fromId, ce);
            }
            repo.save(new Transaction(userId, fromId, toId, amount, "FAILED", "Credit failed, refunded"));
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Transfer failed and was reversed");
        }

        Transaction tx = repo.save(new Transaction(userId, fromId, toId, amount, "COMPLETED", null));
        notifications.notify(from.ownerId(), "You sent " + amount + " " + from.currency() + " to " + to.accountNumber());
        notifications.notify(to.ownerId(), "You received " + amount + " " + to.currency() + " from " + from.accountNumber());
        return tx;
    }

    public List<Transaction> history(Long userId) {
        return repo.findByUserIdOrderByCreatedAtDesc(userId);
    }

    private AccountClient.AccountDto fetch(Long id, String label) {
        try {
            return accounts.get(id);
        } catch (RestClientResponseException e) {
            throw new ResponseStatusException(e.getStatusCode(), label + " lookup failed");
        } catch (ResourceAccessException e) {
            throw unavailable();
        }
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Account service unavailable");
    }
}
