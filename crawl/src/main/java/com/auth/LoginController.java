package com.auth;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Controller xử lý /login và /logout (Không dùng giao diện GUI).
 * Hỗ trợ nhận thông tin qua Query String hoặc POST Form/Body:
 *   Ví dụ:
 *     GET /login?user=admin&pass=123456
 *     POST /login (Body: user=admin&pass=123456)
 *     GET /logout
 */
public class LoginController implements HttpHandler {

  private final SessionManager sessionManager;

  public LoginController(SessionManager sessionManager) {
    this.sessionManager = sessionManager;
  }

  @Override
  public void handle(HttpExchange exchange) throws IOException {
    String path = exchange.getRequestURI().getPath();

    if ("/logout".equals(path)) {
      handleLogout(exchange);
    } else {
      handleLogin(exchange);
    }
  }

  private void handleLogin(HttpExchange exchange) throws IOException {
    Map<String, String> params = parseParams(exchange);
    String username = params.get("user");
    if (username == null) username = params.get("username");
    String password = params.get("pass");
    if (password == null) password = params.get("password");

    String sessionId = sessionManager.login(username, password);
    if (sessionId != null) {
      // Đăng nhập thành công -> Set Cookie và trả về JSON
      exchange.getResponseHeaders().set("Set-Cookie", "sessionId=" + sessionId + "; Path=/; HttpOnly");
      String json = String.format(
          "{\"status\":\"success\",\"message\":\"Login successful\",\"username\":\"%s\",\"sessionId\":\"%s\"}",
          username, sessionId
      );
      sendResponse(exchange, 200, json);
      System.out.println("[AUTH] User '" + username + "' logged in successfully. Session: " + sessionId);
    } else {
      // Đăng nhập thất bại
      String json = "{\"status\":\"error\",\"message\":\"Invalid username or password\"}";
      sendResponse(exchange, 401, json);
      System.out.println("[AUTH] Failed login attempt for user: " + username);
    }
  }

  private void handleLogout(HttpExchange exchange) throws IOException {
    String sessionId = null;
    String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");
    if (cookieHeader != null) {
      for (String item : cookieHeader.split(";")) {
        String[] parts = item.trim().split("=", 2);
        if (parts.length == 2 && "sessionId".equalsIgnoreCase(parts[0].trim())) {
          sessionId = parts[1].trim();
          break;
        }
      }
    }
    if (sessionId != null) {
      sessionManager.logout(sessionId);
    }
    // Xóa cookie trên client
    exchange.getResponseHeaders().set("Set-Cookie", "sessionId=; Path=/; Max-Age=0");
    sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Logged out successfully\"}");
  }

  private Map<String, String> parseParams(HttpExchange exchange) throws IOException {
    Map<String, String> params = new HashMap<>();

    // 1. Đọc từ query string (?user=...&pass=...)
    String query = exchange.getRequestURI().getQuery();
    if (query != null) {
      parseQueryString(query, params);
    }

    // 2. Nếu là POST, đọc thêm từ body
    if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
          sb.append(line);
        }
        String body = sb.toString().trim();
        if (!body.isEmpty()) {
          parseQueryString(body, params);
        }
      }
    }
    return params;
  }

  private void parseQueryString(String query, Map<String, String> params) {
    for (String pair : query.split("&")) {
      String[] parts = pair.split("=", 2);
      if (parts.length == 2) {
        params.put(parts[0].trim(), parts[1].trim());
      }
    }
  }

  private void sendResponse(HttpExchange exchange, int statusCode, String json) throws IOException {
    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
    exchange.sendResponseHeaders(statusCode, bytes.length);
    try (OutputStream os = exchange.getResponseBody()) {
      os.write(bytes);
    }
  }
}
