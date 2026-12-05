package com.chatbot.model;
import jakarta.persistence.*;
@Entity
public class ChatSession {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
  public String title;
  @ManyToOne(fetch = FetchType.LAZY, optional = false) public User user;
}
