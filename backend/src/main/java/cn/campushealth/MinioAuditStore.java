package cn.campushealth;

import io.minio.GetObjectArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.errors.ErrorResponseException;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="campus.minio.enabled", havingValue="true")
class MinioAuditStore {
    private final MinioClient client;
    private final String bucket;
    private final String root;
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    record Snapshot(String id, String time, long bytes) {}

    MinioAuditStore(@Value("${campus.minio.endpoint}") String endpoint,
                    @Value("${campus.minio.access-key}") String accessKey,
                    @Value("${campus.minio.secret-key}") String secretKey,
                    @Value("${campus.minio.bucket:campus-audit}") String bucket,
                    @Value("${campus.instance}") String instance,
                    @Value("${campus.project-id}") String project) {
        client = MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey).build();
        client.setTimeout(3000, 6000, 6000);
        this.bucket = bucket;
        // 隔离测试使用独立实例目录。正式服务按项目共享归档。
        root = "audit/" + (instance.startsWith("campus_health_test_") ? instance : project) + "/";
    }

    List<Snapshot> list(LocalDate day) {
        String prefix = root + day + "/";
        List<Snapshot> snapshots = new ArrayList<>();
        try {
            for (var entry : client.listObjects(ListObjectsArgs.builder().bucket(bucket).prefix(prefix).build())) {
                var item = entry.get();
                String file = item.objectName().substring(prefix.length());
                if (!file.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.csv")) continue;
                snapshots.add(new Snapshot(file.substring(0,36),
                        item.lastModified().withZoneSameInstant(Database.ZONE).format(DISPLAY), item.size()));
            }
        } catch (Exception e) {
            throw storageError(e);
        }
        snapshots.sort(Comparator.comparing(Snapshot::time).reversed());
        return snapshots;
    }

    void save(LocalDate day, UUID id, byte[] csv) {
        if (csv.length > MAX_BYTES) throw new ApiException(413, "归档文件超过大小限制。");
        try {
            client.putObject(PutObjectArgs.builder().bucket(bucket).object(root + day + "/" + id + ".csv")
                    .stream(new ByteArrayInputStream(csv), csv.length, -1).contentType("text/csv; charset=UTF-8").build());
        } catch (Exception e) {
            throw storageError(e);
        }
    }

    byte[] read(LocalDate day, UUID id) {
        try (var stream = client.getObject(GetObjectArgs.builder().bucket(bucket)
                .object(root + day + "/" + id + ".csv").build())) {
            byte[] csv = stream.readNBytes(MAX_BYTES + 1);
            if (csv.length > MAX_BYTES) throw new ApiException(413, "归档文件超过大小限制。");
            return csv;
        } catch (Exception e) {
            throw storageError(e);
        }
    }

    private ApiException storageError(Exception e) {
        if (e instanceof ApiException business) return business;
        if (e instanceof ErrorResponseException err && "NoSuchKey".equals(err.errorResponse().code()))
            return new ApiException(404,"未找到该归档文件。");
        return new ApiException(503, "日志归档服务暂不可用，请稍后重试。");
    }
}
