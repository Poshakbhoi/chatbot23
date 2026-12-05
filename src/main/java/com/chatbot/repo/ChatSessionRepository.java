package com.chatbot.repo;
import com.chatbot.model.ChatSession;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {
  List<ChatSession> findByUserIdOrderByIdDesc(Long userId);
  Optional<ChatSession> findByIdAndUserId(Long id, Long userId);
}
