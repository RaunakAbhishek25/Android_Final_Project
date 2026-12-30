package com.reusex.app.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Chat {
    private String chatId;
    private List<String> participants = new ArrayList<>();
    private Map<String, String> participantNames = new HashMap<>();
    private String productId;
    private String productTitle;
    private String lastMessage;
    private String lastSenderId;
    private Map<String, Long> unreadCounts = new HashMap<>();
    private Timestamp updatedAt;

    public Chat() {}

    public String getChatId() { return chatId; }
    public void setChatId(String chatId) { this.chatId = chatId; }

    public List<String> getParticipants() { return participants != null ? participants : new ArrayList<>(); }
    public void setParticipants(List<String> participants) { this.participants = participants; }

    public Map<String, String> getParticipantNames() { return participantNames != null ? participantNames : new HashMap<>(); }
    public void setParticipantNames(Map<String, String> participantNames) { this.participantNames = participantNames; }

    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }

    public String getProductTitle() { return productTitle; }
    public void setProductTitle(String productTitle) { this.productTitle = productTitle; }

    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }

    public String getLastSenderId() { return lastSenderId; }
    public void setLastSenderId(String lastSenderId) { this.lastSenderId = lastSenderId; }

    public Map<String, Long> getUnreadCounts() { return unreadCounts != null ? unreadCounts : new HashMap<>(); }
    public void setUnreadCounts(Map<String, Long> unreadCounts) { this.unreadCounts = unreadCounts; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }
}
