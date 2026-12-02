package com.bank.transaction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/transactions")
public class TransactionController {

    public record TransferRequest(
            @NotNull Long fromAccountId,
            @NotNull Long toAccountId,
            @NotNull @DecimalMin("0.01") BigDecimal amount) {}

    private final TransferService service;

    public TransactionController(TransferService service) {
        this.service = service;
    }

    @PostMapping("/transfer")
    @ResponseStatus(HttpStatus.CREATED)
    public Transaction transfer(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody TransferRequest r) {
        return service.transfer(userId, r.fromAccountId(), r.toAccountId(), r.amount());
    }

    @GetMapping
    public List<Transaction> history(@RequestHeader("X-User-Id") Long userId) {
        return service.history(userId);
    }
}
