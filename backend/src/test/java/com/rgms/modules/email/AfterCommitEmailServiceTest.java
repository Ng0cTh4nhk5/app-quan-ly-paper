package com.rgms.modules.email;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AfterCommitEmailServiceTest {

    @Mock
    private EmailService emailService;

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Test
    void sendsImmediatelyWhenThereIsNoTransaction() {
        AfterCommitEmailService service = new AfterCommitEmailService(emailService);
        Map<String, Object> variables = Map.of("message", "test");

        service.send("user@test.local", "Subject", "generic", variables);

        verify(emailService).guiEmail("user@test.local", "Subject", "generic", variables);
    }

    @Test
    void defersDeliveryUntilTransactionCommits() {
        AfterCommitEmailService service = new AfterCommitEmailService(emailService);
        beginTransactionSynchronization();

        service.send("user@test.local", "Subject", "generic", Map.of("message", "test"));

        verifyNoInteractions(emailService);
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);
        verify(emailService).guiEmail(
                "user@test.local", "Subject", "generic", Map.of("message", "test"));
    }

    @Test
    void doesNotDeliverWhenTransactionRollsBack() {
        AfterCommitEmailService service = new AfterCommitEmailService(emailService);
        beginTransactionSynchronization();

        service.send("user@test.local", "Subject", "generic", Map.of("message", "test"));
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(synchronization -> synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verifyNoInteractions(emailService);
    }

    private void beginTransactionSynchronization() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
    }
}
