package com.campus.health.storage;

import com.campus.health.common.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 存储工具类单元测试：扩展名校验、对象键生成、URL 反解
 */
class StorageSupportTest {

    @Test
    @DisplayName("扩展名统一转小写并可处理大写/无后缀/路径穿越")
    void extension() {
        assertThat(StorageSupport.extension("report.PNG")).isEqualTo("png");
        assertThat(StorageSupport.extension("体检报告.pdf")).isEqualTo("pdf");
        assertThat(StorageSupport.extension("noext")).isEmpty();
        assertThat(StorageSupport.extension("trailing.")).isEmpty();
        assertThat(StorageSupport.extension(null)).isEmpty();
        assertThat(StorageSupport.extension("../../etc/passwd")).isEmpty();
    }

    @Test
    @DisplayName("只允许图片与 PDF，可执行文件被拦截")
    void requireAllowed() {
        assertThat(StorageSupport.requireAllowed("a.jpg")).isEqualTo("jpg");
        assertThat(StorageSupport.requireAllowed("b.JPEG")).isEqualTo("jpeg");
        assertThat(StorageSupport.requireAllowed("c.pdf")).isEqualTo("pdf");

        assertThatThrownBy(() -> StorageSupport.requireAllowed("shell.sh"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("仅支持");
        assertThatThrownBy(() -> StorageSupport.requireAllowed("virus.exe"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> StorageSupport.requireAllowed("noext"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("对象键结构为 folder/日期/uuid.ext 且不重复")
    void objectKey() {
        String key = StorageSupport.objectKey("banner", "png");
        assertThat(key).matches("banner/\\d{8}/[0-9a-f]{32}\\.png");

        Set<String> keys = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            keys.add(StorageSupport.objectKey("avatar", "jpg"));
        }
        assertThat(keys).hasSize(50);
    }

    @Test
    @DisplayName("非法目录名回退到 common，避免任意路径写入")
    void objectKeyFolderSanitize() {
        assertThat(StorageSupport.objectKey("../../etc", "png")).startsWith("etc/");
        assertThat(StorageSupport.objectKey("", "png")).startsWith("common/");
        assertThat(StorageSupport.objectKey(null, "png")).startsWith("common/");
        assertThat(StorageSupport.validFolder("banner")).isTrue();
        assertThat(StorageSupport.validFolder("a/b")).isFalse();
        assertThat(StorageSupport.validFolder("中文目录")).isFalse();
    }

    @Test
    @DisplayName("从访问 URL 反解对象键，前缀不符则返回 null")
    void keyFromUrl() {
        assertThat(StorageSupport.keyFromUrl("/files/banner/20261217/a.png", "/files/"))
                .isEqualTo("banner/20261217/a.png");
        assertThat(StorageSupport.keyFromUrl("/upload/banner/a.png", "/files/")).isNull();
        assertThat(StorageSupport.keyFromUrl("/files/", "/files/")).isNull();
        assertThat(StorageSupport.keyFromUrl(null, "/files/")).isNull();
    }

    @Test
    @DisplayName("Content-Type 推断正确")
    void contentType() {
        assertThat(StorageSupport.contentType("jpg")).isEqualTo("image/jpeg");
        assertThat(StorageSupport.contentType("png")).isEqualTo("image/png");
        assertThat(StorageSupport.contentType("pdf")).isEqualTo("application/pdf");
        assertThat(StorageSupport.contentType("unknown")).isEqualTo("application/octet-stream");
        assertThat(StorageSupport.allowedExtensions()).contains("jpg", "pdf");
    }
}
