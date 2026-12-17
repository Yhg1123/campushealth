package com.campus.health.service;

import com.campus.health.common.BusinessException;
import com.campus.health.storage.ObjectStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文件服务单元测试：存储选择、MinIO 降级、参数校验
 */
class FileServiceTest {

    private ObjectStorageService minio;
    private ObjectStorageService local;
    private FileService fileService;

    private MockMultipartFile file(String name) {
        return new MockMultipartFile("file", name, "image/png", "fake-image".getBytes(StandardCharsets.UTF_8));
    }

    @BeforeEach
    void setUp() {
        minio = mock(ObjectStorageService.class);
        local = mock(ObjectStorageService.class);
        when(minio.type()).thenReturn("minio");
        when(local.type()).thenReturn("local");
        fileService = new FileService(List.of(minio, local));
        ReflectionTestUtils.setField(fileService, "storageType", "minio");
    }

    @Test
    @DisplayName("MinIO 可用时优先走对象存储，并透传业务目录")
    void useMinioWhenAvailable() {
        when(minio.available()).thenReturn(true);
        when(minio.upload(any(), anyString())).thenReturn("/files/banner/20261217/a.png");

        String url = fileService.upload(file("banner.png"), "banner");

        assertThat(url).isEqualTo("/files/banner/20261217/a.png");
        assertThat(fileService.activeStorageType()).isEqualTo("minio");
        verify(local, never()).upload(any(), anyString());
    }

    @Test
    @DisplayName("MinIO 不可用时自动降级本地存储")
    void fallbackToLocal() {
        when(minio.available()).thenReturn(false);
        when(local.upload(any(), anyString())).thenReturn("/upload/common/20261217/a.png");

        String url = fileService.upload(file("a.png"));

        assertThat(url).startsWith("/upload/");
        assertThat(fileService.activeStorageType()).isEqualTo("local");
    }

    @Test
    @DisplayName("配置为 local 时直接走本地存储")
    void configuredLocal() {
        ReflectionTestUtils.setField(fileService, "storageType", "local");
        when(local.upload(any(), anyString())).thenReturn("/upload/a.png");

        assertThat(fileService.upload(file("a.png"))).isEqualTo("/upload/a.png");
    }

    @Test
    @DisplayName("空文件被拒绝")
    void emptyFile() {
        assertThatThrownBy(() -> fileService.upload(
                new MockMultipartFile("file", "a.png", "image/png", new byte[0])))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请选择");
        assertThatThrownBy(() -> fileService.upload(null)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("非法目录名回退为 common，避免越权写入")
    void invalidFolderFallback() {
        when(minio.available()).thenReturn(true);
        when(minio.upload(any(), anyString())).thenReturn("/files/common/a.png");

        fileService.upload(file("a.png"), "../../etc");

        verify(minio).upload(any(), org.mockito.ArgumentMatchers.eq("common"));
    }

    @Test
    @DisplayName("删除空 URL 不触发存储删除")
    void deleteBlank() {
        fileService.delete("");
        fileService.delete(null);
        verify(minio, never()).delete(anyString());
    }
}
