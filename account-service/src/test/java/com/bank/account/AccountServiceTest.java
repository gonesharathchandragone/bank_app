package com.bank.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccountServiceTest {
    @Mock AccountRepository repo;
    @InjectMocks AccountService service;

    private Account account(long id, long owner, String balance) {
        Account a = new Account(owner, "ACC" + id, new BigDecimal(balance));
        ReflectionTestUtils.setField(a, "id", id);
        when(repo.findByIdForUpdate(id)).thenReturn(Optional.of(a));
        when(repo.findById(id)).thenReturn(Optional.of(a));
        return a;
    }

    @Test
    @SuppressWarnings("null")
    void openWithInitialDepositScalesToTwoDecimals() {
        when(repo.save(any(Account.class))).thenAnswer(i -> i.getArgument(0));
        Account a = service.open(1L, new BigDecimal("50"));
        assertEquals(new BigDecimal("50.00"), a.getBalance());
        assertEquals(1L, a.getOwnerId());
        assertTrue(a.getAccountNumber().matches("ACC\\d{10}"));
    }

    @Test
    @SuppressWarnings("null")
    void openWithoutDepositStartsAtZero() {
        when(repo.save(any(Account.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals(BigDecimal.ZERO, service.open(1L, null).getBalance());
    }

    @Test
    void creditIncreasesBalance() {
        Account a = account(1L, 7L, "100.00");
        service.credit(1L, new BigDecimal("25.5"));
        assertEquals(new BigDecimal("125.50"), a.getBalance());
    }

    @Test
    void creditRoundsHalfUp() {
        Account a = account(1L, 7L, "0.00");
        service.credit(1L, new BigDecimal("0.005"));
        assertEquals(new BigDecimal("0.01"), a.getBalance());
    }

    @Test
    void debitDecreasesBalance() {
        Account a = account(1L, 7L, "100.00");
        service.debit(1L, new BigDecimal("40"));
        assertEquals(new BigDecimal("60.00"), a.getBalance());
    }

    @Test
    void debitCanEmptyTheAccount() {
        Account a = account(1L, 7L, "40.00");
        service.debit(1L, new BigDecimal("40.00"));
        assertEquals(new BigDecimal("0.00"), a.getBalance());
    }

    @Test
    void debitRejectsInsufficientFundsAndKeepsBalance() {
        Account a = account(1L, 7L, "10.00");
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.debit(1L, new BigDecimal("20")));
        assertEquals(422, ex.getStatusCode().value());
        assertEquals(new BigDecimal("10.00"), a.getBalance());
    }

    @Test
    void creditOnMissingAccountIsNotFound() {
        when(repo.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.credit(99L, BigDecimal.ONE));
        assertEquals(404, ex.getStatusCode().value());
    }

    @Test
    void getMissingAccountIsNotFound() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        var ex = assertThrows(ResponseStatusException.class, () -> service.get(99L));
        assertEquals(404, ex.getStatusCode().value());
    }

    @Test
    void listReturnsOwnersAccounts() {
        Account a = new Account(7L, "ACC1", BigDecimal.TEN);
        when(repo.findByOwnerIdOrderByIdAsc(7L)).thenReturn(List.of(a));
        assertEquals(List.of(a), service.listFor(7L));
    }
}
