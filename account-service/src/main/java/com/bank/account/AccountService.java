package com.bank.account;

import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class AccountService {
    private final AccountRepository repo;

    public AccountService(AccountRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public Account open(Long ownerId, BigDecimal initialDeposit) {
        BigDecimal start = initialDeposit == null ? BigDecimal.ZERO : scale(initialDeposit);
        String number = "ACC" + String.format("%010d", ThreadLocalRandom.current().nextLong(10_000_000_000L));
        return repo.save(new Account(ownerId, number, start));
    }

    @Transactional(readOnly = true)
    public List<Account> listFor(Long ownerId) {
        return repo.findByOwnerIdOrderByIdAsc(ownerId);
    }

    @Transactional(readOnly = true)
    public Account get(@NonNull Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    @Transactional
    public Account credit(@NonNull Long id, BigDecimal amount) {
        Account a = lock(id);
        a.setBalance(a.getBalance().add(scale(amount)));
        return a;
    }

    @Transactional
    public Account debit(@NonNull Long id, BigDecimal amount) {
        Account a = lock(id);
        BigDecimal amt = scale(amount);
        if (a.getBalance().compareTo(amt) < 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient funds");
        }
        a.setBalance(a.getBalance().subtract(amt));
        return a;
    }

    private Account lock(@NonNull Long id) {
        return repo.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    private BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
