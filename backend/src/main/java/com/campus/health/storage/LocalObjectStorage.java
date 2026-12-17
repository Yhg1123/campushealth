package com.campus.health.storage;

import com.campus.health.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 本地磁盘存储实现（备用方案）
 *
 * <p>当 MinIO 未部署或不可达时自动降级到此实现，保证开发环境"开箱即用"，
 * 也方便在没有对象存储的机器上运行本系统。</p>
 */
@Slf4j
@Component
public class LocalObjectStorage implements ObjectStorageService {

    @Value("${health.storage.local.path:./upload/}")
    private String uploadPath;

    @Value("${health.storage.local.url-prefix:/upload/}")
    private String urlPrefix;

    @Override
    public String type() {
        return "local";
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public String upload(MultipartFile file, String folder) {
        String ext = StorageSupport.requireAllowed(file.getOriginalFilename());
        String objectKey = StorageSupport.objectKey(folder, ext);
        Path target = Paths.get(uploadPath, objectKey).toAbsolutePath().normalize();
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target.toFile());
        } catch (IOException e) {
            log.error("本地保存文件失败：{}", e.getMessage());
            throw new BusinessException("文件上传失败：" + e.getMessage());
        }
        return urlPrefix + objectKey;
    }

    @Override
    public void delete(String url) {
        String objectKey = StorageSupport.keyFromUrl(url, urlPrefix);
        if (objectKey == null) {
            return;
        }
        try {
            Files.deleteIfExists(Paths.get(uploadPath, objectKey).toAbsolutePath().normalize());
        } catch (IOException e) {
            log.debug("删除本地文件失败：{}", e.getMessage());
        }
    }
}
