package com.rgms.shared.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Giữ file trên đĩa và bản ghi DB khớp nhau theo kết quả transaction. */
@Slf4j
public final class TxFiles {

    private TxFiles() {
    }

    /** File đã ghi ra đĩa trước khi transaction commit → nếu rollback thì xoá. */
    public static void deleteOnRollback(Path path) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) deleteQuietly(path);
            }
        });
    }

    /** Chỉ xoá file vật lý sau khi việc xoá bản ghi DB đã commit. */
    public static void deleteAfterCommit(Path path) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteQuietly(path);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(path);
            }
        });
    }

    public static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Không thể xóa file vật lý: {}", path, e);
        }
    }
}
