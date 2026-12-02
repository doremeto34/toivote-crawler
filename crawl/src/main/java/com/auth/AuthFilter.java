package com.auth;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Filter bảo vệ API:
 *   1. Kiểm tra Session ID (lấy từ Header Cookie, X-Session-Id hoặc Query Param).
 *   2. Kiểm tra Rate Limiter của từng user (max 2 req/5s và 10 req/1m).
 */
public class AuthFilter extends Filter {

  private final SessionManager sessionManager;
  private final RateLimiter rateLimiter;

  public AuthFilter(SessionManager sessionManager, RateLimiter rateLimiter) {
    this.sessionManager = sessionManager;
    this.rateLimiter = rateLimiter;
  }

  @Override
  public String description() {
    return "Authentication and Rate Limiting Filter";
  }

  @Override
  public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
    String sessionId = extractSessionId(exchange);
    String username = (sessionId != null) ? sessionManager.getUsernameBySessionId(sessionId) : null;

    // 1. Kiểm tra xác thực (Đăng nhập)
    if (username == null) {
      sendJsonResponse(exchange, 401, "{\"error\":\"Unauthorized\",\"message\":\"Please login first at /login?user=...&pass=...\"}");
      return;
    }

    // 2. Kiểm tra Rate Limiter theo username
    String limitError = rateLimiter.checkLimit(username);
    if (limitError != null) {
      sendJsonResponse(exchange, 429, "{\"error\":\"Too Many Requests\",\"message\":\"" + limitError + "\"}");
      return;
    }

    // 3. Hợp lệ -> Chuyển tiếp vào Controller
    chain.doFilter(exchange);
  }

  private String extractSessionId(HttpExchange exchange) {
    // Ưu tiên 1: Header X-Session-Id
    String headerSessionId = exchange.getRequestHeaders().getFirst("X-Session-Id");
    if (headerSessionId != null && !headerSessionId.isBlank()) {
      return headerSessionId.trim();
    }

    // Ưu tiên 2: Cookie "sessionId=..."
    String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");
    if (cookieHeader != null) {
      for (String item : cookieHeader.split(";")) {
        String[] parts = item.trim().split("=", 2);
        if (parts.length == 2 && "sessionId".equalsIgnoreCase(parts[0].trim())) {
          return parts[1].trim();
        }
      }
    }

    // Ưu tiên 3: Query Param ?sessionId=...
    String query = exchange.getRequestURI().getQuery();
    if (query != null) {
      for (String param : query.split("&")) {
        String[] parts = param.split("=", 2);
        if (parts.length == 2 && "sessionId".equalsIgnoreCase(parts[0].trim())) {
          return parts[1].trim();
        }
      }
    }

    return null;
  }

  private void sendJsonResponse(HttpExchange exchange, int statusCode, String json) throws IOException {
    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
    exchange.sendResponseHeaders(statusCode, bytes.length);
    try (OutputStream os = exchange.getResponseBody()) {
      os.write(bytes);
    }
  }
}
