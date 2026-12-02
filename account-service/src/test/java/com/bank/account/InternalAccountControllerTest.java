package com.bank.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class InternalAccountControllerTest {
    @Mock AccountService service;
    @InjectMocks InternalAccountController controller;

    @Test
    void getDelegatesToService() {
        controller.get(1L);
        verify(service).get(1L);
    }

    @Test
    void debitDelegatesToService() {
        controller.debit(1L, new AccountController.AmountRequest(new BigDecimal("5")));
        verify(service).debit(1L, new BigDecimal("5"));
    }

    @Test
    void creditDelegatesToService() {
        controller.credit(1L, new AccountController.AmountRequest(new BigDecimal("5")));
        verify(service).credit(1L, new BigDecimal("5"));
    }
}
