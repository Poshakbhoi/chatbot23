package com.chatbot.config;
import com.chatbot.repo.UserRepository;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
  @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

  @Bean UserDetailsService userDetailsService(UserRepository users) {
    return name -> users.findByUsername(name)
      .map(u -> org.springframework.security.core.userdetails.User.withUsername(u.username).password(u.passwordHash).roles("USER").build())
      .orElseThrow(() -> new UsernameNotFoundException("not found"));
  }

  @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
    http.csrf(c -> c.disable())
      .authorizeHttpRequests(a -> a
        .requestMatchers("/login.html", "/css/**", "/js/**", "/favicon.ico", "/error", "/api/auth/register").permitAll()
        .anyRequest().authenticated())
      .formLogin(f -> f.loginPage("/login.html").loginProcessingUrl("/api/auth/login").permitAll()
        .successHandler((rq, rs, au) -> { rs.setStatus(200); rs.setContentType("application/json"); rs.getWriter().write("{\"ok\":true}"); })
        .failureHandler((rq, rs, ex) -> { rs.setStatus(401); rs.setContentType("application/json"); rs.getWriter().write("{\"message\":\"Username ya password galat hai\"}"); }))
      .logout(l -> l.logoutUrl("/api/auth/logout").logoutSuccessHandler((rq, rs, au) -> rs.setStatus(200)))
      .exceptionHandling(e -> e.authenticationEntryPoint((rq, rs, ex) -> {
        if (rq.getRequestURI().startsWith("/api/")) rs.sendError(401); else rs.sendRedirect("/login.html");
      }));
    return http.build();
  }
}
