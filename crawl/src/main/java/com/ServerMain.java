package com;
/* Chinh sua hop nhat giua server & client */

import com.auth.AuthFilter;
import com.auth.LoginController;
import com.auth.RateLimiter;
import com.auth.SessionManager;
import com.controller.MovieController;
import com.db.DatabaseManager;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;

import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Entry point cho Webservice (Bài 6: Session Auth & Rate Limiting).
 *
 * Cấu hình:
 *   - Authentication: Session-based (/login?user=admin&pass=123456)
 *   - Rate Limiter: Tối đa 2 req / 5s và 10 req / 1m cho từng user
 *   - Cache: Caffeine (TTL = 20s, TTI = 10s)
 */
public class ServerMain {

  private static final int PORT = 8080;

  public static void main(String[] args) throws Exception {
    System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
    System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));

    System.out.println("=".repeat(70));
    System.out.println("    TOIVOTE MOVIE WEBSERVICE (Bài 6: Session Auth & Rate Limiting)");
    System.out.println("=".repeat(70));

    // Khởi tạo Caffeine Cache (TTL = 20s, TTI = 10s)
    Cache<String, String> cache = Caffeine.newBuilder()
        .expireAfterWrite(20, TimeUnit.SECONDS)
        .expireAfterAccess(10, TimeUnit.SECONDS)
        .recordStats()
        .build();

    // 1. Khởi tạo Database SQLite
    DatabaseManager db = new DatabaseManager();
    db.init();

    // 2. Khởi tạo Quản lý Session & Rate Limiter
    SessionManager sessionManager = new SessionManager();
    RateLimiter rateLimiter = new RateLimiter();

    // 3. Tạo HttpServer
    HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());

    // 4. Đăng ký endpoint Đăng nhập & Đăng xuất
    LoginController loginController = new LoginController(sessionManager);
    server.createContext("/login", loginController);
    server.createContext("/logout", loginController);

    // 5. Đăng ký endpoint Movie có kèm AuthFilter bảo vệ
    HttpContext movieContext = server.createContext("/movie", new MovieController(db, cache));
    movieContext.getFilters().add(new AuthFilter(sessionManager, rateLimiter));

    // 6. Khởi động server
    server.start();
    System.out.println("[SERVER] HttpServer dang chay tai: http://localhost:" + PORT);
    System.out.println("[SERVER] Dang nhap: http://localhost:" + PORT + "/login?user=admin&pass=123456");
    System.out.println("[SERVER] Endpoint:  http://localhost:" + PORT + "/movie/<link_phim>");

    // Hook dọn dẹp khi tắt server
    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      System.out.println("\n[SERVER] Stop server...");
      server.stop(0);
      db.close();
    }));
  }
}
