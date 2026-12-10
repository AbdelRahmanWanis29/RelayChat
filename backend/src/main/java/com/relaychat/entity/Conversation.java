package com.relaychat.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "conversations")
public class Conversation {
    public enum Kind { DIRECT, GROUP }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 8)
    private Kind kind;
    @Column(length = 48)
    private String name;
    @Column(unique = true)
    private String directKey;
    @Column(nullable = false)
    private long lastSequence;

    protected Conversation() {}

    public Conversation(Kind kind, String name, String directKey) {
        this.kind = kind;
        this.name = name;
        this.directKey = directKey;
    }

    public long nextSequence() { return ++lastSequence; }
    public Long getId() { return id; }
    public Kind getKind() { return kind; }
    public String getName() { return name; }
}
