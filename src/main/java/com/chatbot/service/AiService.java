package com.chatbot.service;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class AiService {
  public record AiMessage(String role, String content) {}
  private static final Logger log = LoggerFactory.getLogger(AiService.class);
  private static final String SYSTEM = "You are a friendly, helpful assistant. Reply in the user's language (Hinglish is fine). Use markdown and code blocks when useful.";
  @Value("${ai.provider:demo}") private String provider;
  @Value("${ai.api-key:}") private String apiKey;
  @Value("${ai.model:}") private String model;
  private final RestClient http;

  public AiService() {
    SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
    f.setConnectTimeout(10000); f.setReadTimeout(60000);
    http = RestClient.builder().requestFactory(f).build();
  }

  public String reply(List<AiMessage> history) {
    String p = provider.toLowerCase();
    if (apiKey.isBlank() || (!p.equals("gemini") && !p.equals("openai"))) return demo(history);
    try {
      String out = p.equals("gemini") ? gemini(history) : openai(history);
      return out.isBlank() ? "(AI ne khali response diya, dobara try karein)" : out;
    } catch (Exception e) {
      log.error("AI call failed", e);
      return "⚠️ AI se response nahi mil paya. API key / model / internet check karein. (" + e.getMessage() + ")";
    }
  }

  private String gemini(List<AiMessage> h) {
    String m = model.isBlank() ? "gemini-2.5-flash" : model;
    List<Map<String, Object>> contents = new ArrayList<>();
    for (AiMessage a : h) contents.add(Map.of("role", a.role().equals("assistant") ? "model" : "user", "parts", List.of(Map.of("text", a.content()))));
    Map<String, Object> body = Map.of("systemInstruction", Map.of("parts", List.of(Map.of("text", SYSTEM))), "contents", contents);
    JsonNode n = http.post().uri("https://generativelanguage.googleapis.com/v1beta/models/" + m + ":generateContent")
      .header("x-goog-api-key", apiKey).body(body).retrieve().body(JsonNode.class);
    return n.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
  }

  private String openai(List<AiMessage> h) {
    List<Map<String, String>> msgs = new ArrayList<>();
    msgs.add(Map.of("role", "system", "content", SYSTEM));
    for (AiMessage a : h) msgs.add(Map.of("role", a.role(), "content", a.content()));
    Map<String, Object> body = Map.of("model", model.isBlank() ? "gpt-4o-mini" : model, "messages", msgs);
    JsonNode n = http.post().uri("https://api.openai.com/v1/chat/completions")
      .header("Authorization", "Bearer " + apiKey).body(body).retrieve().body(JsonNode.class);
    return n.path("choices").path(0).path("message").path("content").asText("");
  }

  private String demo(List<AiMessage> h) {
    String last = h.get(h.size() - 1).content();
    return "🤖 **Demo mode** — aapne likha: \"" + last + "\"\n\nReal AI replies ke liye ye set karein:\n- `AI_PROVIDER=gemini` (ya `openai`)\n- `AI_API_KEY=<your key>`\n\nPhir app restart karein.";
  }
}
