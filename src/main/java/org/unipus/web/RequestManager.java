package org.unipus.web;

import com.google.gson.Gson;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import okhttp3.Cookie;
import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.jetbrains.annotations.Nullable;

public final class RequestManager {
   private static final RequestManager INSTANCE = new RequestManager();
   private static volatile long PEEK_LIMIT_BYTES = 10485760L;
   private final Object lock = new Object();
   private final List<RequestManager.RequestRecord> records = new ArrayList<>();
   private final CopyOnWriteArrayList<RequestManager.RequestListener> listeners = new CopyOnWriteArrayList<>();
   private int capacity = 2048;
   private final Gson gson = new Gson();

   public static void setResponsePeekLimitBytes(long bytes) {
      if (bytes <= 0L) {
         throw new IllegalArgumentException("peek limit must be > 0");
      } else {
         PEEK_LIMIT_BYTES = bytes;
      }
   }

   public static long getResponsePeekLimitBytes() {
      return PEEK_LIMIT_BYTES;
   }

   public static RequestManager getInstance() {
      return INSTANCE;
   }

   private RequestManager() {
   }

   public void addListener(RequestManager.RequestListener listener) {
      this.listeners.add(listener);
   }

   public void removeListener(RequestManager.RequestListener listener) {
      this.listeners.remove(listener);
   }

   private void notifyRequestAdded(RequestManager.RequestRecord record) {
      for (RequestManager.RequestListener listener : this.listeners) {
         try {
            listener.onRequestAdded(record);
         } catch (Exception var5) {
            System.err.println("Error in request listener: " + var5.getMessage());
         }
      }
   }

   private void notifyRecordsCleared() {
      for (RequestManager.RequestListener listener : this.listeners) {
         try {
            listener.onRecordsCleared();
         } catch (Exception var4) {
            System.err.println("Error in request listener: " + var4.getMessage());
         }
      }
   }

   public void setCapacity(int capacity) {
      if (capacity <= 0) {
         throw new IllegalArgumentException("capacity must be > 0");
      } else {
         synchronized (this.lock) {
            this.capacity = capacity;
            int overflow = this.records.size() - capacity;
            if (overflow > 0) {
               this.records.subList(0, overflow).clear();
            }
         }
      }
   }

   public int getCapacity() {
      synchronized (this.lock) {
         return this.capacity;
      }
   }

   public void clear() {
      synchronized (this.lock) {
         this.records.clear();
      }

      this.notifyRecordsCleared();
   }

   public List<RequestManager.RequestRecord> getRecords() {
      synchronized (this.lock) {
         return new ArrayList<>(this.records);
      }
   }

   public void record(RequestManager.RequestRecord record) {
      synchronized (this.lock) {
         if (this.records.size() >= this.capacity) {
            this.records.removeFirst();
         }

         this.records.add(record);
      }

      this.notifyRequestAdded(record);
   }

   public void saveToFile(Path path) throws IOException {
      Path parent = path.getParent();
      if (parent != null) {
         Files.createDirectories(parent);
      }

      try (Writer writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(path.toFile()), StandardCharsets.UTF_8))) {
         for (RequestManager.RequestRecord r : this.getRecords()) {
            writer.write(this.gson.toJson(r));
            writer.write(System.lineSeparator());
         }
      }
   }

   public void saveToFile(File file) throws IOException {
      this.saveToFile(file.toPath());
   }

   public static final class CookieInfo {
      public final String name;
      public final String value;
      @Nullable
      public final String domain;
      @Nullable
      public final String path;
      @Nullable
      public final String expires;
      public final boolean secure;
      public final boolean httpOnly;

      public CookieInfo(String name, String value, @Nullable String domain, @Nullable String path, @Nullable String expires, boolean secure, boolean httpOnly) {
         this.name = name;
         this.value = value;
         this.domain = domain;
         this.path = path;
         this.expires = expires;
         this.secure = secure;
         this.httpOnly = httpOnly;
      }

      public static RequestManager.CookieInfo from(Cookie cookie) {
         return new RequestManager.CookieInfo(
            cookie.name(), cookie.value(), cookie.domain(), cookie.path(), String.valueOf(cookie.expiresAt()), cookie.secure(), cookie.httpOnly()
         );
      }
   }

   public interface RequestListener {
      void onRequestAdded(RequestManager.RequestRecord var1);

      void onRecordsCleared();
   }

   public static final class RequestRecord {
      public final long timestamp;
      public final String isoTime;
      public final String taskId;
      public final String requestUrl;
      public final String requestMethod;
      @Nullable
      public final Integer statusCode;
      @Nullable
      public final String statusText;
      @Nullable
      public final String remoteAddress;
      @Nullable
      public final String localAddress;
      @Nullable
      public final String referrerPolicy;
      @Nullable
      public final String protocol;
      public final Map<String, List<String>> requestHeaders;
      public final Map<String, List<String>> responseHeaders;
      @Nullable
      public final String requestPayload;
      @Nullable
      public final String responseBody;
      public final long requestSize;
      public final long responseSize;
      public final List<RequestManager.CookieInfo> requestCookies;
      public final List<RequestManager.CookieInfo> allCookies;
      public final List<RequestManager.CookieInfo> responseCookies;
      public final int durationMs;
      @Nullable
      public final String error;

      private RequestRecord(
         long timestamp,
         String taskId,
         String requestUrl,
         String requestMethod,
         @Nullable Integer statusCode,
         @Nullable String statusText,
         @Nullable String remoteAddress,
         @Nullable String localAddress,
         @Nullable String referrerPolicy,
         @Nullable String protocol,
         Map<String, List<String>> requestHeaders,
         Map<String, List<String>> responseHeaders,
         @Nullable String requestPayload,
         @Nullable String responseBody,
         long requestSize,
         long responseSize,
         List<RequestManager.CookieInfo> requestCookies,
         List<RequestManager.CookieInfo> allCookies,
         List<RequestManager.CookieInfo> responseCookies,
         int durationMs,
         @Nullable String error
      ) {
         this.timestamp = timestamp;
         this.isoTime = Instant.ofEpochMilli(timestamp).toString();
         this.taskId = taskId;
         this.requestUrl = requestUrl;
         this.requestMethod = requestMethod;
         this.statusCode = statusCode;
         this.statusText = statusText;
         this.remoteAddress = remoteAddress;
         this.localAddress = localAddress;
         this.referrerPolicy = referrerPolicy;
         this.protocol = protocol;
         this.requestHeaders = requestHeaders;
         this.responseHeaders = responseHeaders;
         this.requestPayload = requestPayload;
         this.responseBody = responseBody;
         this.requestSize = requestSize;
         this.responseSize = responseSize;
         this.requestCookies = requestCookies;
         this.allCookies = allCookies;
         this.responseCookies = responseCookies;
         this.durationMs = durationMs;
         this.error = error;
      }

      public static RequestManager.RequestRecord from(
         Request request,
         @Nullable Response response,
         long startMillis,
         long endMillis,
         String taskId,
         @Nullable List<Cookie> allCookiesFromJar,
         @Nullable Throwable error
      ) {
         int duration = (int)Math.max(0L, endMillis - startMillis);
         String requestUrl = request.url().toString();
         String requestMethod = request.method();
         Integer statusCode = response != null ? response.code() : null;
         String statusText = response != null ? response.message() : null;
         String remoteAddress = extractRemoteAddress(response);
         String localAddress = null;
         String protocol = response != null ? response.protocol().toString() : null;
         String referrerPolicy = extractReferrerPolicy(request, response);
         Map<String, List<String>> requestHeaders = toHeaderMap(request.headers());
         Map<String, List<String>> responseHeaders = (Map<String, List<String>>)(response != null ? toHeaderMap(response.headers()) : new LinkedHashMap<>());
         String requestPayload = tryExtractRequestBody(request);
         String responseBody = tryExtractResponseBody(response);
         long requestSize = calculateRequestSize(request);
         long responseSize = calculateResponseSize(response);
         List<RequestManager.CookieInfo> requestCookies = extractRequestCookies(request);
         List<RequestManager.CookieInfo> allCookies = (List<RequestManager.CookieInfo>)(allCookiesFromJar != null
            ? allCookiesFromJar.stream().map(RequestManager.CookieInfo::from).collect(Collectors.toList())
            : new ArrayList<>());
         List<RequestManager.CookieInfo> responseCookies = extractResponseCookies(response);
         String err = error != null ? String.valueOf(error) : null;
         return new RequestManager.RequestRecord(
            startMillis,
            taskId,
            requestUrl,
            requestMethod,
            statusCode,
            statusText,
            remoteAddress,
            localAddress,
            referrerPolicy,
            protocol,
            requestHeaders,
            responseHeaders,
            requestPayload,
            responseBody,
            requestSize,
            responseSize,
            requestCookies,
            allCookies,
            responseCookies,
            duration,
            err
         );
      }

      public static RequestManager.RequestRecord createMock(
         long startMillis,
         long endMillis,
         String taskId,
         String requestUrl,
         String requestMethod,
         @Nullable Integer statusCode,
         @Nullable String statusText,
         @Nullable String remoteAddress,
         @Nullable String localAddress,
         @Nullable String referrerPolicy,
         @Nullable String protocol,
         Map<String, List<String>> requestHeaders,
         Map<String, List<String>> responseHeaders,
         @Nullable String requestPayload,
         @Nullable String responseBody,
         long requestSize,
         long responseSize,
         List<RequestManager.CookieInfo> requestCookies,
         List<RequestManager.CookieInfo> allCookies,
         List<RequestManager.CookieInfo> responseCookies,
         @Nullable Throwable error
      ) {
         int duration = (int)Math.max(0L, endMillis - startMillis);
         String errorStr = error != null ? error.getClass().getSimpleName() + ": " + error.getMessage() : null;
         return new RequestManager.RequestRecord(
            startMillis,
            taskId,
            requestUrl,
            requestMethod,
            statusCode,
            statusText,
            remoteAddress,
            localAddress,
            referrerPolicy,
            protocol,
            (Map<String, List<String>>)(requestHeaders != null ? requestHeaders : new LinkedHashMap<>()),
            (Map<String, List<String>>)(responseHeaders != null ? responseHeaders : new LinkedHashMap<>()),
            requestPayload,
            responseBody,
            requestSize,
            responseSize,
            (List<RequestManager.CookieInfo>)(requestCookies != null ? requestCookies : new ArrayList<>()),
            (List<RequestManager.CookieInfo>)(allCookies != null ? allCookies : new ArrayList<>()),
            (List<RequestManager.CookieInfo>)(responseCookies != null ? responseCookies : new ArrayList<>()),
            duration,
            errorStr
         );
      }

      public RequestManager.RequestRecord copy() {
         return new RequestManager.RequestRecord(
            this.timestamp,
            null,
            this.requestUrl,
            this.requestMethod,
            this.statusCode,
            this.statusText,
            this.remoteAddress,
            this.localAddress,
            this.referrerPolicy,
            this.protocol,
            null,
            new LinkedHashMap<>(this.responseHeaders),
            this.requestPayload,
            this.responseBody,
            this.requestSize,
            this.responseSize,
            null,
            null,
            null,
            this.durationMs,
            this.error
         );
      }

      private static Map<String, List<String>> toHeaderMap(Headers headers) {
         Map<String, List<String>> map = new LinkedHashMap<>();

         for (String name : headers.names()) {
            map.put(name, headers.values(name));
         }

         return map;
      }

      @Nullable
      private static String extractRemoteAddress(Response response) {
         if (response == null) {
            return null;
         } else {
            try {
               String host = response.request().url().host();
               int port = response.request().url().port();

               try {
                  InetAddress addr = InetAddress.getByName(host);
                  return addr.getHostAddress() + ":" + port;
               } catch (Exception var4) {
                  return host + ":" + port;
               }
            } catch (Exception var5) {
               return null;
            }
         }
      }

      @Nullable
      private static String extractReferrerPolicy(Request request, Response response) {
         if (response != null) {
            String policy = response.header("Referrer-Policy");
            if (policy != null) {
               return policy;
            }
         }

         String referer = request.header("Referer");
         return referer != null ? "default" : "no-referrer-when-downgrade";
      }

      @Nullable
      private static String tryExtractRequestBody(Request request) {
         RequestBody body = request.body();
         if (body == null) {
            return null;
         } else {
            try {
               Buffer buffer = new Buffer();
               body.writeTo(buffer);
               MediaType contentType = body.contentType();
               Charset charset = StandardCharsets.UTF_8;
               if (contentType != null) {
                  Charset detectedCharset = contentType.charset(StandardCharsets.UTF_8);
                  if (detectedCharset != null) {
                     charset = detectedCharset;
                  }
               }

               return buffer.readString(charset);
            } catch (Exception var6) {
               return "<unavailable: " + var6.getMessage() + ">";
            }
         }
      }

      @Nullable
      private static String tryExtractResponseBody(Response response) {
         if (response == null) {
            return null;
         } else {
            try {
               ResponseBody peek = response.peekBody(RequestManager.getResponsePeekLimitBytes());
               if (peek == null) {
                  return null;
               } else {
                  MediaType contentType = peek.contentType();
                  Charset charset = StandardCharsets.UTF_8;
                  if (contentType != null) {
                     Charset detectedCharset = contentType.charset(StandardCharsets.UTF_8);
                     if (detectedCharset != null) {
                        ;
                     }
                  }

                  return peek.string();
               }
            } catch (Exception var5) {
               return "<unavailable: " + var5.getMessage() + ">";
            }
         }
      }

      private static long calculateResponseSize(Response response) {
         if (response == null) {
            return 0L;
         } else {
            long size = 0L;
            String statusLine = response.protocol() + " " + response.code() + " " + response.message() + "\r\n";
            size += statusLine.getBytes(StandardCharsets.UTF_8).length;

            for (String name : response.headers().names()) {
               for (String value : response.headers().values(name)) {
                  String header = name + ": " + value + "\r\n";
                  size += header.getBytes(StandardCharsets.UTF_8).length;
               }
            }

            size += 2L;
            ResponseBody body = response.body();
            if (body != null) {
               try {
                  long cl = body.contentLength();
                  if (cl >= 0L) {
                     size += cl;
                  } else {
                     try {
                        ResponseBody peek = response.peekBody(RequestManager.getResponsePeekLimitBytes());
                        if (peek != null) {
                           byte[] bs = peek.bytes();
                           size += bs != null ? bs.length : 0L;
                        }
                     } catch (Exception var9) {
                     }
                  }
               } catch (Exception var10) {
               }
            }

            return size;
         }
      }

      private static long calculateRequestSize(Request request) {
         long size = 0L;
         String requestLine = request.method()
            + " "
            + request.url().encodedPath()
            + (request.url().encodedQuery() != null ? "?" + request.url().encodedQuery() : "")
            + " HTTP/1.1\r\n";
         size += requestLine.getBytes(StandardCharsets.UTF_8).length;

         for (String name : request.headers().names()) {
            for (String value : request.headers().values(name)) {
               String header = name + ": " + value + "\r\n";
               size += header.getBytes(StandardCharsets.UTF_8).length;
            }
         }

         size += 2L;
         RequestBody body = request.body();
         if (body != null) {
            try {
               long cl = body.contentLength();
               if (cl >= 0L) {
                  size += cl;
               } else {
                  Buffer buffer = new Buffer();
                  body.writeTo(buffer);
                  size += buffer.size();
               }
            } catch (Exception var10) {
               try {
                  Buffer buffer = new Buffer();
                  body.writeTo(buffer);
                  size += buffer.size();
               } catch (Exception var9) {
               }
            }
         }

         return size;
      }

      private static List<RequestManager.CookieInfo> extractRequestCookies(Request request) {
         List<RequestManager.CookieInfo> cookies = new ArrayList<>();
         String cookieHeader = request.header("Cookie");
         if (cookieHeader != null) {
            String[] pairs = cookieHeader.split(";\\s*");

            for (String pair : pairs) {
               String[] parts = pair.split("=", 2);
               if (parts.length == 2) {
                  cookies.add(new RequestManager.CookieInfo(parts[0].trim(), parts[1].trim(), null, null, null, false, false));
               }
            }
         }

         return cookies;
      }

      private static List<RequestManager.CookieInfo> extractResponseCookies(Response response) {
         List<RequestManager.CookieInfo> cookies = new ArrayList<>();
         if (response == null) {
            return cookies;
         } else {
            for (String setCookieHeader : response.headers("Set-Cookie")) {
               RequestManager.CookieInfo cookieInfo = parseCookieFromSetCookieHeader(setCookieHeader);
               if (cookieInfo != null) {
                  cookies.add(cookieInfo);
               }
            }

            return cookies;
         }
      }

      @Nullable
      private static RequestManager.CookieInfo parseCookieFromSetCookieHeader(String setCookieHeader) {
         try {
            String[] parts = setCookieHeader.split(";\\s*");
            if (parts.length == 0) {
               return null;
            } else {
               String[] nameValue = parts[0].split("=", 2);
               if (nameValue.length != 2) {
                  return null;
               } else {
                  String name = nameValue[0].trim();
                  String value = nameValue[1].trim();
                  String domain = null;
                  String path = null;
                  String expires = null;
                  boolean secure = false;
                  boolean httpOnly = false;

                  for (int i = 1; i < parts.length; i++) {
                     String part = parts[i].trim();
                     if (part.equalsIgnoreCase("Secure")) {
                        secure = true;
                     } else if (part.equalsIgnoreCase("HttpOnly")) {
                        httpOnly = true;
                     } else if (part.toLowerCase().startsWith("domain=")) {
                        domain = part.substring(7);
                     } else if (part.toLowerCase().startsWith("path=")) {
                        path = part.substring(5);
                     } else if (part.toLowerCase().startsWith("expires=")) {
                        expires = part.substring(8);
                     }
                  }

                  return new RequestManager.CookieInfo(name, value, domain, path, expires, secure, httpOnly);
               }
            }
         } catch (Exception var12) {
            return null;
         }
      }
   }
}
