package com.chatbot.repo;
import com.chatbot.model.ChatMessage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
  List<ChatMessage> findBySessionIdOrderByIdAsc(Long sessionId);
  void deleteBySessionId(Long sessionId);
}
