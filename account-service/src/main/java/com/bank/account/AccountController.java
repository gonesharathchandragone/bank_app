package com.bank.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

/** Public endpoints (reached through the API gateway, which sets X-User-Id). */
@RestController
@RequestMapping("/accounts")
public class AccountController {

    public record OpenRequest(@DecimalMin("0.00") BigDecimal initialDeposit) {}

    public record AmountRequest(@NotNull @DecimalMin("0.01") BigDecimal amount) {}

    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Account open(@RequestHeader("X-User-Id") Long userId,
                        @Valid @RequestBody(required = false) OpenRequest req) {
        return service.open(userId, req == null ? null : req.initialDeposit());
    }

    @GetMapping
    public List<Account> list(@RequestHeader("X-User-Id") Long userId) {
        return service.listFor(userId);
    }

    @GetMapping("/{id}")
    public Account get(@RequestHeader("X-User-Id") Long userId, @PathVariable @NonNull Long id) {
        return owned(userId, service.get(id));
    }

    @PostMapping("/{id}/deposit")
    public Account deposit(@RequestHeader("X-User-Id") Long userId,
                           @PathVariable @NonNull Long id,
                           @Valid @RequestBody AmountRequest req) {
        owned(userId, service.get(id));
        return service.credit(id, req.amount());
    }

    private Account owned(Long userId, Account a) {
        if (!a.getOwnerId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your account");
        }
        return a;
    }
}
