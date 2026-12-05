package com.chatbot.web;
import com.chatbot.model.User;
import com.chatbot.repo.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/auth")
public class AuthController {
  public record RegisterReq(
    @NotBlank(message = "Username required") @Size(min = 3, max = 30, message = "Username 3-30 characters ka ho") @Pattern(regexp = "^[A-Za-z0-9_.-]+$", message = "Username me sirf letters, numbers, _ . - allowed hain") String username,
    @NotBlank(message = "Password required") @Size(min = 6, max = 100, message = "Password kam se kam 6 characters ka ho") String password) {}
  private final UserRepository users; private final PasswordEncoder enc;
  public AuthController(UserRepository users, PasswordEncoder enc) { this.users = users; this.enc = enc; }

  @PostMapping("/register")
  public Map<String, String> register(@Valid @RequestBody RegisterReq r) {
    if (users.existsByUsername(r.username())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Ye username already le liya gaya hai");
    User u = new User(); u.username = r.username(); u.passwordHash = enc.encode(r.password()); users.save(u);
    return Map.of("username", u.username);
  }

  @GetMapping("/me")
  public Map<String, String> me(Authentication a) { return Map.of("username", a.getName()); }
}
