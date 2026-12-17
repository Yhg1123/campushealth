package com.campus.health.storage;

import com.campus.health.common.BusinessException;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.SetBucketPolicyArgs;
import io.minio.errors.ErrorResponseException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

/**
 * MinIO 对象存储实现
 *
 * <p>启动时自动建桶并设置只读访问策略；上传后返回 {@code 公共前缀 + 对象键}，
 * 由 Nginx 将 {@code /files/} 反代到 MinIO，前端无需感知存储细节。</p>
 */
@Slf4j
@Component
public class MinioObjectStorage implements ObjectStorageService {

    @Value("${health.storage.minio.endpoint:http://127.0.0.1:9000}")
    private String endpoint;

    @Value("${health.storage.minio.access-key:minioadmin}")
    private String accessKey;

    @Value("${health.storage.minio.secret-key:minioadmin}")
    private String secretKey;

    @Value("${health.storage.minio.bucket:health}")
    private String bucket;

    @Value("${health.storage.public-prefix:/files/}")
    private String publicPrefix;

    private MinioClient client;
    private volatile boolean ready = false;

    @PostConstruct
    public void init() {
        try {
            this.client = MinioClient.builder()
                    .endpoint(endpoint)
                    .credentials(accessKey, secretKey)
                    .build();
            ensureBucket();
            this.ready = true;
            log.info("MinIO 已就绪：endpoint={}, bucket={}", endpoint, bucket);
        } catch (Exception e) {
            this.ready = false;
            log.warn("MinIO 初始化失败，文件上传将降级为本地存储：{}", e.getMessage());
        }
    }

    private void ensureBucket() throws Exception {
        boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            log.info("已创建 MinIO 桶：{}", bucket);
        }
        // 只开放 GetObject（读取），不允许匿名写入；生产环境可改为私有桶 + 预签名 URL
        String policy = """
                {"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":{"AWS":["*"]},
                "Action":["s3:GetObject"],"Resource":["arn:aws:s3:::%s/*"]}]}
                """.formatted(bucket);
        client.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(policy).build());
    }

    @Override
    public String type() {
        return "minio";
    }

    @Override
    public boolean available() {
        return ready && client != null;
    }

    @Override
    public String upload(MultipartFile file, String folder) {
        if (!available()) {
            throw new BusinessException("对象存储暂不可用，请稍后重试");
        }
        String ext = StorageSupport.requireAllowed(file.getOriginalFilename());
        String objectKey = StorageSupport.objectKey(folder, ext);
        try (InputStream in = file.getInputStream()) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(in, file.getSize(), -1)
                    .contentType(StorageSupport.contentType(ext))
                    .build());
        } catch (Exception e) {
            log.error("上传到 MinIO 失败：{}", e.getMessage());
            throw new BusinessException("文件上传失败，请稍后重试");
        }
        return publicPrefix + objectKey;
    }

    @Override
    public void delete(String url) {
        String objectKey = StorageSupport.keyFromUrl(url, publicPrefix);
        if (objectKey == null || !available()) {
            return;
        }
        try {
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(objectKey).build());
        } catch (ErrorResponseException e) {
            log.debug("对象不存在，跳过删除：{}", objectKey);
        } catch (Exception e) {
            log.warn("删除 MinIO 对象失败：{}", e.getMessage());
        }
    }

    public String getBucket() {
        return bucket;
    }
}
