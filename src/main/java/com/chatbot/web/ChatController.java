package com.chatbot.web;
import com.chatbot.model.*;
import com.chatbot.repo.*;
import com.chatbot.service.AiService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/chats")
public class ChatController {
  public record Msg(Long id, String role, String content) {}
  public record Chat(Long id, String title) {}
  public record SendReq(@NotBlank(message = "Message khali hai") @Size(max = 4000, message = "Message 4000 characters se chhota rakhein") String content) {}
  private final UserRepository users; private final ChatSessionRepository chats; private final ChatMessageRepository msgs; private final AiService ai;
  public ChatController(UserRepository u, ChatSessionRepository c, ChatMessageRepository m, AiService ai) { users = u; chats = c; msgs = m; this.ai = ai; }

  private User me(Authentication a) { return users.findByUsername(a.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)); }
  private ChatSession own(Long id, Authentication a) { return chats.findByIdAndUserId(id, me(a).id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat nahi mila")); }
  private ChatMessage save(ChatSession s, String role, String text) { ChatMessage m = new ChatMessage(); m.session = s; m.role = role; m.content = text; return msgs.save(m); }

  @GetMapping public List<Chat> list(Authentication a) { return chats.findByUserIdOrderByIdDesc(me(a).id).stream().map(c -> new Chat(c.id, c.title)).toList(); }

  @PostMapping public Chat create(Authentication a) { ChatSession s = new ChatSession(); s.user = me(a); s.title = "New chat"; chats.save(s); return new Chat(s.id, s.title); }

  @GetMapping("/{id}/messages")
  public List<Msg> messages(@PathVariable Long id, Authentication a) { own(id, a); return msgs.findBySessionIdOrderByIdAsc(id).stream().map(m -> new Msg(m.id, m.role, m.content)).toList(); }

  @PostMapping("/{id}/messages")
  public Map<String, Object> send(@PathVariable Long id, @Valid @RequestBody SendReq r, Authentication a) {
    ChatSession s = own(id, a);
    String text = r.content().trim();
    save(s, "user", text);
    if ("New chat".equals(s.title)) { s.title = text.length() > 40 ? text.substring(0, 40) + "…" : text; chats.save(s); }
    List<ChatMessage> hist = msgs.findBySessionIdOrderByIdAsc(id);
    List<AiService.AiMessage> ctx = hist.stream().skip(Math.max(0, hist.size() - 20)).map(m -> new AiService.AiMessage(m.role, m.content)).toList();
    ChatMessage bot = save(s, "assistant", ai.reply(ctx));
    return Map.of("reply", new Msg(bot.id, bot.role, bot.content), "title", s.title);
  }

  @DeleteMapping("/{id}") @Transactional
  public void delete(@PathVariable Long id, Authentication a) { ChatSession s = own(id, a); msgs.deleteBySessionId(id); chats.delete(s); }
}
