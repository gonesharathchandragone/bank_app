package com.bank.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccountControllerTest {
    @Mock AccountService service;
    @InjectMocks AccountController controller;

    private Account ownedBy(long owner) {
        return new Account(owner, "ACC1", new BigDecimal("100.00"));
    }

    @Test
    void ownerCanReadOwnAccount() {
        Account a = ownedBy(7L);
        when(service.get(1L)).thenReturn(a);
        assertSame(a, controller.get(7L, 1L));
    }

    @Test
    void otherUserCannotReadAccount() {
        when(service.get(1L)).thenReturn(ownedBy(7L));
        var ex = assertThrows(ResponseStatusException.class, () -> controller.get(8L, 1L));
        assertEquals(403, ex.getStatusCode().value());
    }

    @Test
    void ownerCanDeposit() {
        Account a = ownedBy(7L);
        when(service.get(1L)).thenReturn(a);
        when(service.credit(1L, new BigDecimal("10"))).thenReturn(a);
        assertSame(a, controller.deposit(7L, 1L, new AccountController.AmountRequest(new BigDecimal("10"))));
    }

    @Test
    @SuppressWarnings("null")
    void otherUserCannotDeposit() {
        when(service.get(1L)).thenReturn(ownedBy(7L));
        var ex = assertThrows(ResponseStatusException.class,
                () -> controller.deposit(8L, 1L, new AccountController.AmountRequest(BigDecimal.TEN)));
        assertEquals(403, ex.getStatusCode().value());
        verify(service, never()).credit(any(), any());
    }

    @Test
    void openPassesNullWhenNoBody() {
        controller.open(7L, null);
        verify(service).open(7L, null);
    }

    @Test
    void openPassesInitialDeposit() {
        controller.open(7L, new AccountController.OpenRequest(new BigDecimal("25")));
        verify(service).open(7L, new BigDecimal("25"));
    }

    @Test
    void listReturnsCallersAccounts() {
        List<Account> accounts = List.of(ownedBy(7L));
        when(service.listFor(7L)).thenReturn(accounts);
        assertEquals(accounts, controller.list(7L));
    }
}
