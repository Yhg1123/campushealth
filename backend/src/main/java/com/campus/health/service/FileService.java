package com.campus.health.service;

import com.campus.health.common.BusinessException;
import com.campus.health.storage.ObjectStorageService;
import com.campus.health.storage.StorageSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 文件上传（体检报告、问诊图片、轮播图等）
 *
 * <p>业务层不直接依赖 MinIO：按配置选择存储实现，MinIO 不可用时自动降级到本地磁盘，
 * 并通过 WARN 日志提示运维。这样"本地能跑、服务器用对象存储"两种环境共用一套代码。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    private final List<ObjectStorageService> storages;

    @Value("${health.storage.type:minio}")
    private String storageType;

    public String upload(MultipartFile file) {
        return upload(file, "common");
    }

    public String upload(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }
        String safeFolder = StorageSupport.validFolder(folder) ? folder : "common";
        return activeStorage().upload(file, safeFolder);
    }

    public void delete(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        activeStorage().delete(url);
    }

    /** 当前生效的存储实现 */
    public ObjectStorageService activeStorage() {
        ObjectStorageService configured = storages.stream()
                .filter(s -> s.type().equalsIgnoreCase(storageType))
                .findFirst()
                .orElse(null);
        if (configured != null && configured.available()) {
            return configured;
        }
        if (configured != null) {
            log.warn("存储实现 [{}] 当前不可用，已降级为本地磁盘存储", storageType);
        }
        return storages.stream()
                .filter(s -> "local".equals(s.type()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("未找到可用的文件存储实现"));
    }

    /** 当前存储类型，供上传接口回传给前端做展示 */
    public String activeStorageType() {
        return activeStorage().type();
    }
}
