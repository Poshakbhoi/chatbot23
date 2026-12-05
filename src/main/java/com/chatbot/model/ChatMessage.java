package com.chatbot.model;
import jakarta.persistence.*;
@Entity
public class ChatMessage {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
  @ManyToOne(fetch = FetchType.LAZY, optional = false) public ChatSession session;
  public String role;
  @Column(columnDefinition = "TEXT") public String content;
}
