package cn.campushealth;

import java.time.LocalDateTime;

/** 问诊消息实体，对应 consultation_messages 表。 */
public class ConsultationMessage {
    /** 消息自增主键。 */
    private Long id;
    /** 所属问诊编号。 */
    private String consultationId;
    /** 发送人用户编号；AI 候诊消息为空。 */
    private String senderId;
    /** 发送人角色：student、doctor、ai。 */
    private String senderRole;
    /** 消息内容。 */
    private String content;
    /** 发送时间。 */
    private LocalDateTime sentAt;
    /** AI 服务提供方，非 AI 消息为空字符串。 */
    private String aiProvider;
    /** AI 模型名称，非 AI 消息为空字符串。 */
    private String aiModel;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getConsultationId() { return consultationId; }
    public void setConsultationId(String consultationId) { this.consultationId = consultationId; }

    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }

    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }

    public String getAiProvider() { return aiProvider; }
    public void setAiProvider(String aiProvider) { this.aiProvider = aiProvider; }

    public String getAiModel() { return aiModel; }
    public void setAiModel(String aiModel) { this.aiModel = aiModel; }
}
