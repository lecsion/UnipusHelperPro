package org.unipus.webui;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.unipus.exceptions.LoginException;
import org.unipus.exceptions.TaskInitFailedException;
import org.unipus.unipus.TaskManager;

public final class WebServer {
   private static final Gson GSON = new Gson();
   private static final int MAX_BODY_BYTES = 1048576;
   private final String token;
   private final WebSession session;
   private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
   private HttpServer server;

   public WebServer(String token, WebSession session) {
      this.token = token;
      this.session = session;
   }

   public int start(int requestedPort) throws IOException {
      this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", requestedPort), 0);
      this.server.createContext("/", this::handle);
      this.server.setExecutor(this.executor);
      this.server.start();
      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
         try {
            this.server.stop(0);
         } catch (Exception var4) {
         }

         try {
            this.executor.shutdownNow();
         } catch (Exception var3) {
         }

         try {
            TaskManager.getInstance().shutdown();
         } catch (Exception var2) {
         }
      }, "web-shutdown"));
      return this.server.getAddress().getPort();
   }

   private void handle(HttpExchange exchange) throws IOException {
      try {
         this.addSecurityHeaders(exchange.getResponseHeaders());
         String path = exchange.getRequestURI().getPath();
         if (path.startsWith("/api/")) {
            this.handleApi(exchange, path);
         } else {
            this.serveStatic(exchange, path);
         }
      } catch (Exception var9) {
         Exception error = var9;

         try {
            this.sendError(exchange, this.statusFor(error), error);
         } catch (Exception var8) {
         }
      } finally {
         exchange.close();
      }
   }

   private void handleApi(HttpExchange exchange, String path) throws Exception {
      if (!this.authorized(exchange)) {
         this.sendJson(exchange, 401, Map.of("ok", false, "error", "unauthorized", "message", "访问令牌无效"));
      } else {
         String method = exchange.getRequestMethod();
         Map<String, String> query = this.parseQuery(exchange.getRequestURI());
         if (path.equals("/api/state") && method.equals("GET")) {
            long logAfter = this.parseLong(query.get("logAfter"), 0L);
            long noticeAfter = this.parseLong(query.get("noticeAfter"), 0L);
            this.sendJson(exchange, 200, this.session.state(logAfter, noticeAfter));
         } else if (path.equals("/api/network") && method.equals("GET")) {
            this.sendJson(exchange, 200, Map.of("ok", true, "records", this.session.networkRecords()));
         } else if (path.equals("/api/logs/clear") && method.equals("POST")) {
            this.session.clearLogs();
            this.sendJson(exchange, 200, Map.of("ok", true));
         } else if (path.equals("/api/network/clear") && method.equals("POST")) {
            this.session.clearNetworkRecords();
            this.sendJson(exchange, 200, Map.of("ok", true));
         } else if (path.equals("/api/tasks") && method.equals("POST")) {
            JsonObject body = this.readJson(exchange);
            String username = this.string(body, "username");
            String password = this.string(body, "password");
            Map<String, Object> task = this.session.createTask(username, password);
            this.sendJson(exchange, 200, Map.of("ok", true, "task", task));
         } else if (path.equals("/api/tasks/clear") && method.equals("POST")) {
            this.session.clearTasks();
            this.sendJson(exchange, 200, Map.of("ok", true));
         } else if (path.equals("/api/report") && method.equals("POST")) {
            this.sendJson(exchange, 200, this.session.generateReport());
         } else {
            String[] parts = path.split("/");
            if (parts.length >= 4 && parts[1].equals("api") && parts[2].equals("tasks")) {
               String taskId = URLDecoder.decode(parts[3], StandardCharsets.UTF_8);
               if (parts.length == 4 && method.equals("DELETE")) {
                  boolean removed = this.session.removeTask(taskId);
                  this.sendJson(exchange, removed ? 200 : 404, Map.of("ok", removed, "message", removed ? "任务已移除" : "任务不存在"));
                  return;
               }

               if (parts.length == 5 && parts[4].equals("course") && method.equals("POST")) {
                  JsonObject body = this.readJson(exchange);
                  int courseIndex = this.intValue(body, "courseIndex", -1);
                  int resourceIndex = this.intValue(body, "resourceIndex", -1);
                  Map<String, Object> task = this.session.selectCourse(taskId, courseIndex, resourceIndex);
                  this.sendJson(exchange, 200, Map.of("ok", true, "task", task));
                  return;
               }

               if (parts.length == 5
                  && (parts[4].equals("start") || parts[4].equals("pause") || parts[4].equals("resume") || parts[4].equals("stop"))
                  && method.equals("POST")) {
                  Map<String, Object> task = this.session.taskAction(taskId, parts[4]);
                  this.sendJson(exchange, 200, Map.of("ok", true, "task", task));
                  return;
               }
            }

            this.sendJson(exchange, 404, Map.of("ok", false, "error", "not_found", "message", "接口不存在"));
         }
      }
   }

   private void serveStatic(HttpExchange exchange, String path) throws IOException {
      if (!exchange.getRequestMethod().equals("GET") && !exchange.getRequestMethod().equals("HEAD")) {
         this.sendJson(exchange, 405, Map.of("ok", false, "error", "method_not_allowed"));
      } else {
         String resourcePath;
         if (path.equals("/") || path.equals("/index.html")) {
            resourcePath = "/web/index.html";
         } else if (!path.equals("/assets/icon.png") && !path.equals("/favicon.ico")) {
            if (!path.startsWith("/assets/")) {
               this.sendText(exchange, 404, "Not found");
               return;
            }

            resourcePath = "/web/" + this.safeName(path.substring("/assets/".length()));
         } else {
            resourcePath = "/icon/icon.png";
         }

         try (InputStream input = WebServer.class.getResourceAsStream(resourcePath)) {
            if (input == null) {
               this.sendText(exchange, 404, "Not found");
               return;
            }

            byte[] bytes = this.readAll(input);
            Headers headers = exchange.getResponseHeaders();
            headers.set("Content-Type", this.contentType(resourcePath));
            headers.set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, exchange.getRequestMethod().equals("HEAD") ? -1L : bytes.length);
            if (!exchange.getRequestMethod().equals("HEAD")) {
               try (OutputStream output = exchange.getResponseBody()) {
                  output.write(bytes);
               }
            }
         }
      }
   }

   private boolean authorized(HttpExchange exchange) {
      String provided = exchange.getRequestHeaders().getFirst("X-Unipus-Token");
      return provided == null ? false : MessageDigest.isEqual(this.token.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
   }

   private JsonObject readJson(HttpExchange exchange) throws IOException {
      String contentLength = exchange.getRequestHeaders().getFirst("Content-Length");
      if (contentLength != null && Long.parseLong(contentLength) > 1048576L) {
         throw new IllegalArgumentException("请求体过大");
      } else {
         JsonObject var7;
         try (InputStream input = exchange.getRequestBody()) {
            byte[] bytes = this.readAll(input);
            if (bytes.length > 1048576) {
               throw new IllegalArgumentException("请求体过大");
            }

            String text = new String(bytes, StandardCharsets.UTF_8);
            JsonObject json = GSON.fromJson(text, JsonObject.class);
            var7 = json == null ? new JsonObject() : json;
         }

         return var7;
      }
   }

   private byte[] readAll(InputStream input) throws IOException {
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192];

      int read;
      while ((read = input.read(buffer)) >= 0) {
         output.write(buffer, 0, read);
      }

      return output.toByteArray();
   }

   private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
      this.sendBytes(exchange, status, "application/json; charset=utf-8", this.session.toJson(body).getBytes(StandardCharsets.UTF_8));
   }

   private void sendText(HttpExchange exchange, int status, String text) throws IOException {
      this.sendBytes(exchange, status, "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8));
   }

   private void sendBytes(HttpExchange exchange, int status, String contentType, byte[] bytes) throws IOException {
      exchange.getResponseHeaders().set("Content-Type", contentType);
      exchange.getResponseHeaders().set("Cache-Control", "no-store");
      exchange.sendResponseHeaders(status, bytes.length);

      try (OutputStream output = exchange.getResponseBody()) {
         output.write(bytes);
      }
   }

   private void sendError(HttpExchange exchange, int status, Throwable error) throws IOException {
      String code = status == 400 ? "bad_request" : (status == 401 ? "login_failed" : "server_error");
      if (error instanceof TaskInitFailedException) {
         code = "init_failed";
      }

      Map<String, Object> body = new LinkedHashMap<>();
      body.put("ok", false);
      body.put("error", code);
      body.put("message", this.userMessage(error));
      this.sendJson(exchange, status, body);
   }

   private int statusFor(Throwable error) {
      if (error instanceof IllegalArgumentException) {
         return 400;
      } else {
         return error instanceof LoginException ? 401 : 500;
      }
   }

   private String userMessage(Throwable error) {
      String message = error.getMessage();
      return message != null && !message.isBlank() ? message : "发生未知错误，请查看日志";
   }

   private Map<String, String> parseQuery(URI uri) {
      Map<String, String> result = new LinkedHashMap<>();
      String raw = uri.getRawQuery();
      if (raw != null && !raw.isEmpty()) {
         for (String pair : raw.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String value = parts.length == 2 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
            result.put(key, value);
         }

         return result;
      } else {
         return result;
      }
   }

   private long parseLong(String value, long fallback) {
      if (value == null) {
         return fallback;
      } else {
         try {
            return Long.parseLong(value);
         } catch (NumberFormatException var5) {
            return fallback;
         }
      }
   }

   private String string(JsonObject json, String key) {
      return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsString() : null;
   }

   private int intValue(JsonObject json, String key, int fallback) {
      try {
         return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsInt() : fallback;
      } catch (Exception var5) {
         return fallback;
      }
   }

   private String safeName(String name) {
      return !name.contains("..") && !name.contains("\\") && !name.contains("/") ? name : "__invalid__";
   }

   private String contentType(String path) {
      if (path.endsWith(".html")) {
         return "text/html; charset=utf-8";
      } else if (path.endsWith(".css")) {
         return "text/css; charset=utf-8";
      } else if (path.endsWith(".js")) {
         return "application/javascript; charset=utf-8";
      } else if (path.endsWith(".png")) {
         return "image/png";
      } else if (path.endsWith(".ico")) {
         return "image/x-icon";
      } else {
         return path.endsWith(".svg") ? "image/svg+xml" : "application/octet-stream";
      }
   }

   private void addSecurityHeaders(Headers headers) {
      headers.set("X-Content-Type-Options", "nosniff");
      headers.set("X-Frame-Options", "DENY");
      headers.set("Referrer-Policy", "no-referrer");
      headers.set(
         "Content-Security-Policy", "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; connect-src 'self'; frame-ancestors 'none'"
      );
   }
}
