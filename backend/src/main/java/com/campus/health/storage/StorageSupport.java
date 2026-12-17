package com.campus.health.storage;

import com.campus.health.common.BusinessException;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 存储相关的纯函数工具：扩展名校验、对象键生成
 *
 * <p>抽成无状态工具类，便于单元测试直接覆盖边界情况（大写后缀、无后缀、可执行文件拦截等）。</p>
 */
public final class StorageSupport {

    /** 允许上传的扩展名：图片 + 常见文档（体检报告 PDF） */
    private static final Set<String> ALLOWED = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "pdf");

    /** 体检报告类文件允许的后缀 */
    private static final Set<String> DOCUMENTS = Set.of("pdf");

    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyyMMdd");

    private StorageSupport() {
    }

    /** 取文件扩展名（小写、不含点）；无扩展名返回空串；带路径的只取最后一段，防止路径穿越 */
    public static String extension(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            return "";
        }
        String cleaned = StringUtils.cleanPath(originalFilename);
        if (cleaned.contains("/")) {
            cleaned = cleaned.substring(cleaned.lastIndexOf('/') + 1);
        }
        int index = cleaned.lastIndexOf('.');
        if (index < 0 || index == cleaned.length() - 1) {
            return "";
        }
        return cleaned.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    /** 校验扩展名，不合法直接抛业务异常 */
    public static String requireAllowed(String originalFilename) {
        String ext = extension(originalFilename);
        if (!ALLOWED.contains(ext)) {
            throw new BusinessException("仅支持 jpg / png / gif / webp / bmp 图片或 pdf 文档");
        }
        return ext;
    }

    public static boolean isDocument(String ext) {
        return DOCUMENTS.contains(ext);
    }

    /** 生成对象键：folder/yyyyMMdd/uuid.ext，保证同名文件不覆盖 */
    public static String objectKey(String folder, String ext) {
        String safeFolder = StringUtils.hasText(folder) ? folder.trim().replaceAll("[^a-zA-Z0-9_-]", "") : "common";
        if (!StringUtils.hasText(safeFolder)) {
            safeFolder = "common";
        }
        String name = UUID.randomUUID().toString().replace("-", "");
        return safeFolder + "/" + LocalDate.now().format(DATE_PATH) + "/" + name + "." + ext;
    }

    /** 从访问 URL 反推对象键：去掉公共前缀 */
    public static String keyFromUrl(String url, String publicPrefix) {
        if (!StringUtils.hasText(url) || !StringUtils.hasText(publicPrefix)) {
            return null;
        }
        if (!url.startsWith(publicPrefix)) {
            return null;
        }
        String key = url.substring(publicPrefix.length());
        return StringUtils.hasText(key) ? key : null;
    }

    /** 内容类型推断，供对象存储设置 Content-Type */
    public static String contentType(String ext) {
        return switch (ext) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "bmp" -> "image/bmp";
            case "pdf" -> "application/pdf";
            default -> "application/octet-stream";
        };
    }

    /** 目录白名单，防止通过 folder 参数写入任意路径 */
    public static boolean validFolder(String folder) {
        return StringUtils.hasText(folder) && folder.matches("[a-zA-Z0-9_-]{1,32}");
    }

    public static List<String> allowedExtensions() {
        return ALLOWED.stream().sorted().toList();
    }
}
