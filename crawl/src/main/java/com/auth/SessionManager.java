package com.auth;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quản lý Session ID và xác thực user không cần giao diện đồ họa.
 */
public class SessionManager {

  // Map sessionId -> username
  private final Map<String, String> activeSessions = new ConcurrentHashMap<>();

  // Map username -> password mẫu
  private final Map<String, String> users = new ConcurrentHashMap<>();

  public SessionManager() {
    // Tài khoản mặc định để đăng nhập test
    users.put("admin", "123456");
    users.put("user1", "123456");
    users.put("crawler", "crawler123");
  }

  /**
   * Đăng nhập với username và password.
   * @return sessionId nếu thành công, null nếu thất bại
   */
  public String login(String username, String password) {
    if (username == null || password == null) {
      return null;
    }
    String expected = users.get(username);
    if (expected != null && expected.equals(password)) {
      String sessionId = UUID.randomUUID().toString();
      activeSessions.put(sessionId, username);
      return sessionId;
    }
    return null;
  }

  /**
   * Lấy username tương ứng với sessionId nếu session còn tồn tại.
   */
  public String getUsernameBySessionId(String sessionId) {
    if (sessionId == null) {
      return null;
    }
    return activeSessions.get(sessionId);
  }

  /**
   * Đăng xuất session.
   */
  public void logout(String sessionId) {
    if (sessionId != null) {
      activeSessions.remove(sessionId);
    }
  }

  public void addUser(String username, String password) {
    users.put(username, password);
  }
}
