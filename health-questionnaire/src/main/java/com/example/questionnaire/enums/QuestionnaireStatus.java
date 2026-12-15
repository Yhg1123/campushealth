package com.example.questionnaire.enums;

/**
 * 问卷状态：草稿 -> 已发布 -> 已关闭，不允许回退。
 */
public enum QuestionnaireStatus {
    DRAFT(0, "草稿"),
    PUBLISHED(1, "已发布"),
    CLOSED(2, "已关闭");

    private final int code;
    private final String text;

    QuestionnaireStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static boolean isValidCode(Integer code) {
        if (code == null) {
            return false;
        }
        for (QuestionnaireStatus status : values()) {
            if (status.code == code) {
                return true;
            }
        }
        return false;
    }

    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (QuestionnaireStatus status : values()) {
            if (status.code == code) {
                return status.text;
            }
        }
        return "未知";
    }
}
