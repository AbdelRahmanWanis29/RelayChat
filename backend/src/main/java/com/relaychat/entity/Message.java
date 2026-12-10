package com.relaychat.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "messages", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"conversation_id", "message_sequence"}),
    @UniqueConstraint(columnNames = {"conversation_id", "sender_id", "client_message_id"})
})
public class Message {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id")
    private Conversation conversation;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id")
    private User sender;
    @Column(name = "client_message_id", nullable = false)
    private UUID clientMessageId;
    @Column(name = "message_sequence", nullable = false)
    private long sequence;
    @Column(nullable = false, length = 4000)
    private String content;
    @Column(nullable = false)
    private long sentAt;
    @Column(name = "reply_to_sequence")
    private Long replyTo;

    protected Message() {}

    public Message(Conversation conversation, User sender, UUID clientMessageId, long sequence, String content, Long replyTo) {
        this.conversation = conversation;
        this.sender = sender;
        this.clientMessageId = clientMessageId;
        this.sequence = sequence;
        this.content = content;
        this.replyTo = replyTo;
        this.sentAt = System.currentTimeMillis();
    }

    public Long getId() { return id; }
    public Conversation getConversation() { return conversation; }
    public User getSender() { return sender; }
    public UUID getClientMessageId() { return clientMessageId; }
    public long getSequence() { return sequence; }
    public String getContent() { return content; }
    public long getSentAt() { return sentAt; }
    public Long getReplyTo() { return replyTo; }
}
