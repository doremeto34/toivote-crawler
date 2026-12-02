package com.auth;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rate Limiter theo từng user:
 *   - Tối đa 2 requests trong 5 giây.
 *   - Tối đa 10 requests trong 1 phút (60 giây).
 */
public class RateLimiter {

  private final Map<String, Deque<Long>> userRequests = new ConcurrentHashMap<>();

  /**
   * Kiểm tra xem user có được phép gửi request hay không.
   *
   * @param username Tên user
   * @return null nếu hợp lệ; thông báo lỗi nếu vượt quá giới hạn
   */
  public synchronized String checkLimit(String username) {
    long now = System.currentTimeMillis();
    Deque<Long> timestamps = userRequests.computeIfAbsent(username, k -> new ArrayDeque<>());

    // 1. Loại bỏ các request cũ hơn 60 giây
    while (!timestamps.isEmpty() && now - timestamps.peekFirst() > 60_000L) {
      timestamps.pollFirst();
    }

    // 2. Đếm số request trong 5 giây gần nhất
    long count5s = 0;
    for (Long t : timestamps) {
      if (now - t <= 5_000L) {
        count5s++;
      }
    }

    if (count5s >= 2) {
      return "Rate limit exceeded: Maximum 2 requests per 5 seconds for user '" + username + "'.";
    }

    // 3. Đếm số request trong 60 giây (toàn bộ các phần tử còn lại trong queue)
    if (timestamps.size() >= 10) {
      return "Rate limit exceeded: Maximum 10 requests per 1 minute for user '" + username + "'.";
    }

    // Thỏa mãn điều kiện -> ghi nhận request
    timestamps.addLast(now);
    return null;
  }
}
