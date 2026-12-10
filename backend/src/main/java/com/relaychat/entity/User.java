package com.relaychat.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "chat_users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 24)
    private String username;
    @Column(nullable = false, length = 40)
    private String displayName;
    @Column(nullable = false, length = 60)
    private String passwordHash;

    protected User() {}

    public User(String username, String displayName, String passwordHash) {
        this.username = username;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
    public String getPasswordHash() { return passwordHash; }
}
