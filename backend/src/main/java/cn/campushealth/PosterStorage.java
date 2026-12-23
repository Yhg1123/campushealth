package cn.campushealth;

import io.minio.*;
import java.io.*;
import java.nio.file.*;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// 【后端】【活动海报】【MinIO】私有桶为主，保留同名本地副本供归档、旧图读取和故障降级。
@Component
final class PosterStorage {
    private static final org.slf4j.Logger log = LoggerFactory.getLogger(PosterStorage.class);
    private final Path directory;
    private final MinioClient client;
    private final String bucket;

    PosterStorage(@Value("${campus.media-root:.runtime/media}") String root,
                  @Value("${campus.minio.endpoint:}") String endpoint,
                  @Value("${campus.minio.bucket:campus-health}") String bucket,
                  @Value("${campus.minio.access-key:}") String access,
                  @Value("${campus.minio.secret-key:}") String secret) {
        directory = Path.of(root).toAbsolutePath().normalize().resolve("posters");
        this.bucket = bucket;
        if (endpoint.isBlank() && access.isBlank() && secret.isBlank()) {
            client = null;
            return;
        }
        if (endpoint.isBlank() || bucket.isBlank() || access.isBlank() || secret.isBlank())
            throw new IllegalStateException("MinIO 配置不完整");
        client = MinioClient.builder().endpoint(endpoint).region("us-east-1").credentials(access, secret).build();
        client.setTimeout(1500, 4000, 4000);
        log.info("海报存储已启用 MinIO，桶名 {}", bucket);
    }

    private Path path(String name) {
        if (!name.matches("PI[a-f0-9]{24}\\.jpg")) throw new ApiException(404, "海报图片暂不可用。");
        return directory.resolve(name);
    }

    void save(String name, byte[] data) {
        Path copy = path(name);
        try {
            Files.createDirectories(directory);
            Files.createFile(copy);
        } catch (IOException e) {
            throw new ApiException(503, "无法创建海报副本。");
        }
        try {
            Files.write(copy, data);
            if (client != null) {
                client.putObject(PutObjectArgs.builder().bucket(bucket).object("posters/" + name)
                    .contentType("image/jpeg").stream(new ByteArrayInputStream(data), data.length, -1).build());
            }
        } catch (Exception e) {
            cleanup(copy, false);
            log.warn("海报写入失败 {}", e.getClass().getSimpleName());
            throw new ApiException(503, "海报存储暂不可用，请稍后重试。");
        }
        // 数据库提交前发生异常时，清理已经成功写入的文件和对象。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) cleanup(copy, true);
            }
        });
    }

    private void cleanup(Path copy, boolean uploaded) {
        try { Files.deleteIfExists(copy); }
        catch (IOException e) { log.warn("海报副本需要清理 {}", copy.getFileName()); }
        if (uploaded && client != null) {
            try {
                client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object("posters/" + copy.getFileName()).build());
            } catch (Exception e) { log.warn("海报对象需要清理 {}", copy.getFileName()); }
        }
    }

    byte[] read(String name) throws IOException {
        Path copy = path(name);
        if (client != null) {
            try (var in = client.getObject(GetObjectArgs.builder().bucket(bucket).object("posters/" + name).build())) {
                return in.readAllBytes();
            } catch (Exception e) {
                log.warn("MinIO 读取失败，尝试本地海报副本 {}", e.getClass().getSimpleName());
                if (!Files.isRegularFile(copy, LinkOption.NOFOLLOW_LINKS))
                    throw new ApiException(503, "海报存储暂不可用。");
            }
        }
        if (!Files.isRegularFile(copy, LinkOption.NOFOLLOW_LINKS)) throw new ApiException(404, "海报图片暂不可用。");
        return Files.readAllBytes(copy);
    }
}
