package com.bank.transaction;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionControllerTest {
    @Mock TransferService service;
    @InjectMocks TransactionController controller;

    @Test
    void transferPassesCallerAndRequestToService() {
        var req = new TransactionController.TransferRequest(1L, 2L, new BigDecimal("10"));
        controller.transfer(10L, req);
        verify(service).transfer(10L, 1L, 2L, new BigDecimal("10"));
    }

    @Test
    void historyReturnsCallersTransactions() {
        Transaction t = new Transaction(10L, 1L, 2L, BigDecimal.TEN, "COMPLETED", null);
        when(service.history(10L)).thenReturn(List.of(t));
        assertEquals(List.of(t), controller.history(10L));
    }
}
