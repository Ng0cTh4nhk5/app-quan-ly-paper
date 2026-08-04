package com.rgms.modules.email;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AfterCommitEmailService {

    private final EmailService emailService;

    public void send(String toEmail, String subject, String templateName, Map<String, Object> variables) {
        Map<String, Object> capturedVariables = variables == null ? null : new LinkedHashMap<>(variables);
        Runnable delivery = () -> emailService.guiEmail(toEmail, subject, templateName, capturedVariables);

        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    delivery.run();
                }
            });
            return;
        }

        delivery.run();
    }
}
