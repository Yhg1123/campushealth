package com.example.questionnaire.enums;

/**
 * 题型：SINGLE 单选、MULTIPLE 多选、TEXT 简答、RATING 评分（1~5）。
 */
public enum QuestionType {
    SINGLE(true),
    MULTIPLE(true),
    TEXT(false),
    RATING(false);

    private final boolean choice;

    QuestionType(boolean choice) {
        this.choice = choice;
    }

    public boolean isChoice() {
        return choice;
    }

    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (QuestionType type : values()) {
            if (type.name().equals(value)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isChoice(String value) {
        if (value == null) {
            return false;
        }
        for (QuestionType type : values()) {
            if (type.name().equals(value)) {
                return type.choice;
            }
        }
        return false;
    }
}
