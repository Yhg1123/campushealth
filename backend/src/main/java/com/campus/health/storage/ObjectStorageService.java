package com.campus.health.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 对象存储抽象：屏蔽 MinIO 与本地磁盘差异，业务层只依赖该接口
 */
public interface ObjectStorageService {

    /** 存储类型标识：minio / local */
    String type();

    /** 存储服务是否可用（网络或权限异常时返回 false，由上层降级） */
    boolean available();

    /**
     * 上传文件
     *
     * @param file   上传文件
     * @param folder 业务目录，如 banner / avatar / report
     * @return 可直接访问的 URL
     */
    String upload(MultipartFile file, String folder);

    /** 删除文件（入参为 upload 返回的 URL，非法或不存在时静默忽略） */
    void delete(String url);
}
