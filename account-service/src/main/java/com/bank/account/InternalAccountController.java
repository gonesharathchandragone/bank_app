package com.bank.account;

import jakarta.validation.Valid;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.annotation.*;

/** Service-to-service endpoints. NOT routed by the API gateway. */
@RestController
@RequestMapping("/internal/accounts")
public class InternalAccountController {
    private final AccountService service;

    public InternalAccountController(AccountService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public Account get(@PathVariable @NonNull Long id) {
        return service.get(id);
    }

    @PostMapping("/{id}/debit")
    public Account debit(@PathVariable @NonNull Long id, @Valid @RequestBody AccountController.AmountRequest req) {
        return service.debit(id, req.amount());
    }

    @PostMapping("/{id}/credit")
    public Account credit(@PathVariable @NonNull Long id, @Valid @RequestBody AccountController.AmountRequest req) {
        return service.credit(id, req.amount());
    }
}
