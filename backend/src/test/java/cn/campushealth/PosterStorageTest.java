package cn.campushealth;

import java.nio.file.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;

// 【后端】【活动海报】【MinIO】校验旧图兼容、回滚清理与故障降级。
class PosterStorageTest {
    @TempDir Path root;
    final String name = "PI0123456789abcdef01234567.jpg";
    final byte[] bytes = {1, 2, 3};

    @Test void localRollbackAndPathValidation() throws Exception {
        var storage = new PosterStorage(root.toString(), "", "campus-health", "", "");
        TransactionSynchronizationManager.initSynchronization();
        try {
            storage.save(name, bytes);
            assertArrayEquals(bytes, storage.read(name));
            assertThrows(ApiException.class, () -> storage.read("../" + name));
            TransactionSynchronizationManager.getSynchronizations().forEach(
                sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            assertEquals(404, assertThrows(ApiException.class, () -> storage.read(name)).status);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test void unavailableBucketAllowsLegacyReadButRejectsNewUpload() throws Exception {
        var storage = new PosterStorage(root.toString(), "http://127.0.0.1:1", "campus-health",
            UUID.randomUUID().toString(), UUID.randomUUID().toString());
        assertEquals(503, assertThrows(ApiException.class, () -> storage.save(name, bytes)).status);
        var copy = root.resolve("posters").resolve(name);
        assertFalse(Files.exists(copy));
        Files.write(copy, bytes);
        assertArrayEquals(bytes, storage.read(name));
    }

    @Test void partialConfigurationFailsClosed() {
        assertThrows(IllegalStateException.class,
            () -> new PosterStorage(root.toString(), "http://127.0.0.1:9000", "campus-health", "", ""));
    }
}
