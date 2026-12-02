package com.bank.transaction;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TransferServiceTest {
    @Mock AccountClient accounts;
    @Mock NotificationClient notifications;
    @Mock TransactionRepository repo;
    @InjectMocks TransferService service;

    private static final BigDecimal TWENTY_FIVE = new BigDecimal("25.00");

    private AccountClient.AccountDto dto(long id, long owner) {
        return new AccountClient.AccountDto(id, owner, "ACC" + id, new BigDecimal("500.00"), "USD");
    }

    @SuppressWarnings("null")
    private void givenAccounts() {
        when(accounts.get(1L)).thenReturn(dto(1L, 10L));
        when(accounts.get(2L)).thenReturn(dto(2L, 20L));
        when(repo.save(any(Transaction.class))).thenAnswer(i -> i.getArgument(0));
    }

    @SuppressWarnings("null")
    private Transaction lastSaved() {
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(repo).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void successfulTransferMovesMoneyAndNotifiesBothUsers() {
        givenAccounts();

        Transaction tx = service.transfer(10L, 1L, 2L, new BigDecimal("25"));

        assertEquals("COMPLETED", tx.getStatus());
        assertEquals(TWENTY_FIVE, tx.getAmount());
        verify(accounts).debit(1L, TWENTY_FIVE);
        verify(accounts).credit(2L, TWENTY_FIVE);
        verify(notifications).notify(eq(10L), contains("sent"));
        verify(notifications).notify(eq(20L), contains("received"));
    }

    @Test
    void sameAccountIsRejected() {
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.transfer(10L, 1L, 1L, TWENTY_FIVE));
        assertEquals(400, ex.getStatusCode().value());
        verifyNoInteractions(accounts);
    }

    @Test
    void cannotSendFromSomeoneElsesAccount() {
        givenAccounts();
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.transfer(99L, 1L, 2L, TWENTY_FIVE));
        assertEquals(403, ex.getStatusCode().value());
        verify(accounts, never()).debit(any(), any());
    }

    @Test
    void missingDestinationAccountIsReported() {
        when(accounts.get(1L)).thenReturn(dto(1L, 10L));
        when(accounts.get(2L)).thenThrow(
                new RestClientResponseException("nf", 404, "Not Found", null, null, null));
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.transfer(10L, 1L, 2L, TWENTY_FIVE));
        assertEquals(404, ex.getStatusCode().value());
        verify(accounts, never()).debit(any(), any());
    }

    @Test
    void insufficientFundsIsRecordedAsFailed() {
        givenAccounts();
        doThrow(new RestClientResponseException("x", 422, "Unprocessable", null, null, null))
                .when(accounts).debit(eq(1L), any());

        var ex = assertThrows(ResponseStatusException.class,
                () -> service.transfer(10L, 1L, 2L, TWENTY_FIVE));

        assertEquals(422, ex.getStatusCode().value());
        assertEquals("FAILED", lastSaved().getStatus());
        verify(accounts, never()).credit(any(), any());
        verify(notifications, never()).notify(any(), anyString());
    }

    @Test
    void creditFailureRefundsTheSender() {
        givenAccounts();
        doThrow(new RuntimeException("boom")).when(accounts).credit(eq(2L), any());

        var ex = assertThrows(ResponseStatusException.class,
                () -> service.transfer(10L, 1L, 2L, TWENTY_FIVE));

        assertEquals(502, ex.getStatusCode().value());
        verify(accounts).credit(1L, TWENTY_FIVE);
        assertEquals("FAILED", lastSaved().getStatus());
        verify(notifications, never()).notify(any(), anyString());
    }

    @Test
    void accountServiceDownIsReportedAsUnavailable() {
        when(accounts.get(1L)).thenThrow(new ResourceAccessException("down"));
        var ex = assertThrows(ResponseStatusException.class,
                () -> service.transfer(10L, 1L, 2L, TWENTY_FIVE));
        assertEquals(503, ex.getStatusCode().value());
    }

    @Test
    void historyReturnsUsersTransactionsNewestFirst() {
        Transaction t = new Transaction(10L, 1L, 2L, TWENTY_FIVE, "COMPLETED", null);
        when(repo.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(t));
        assertEquals(List.of(t), service.history(10L));
    }
}
