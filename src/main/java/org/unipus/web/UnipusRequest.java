package org.unipus.web;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Proxy.Type;
import java.util.List;
import okhttp3.Cookie;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.HttpUrl.Builder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.unipus.util.WebUtils;

public class UnipusRequest {
   private static final Logger LOGGER = LogManager.getLogger(UnipusRequest.class);
   private static final String scheme = "https";
   private static final String mainHost = "uai.unipus.cn";
   private static final String ssoHost = "sso.unipus.cn";
   private static final String contentHost = "ucontent.unipus.cn";
   private static final int port = 443;
   private String taskId;
   private OkHttpClient client;
   private final PersistentCookieJar cookieJar;
   private final Gson gson = new Gson();
   private final String userAgent = "UnipusHelperPro/1.0";

   public UnipusRequest(String taskId) throws IOException {
      this.taskId = taskId;
      this.cookieJar = new PersistentCookieJar(null, null, 300L);
      this.client = new OkHttpClient().newBuilder().cookieJar(this.cookieJar).build();
   }

   public UnipusRequest(String taskId, PersistentCookieJar cookieJar) throws IOException {
      this.cookieJar = cookieJar;
      this.client = new OkHttpClient().newBuilder().cookieJar(cookieJar).build();
      this.taskId = taskId;
   }

   public boolean setProxy(String host, int port, Type type) {
      try {
         this.client = this.client.newBuilder().proxy(new Proxy(type, new InetSocketAddress(host, port))).build();
      } catch (IllegalArgumentException var5) {
         LOGGER.error("Invalid proxy settings: {}:{}", host, port);
         return false;
      }

      LOGGER.info("Proxy set to {}: {}:{}", type.name(), host, port);
      return true;
   }

   public void removeProxy() {
      this.client = this.client.newBuilder().proxy(Proxy.NO_PROXY).build();
      LOGGER.info("Proxy removed.");
   }

   @NotNull
   private Response execute(Request request) throws IOException {
      return this.client.newCall(request).execute();
   }

   private void record(
      Request request,
      @Nullable Response response,
      long startMillis,
      long endMillis,
      String taskId,
      @Nullable List<Cookie> allCookies,
      @Nullable Throwable error
   ) {
      RequestManager.RequestRecord rec = RequestManager.RequestRecord.from(request, response, startMillis, endMillis, taskId, allCookies, error);
      RequestManager.getInstance().record(rec);
   }

   @Nullable
   private Response executeAndRecord(Request request, String taskId, String errorContext) {
      long start = System.currentTimeMillis();
      Response response = null;
      Throwable error = null;

      Object end;
      try {
         return this.execute(request);
      } catch (IOException var19) {
         error = var19;
         LOGGER.error("{} request failed: {}", errorContext, var19.getMessage());
         end = null;
      } finally {
         long endx = System.currentTimeMillis();
         List<Cookie> allCookies = this.cookieJar.getAllCookies();
         this.record(request, response, start, endx, taskId, allCookies, error);
      }

      return (Response)end;
   }

   @Nullable
   public Response login(@NotNull String username, @NotNull String password) {
      LOGGER.debug("Attempting to log in with username: {}", username);
      JsonObject json = new JsonObject();
      json.addProperty("username", username);
      json.addProperty("password", password);
      json.addProperty("remember", true);
      json.addProperty("agreement", true);
      json.addProperty("service", "https://uai.unipus.cn/home");
      String jsonString = this.gson.toJson((JsonElement)json);
      HttpUrl url = new Builder().scheme("https").host("sso.unipus.cn").port(443).addPathSegments("sso/0.1/sso/login").build();
      RequestBody body = RequestBody.create(jsonString, MediaType.parse("application/json; charset=utf-8"));
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .post(body)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .build();
      String reqTaskId = "task-" + username;
      return this.executeAndRecord(request, reqTaskId, "Login");
   }

   @Nullable
   public Response getUserInfo(@Nullable String authorization) {
      LOGGER.debug("Fetching user info.");
      HttpUrl url = new Builder().scheme("https").host("uai.unipus.cn").port(443).addPathSegments("api/account/user/info").build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .get()
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get User Info");
   }

   @Nullable
   public Response getUserInfo() {
      return this.getUserInfo(null);
   }

   @Nullable
   public Response getCourseList(@Nullable String authorization) {
      LOGGER.debug("Fetching course list.");
      HttpUrl url = new Builder().scheme("https").host("uai.unipus.cn").port(443).addPathSegments("api/cmgt/course/getCourseListByStudent").build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .get()
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Course List");
   }

   @Nullable
   public Response getCourseList() {
      return this.getCourseList(null);
   }

   @Nullable
   public Response getTaskTimeInfo(String courseInstanceId, String openId, String unitNodeId, String authorization) {
      LOGGER.debug("Fetching task time info.");
      HttpUrl url = new Builder()
         .scheme("https")
         .host("ucontent.unipus.cn")
         .port(443)
         .addPathSegments("course/api/v2/course_progress/")
         .addPathSegments(courseInstanceId)
         .addPathSegments(unitNodeId)
         .addPathSegments(openId)
         .addPathSegments("default")
         .build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .get()
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .header("x-annotator-auth-token", WebUtils.generateAuthToken(openId))
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Task Time Info");
   }

   @Nullable
   public Response getTaskTimeInfo(String courseInstanceId, String openId, String unitNodeId) {
      return this.getTaskTimeInfo(courseInstanceId, openId, unitNodeId, null);
   }

   @Nullable
   public Response getRequiredPartofCourse(int strategyId, @NotNull String courseResourceId, @Nullable String authorization) {
      LOGGER.debug("Fetching required part of course.");
      JsonObject json = new JsonObject();
      json.addProperty("id", strategyId);
      json.addProperty("courseResourceId", courseResourceId);
      String jsonString = this.gson.toJson((JsonElement)json);
      RequestBody body = RequestBody.create(jsonString, MediaType.parse("application/json; charset=utf-8"));
      HttpUrl url = new Builder().scheme("https").host("uai.unipus.cn").port(443).addPathSegments("api/tla/courseStudyStrategy/detail").build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .post(body)
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Required Part of Course");
   }

   @Nullable
   public Response getRequiredPartofCourse(int strategyId, @NotNull String courseResourceId) {
      return this.getRequiredPartofCourse(strategyId, courseResourceId, null);
   }

   @Nullable
   public Response getCourseResourceInfoById(String courseResourceId, @Nullable String authorization) {
      LOGGER.debug("Fetching course resource info by ID.");
      HttpUrl url = new Builder()
         .scheme("https")
         .host("uai.unipus.cn")
         .port(443)
         .addPathSegments("api/cmgt/course/getCourseResourceInfoById/")
         .addPathSegments(courseResourceId)
         .build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .get()
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Course Resource Info By ID");
   }

   @Nullable
   public Response getCourseResourceInfoById(String courseResourceId) {
      return this.getCourseResourceInfoById(courseResourceId, null);
   }

   @Nullable
   public Response getAllTasksofCourse(@NotNull String courseInstanceId, @Nullable String authorization) {
      LOGGER.debug("Fetching all tasks of course.");
      HttpUrl url = new Builder()
         .scheme("https")
         .host("ucontent.unipus.cn")
         .port(443)
         .addPathSegments("course/api/course/")
         .addPathSegments(courseInstanceId)
         .addPathSegments("default")
         .build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .get()
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get All Tasks of Course");
   }

   @Nullable
   public Response getAllTasksofCourse(@NotNull String courseInstanceId) {
      return this.getAllTasksofCourse(courseInstanceId, null);
   }

   @Nullable
   public Response getAnswer(String courseInstanceId, String taskId, String openid, @Nullable String authorization) {
      LOGGER.debug("Fetching answer for task ID {} in course instance {}", taskId, courseInstanceId);
      String token = WebUtils.generateAuthToken(openid);
      HttpUrl url = new Builder()
         .scheme("https")
         .host("ucontent.unipus.cn")
         .port(443)
         .addPathSegments("course/api/v3/answer")
         .addPathSegments(courseInstanceId)
         .addPathSegments(taskId)
         .addPathSegments("default")
         .build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .get()
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .header("x-annotator-auth-token", token)
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Answer");
   }

   @Nullable
   public Response getAnswer(String courseInstanceId, String taskId, String openid) {
      return this.getAnswer(courseInstanceId, taskId, openid, null);
   }

   @Nullable
   public Response getTaskContent(String courseInstanceId, String taskId, String openid, @Nullable String authorization) {
      LOGGER.debug("Fetching content for task ID {} in course instance {}", taskId, courseInstanceId);
      String token = WebUtils.generateAuthToken(openid);
      HttpUrl url = new Builder()
         .scheme("https")
         .host("ucontent.unipus.cn")
         .port(443)
         .addPathSegments("course/api/v3/content")
         .addPathSegments(courseInstanceId)
         .addPathSegments(taskId)
         .addPathSegments("default")
         .build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .get()
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .header("x-annotator-auth-token", token)
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Task Content");
   }

   @Nullable
   public Response getTaskContent(String courseInstanceId, String taskId, String openid) {
      return this.getTaskContent(courseInstanceId, taskId, openid, null);
   }

   @Nullable
   public Response getTotalAndUnitSituation(long id, String appUserId, String authorization) {
      LOGGER.debug("Fetching progress of studying");
      HttpUrl url = new Builder()
         .scheme("https")
         .host("uai.unipus.cn")
         .port(443)
         .addPathSegments("api/tla/learningDetail/studyRecord/totalAndUnitSituation")
         .addQueryParameter("id", String.valueOf(id))
         .addQueryParameter("appUserId", appUserId)
         .build();
      Request request = new okhttp3.Request.Builder().url(url).get().header("authorization", authorization == null ? "" : authorization).build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Total and Unit Situation");
   }

   @Nullable
   public Response getTotalAndUnitSituation(long id, String appUserId) {
      return this.getTotalAndUnitSituation(id, appUserId, null);
   }

   @Nullable
   public Response getUnitTaskSituation(String nodeId, long id, String appUserId, String ssoId, @Nullable String authorization) {
      LOGGER.debug("Fetching task situation of unit {}", nodeId);
      HttpUrl url = new Builder()
         .scheme("https")
         .host("uai.unipus.cn")
         .port(443)
         .addPathSegments("api/tla/learningDetail/studyRecord/unitTaskSituation")
         .addQueryParameter("nodeId", nodeId)
         .addQueryParameter("id", String.valueOf(id))
         .addQueryParameter("appUserId", appUserId)
         .addQueryParameter("ssoId", ssoId)
         .build();
      Request request = new okhttp3.Request.Builder().url(url).get().header("authorization", authorization == null ? "" : authorization).build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Unit Task Situation");
   }

   @Nullable
   public Response getUnitTaskSituation(String nodeId, long id, String appUserId, String ssoId) {
      return this.getUnitTaskSituation(nodeId, id, appUserId, ssoId, null);
   }

   @Nullable
   public Response submit(String body, String openId, @Nullable String authorization) {
      LOGGER.debug("Submitting answers.");
      String token = WebUtils.generateAuthToken(openId);
      RequestBody requestBody = RequestBody.create(body, MediaType.parse("application/json; charset=utf-8"));
      HttpUrl url = new Builder().scheme("https").host("ucontent.unipus.cn").port(443).addPathSegments("course/api/v3/newExploration/submit").build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .post(requestBody)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .header("x-annotator-auth-token", token)
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Submit Answers");
   }

   public Response submit(String body, String openId) {
      return this.submit(body, openId, null);
   }

   public Response getTaskInfo(String courseInstanceId, String taskId, String version, String openId, String authorization) {
      LOGGER.debug("Getting Task Info.");
      String token = WebUtils.generateAuthToken(openId);
      HttpUrl url = new Builder()
         .scheme("https")
         .host("ucontent.unipus.cn")
         .port(443)
         .addPathSegments("api/mobile/user_module/")
         .addPathSegments(courseInstanceId)
         .addPathSegments(taskId + "-" + version)
         .build();
      Request request = new okhttp3.Request.Builder()
         .url(url)
         .get()
         .header("Authorization", authorization == null ? "" : authorization)
         .header("User-Agent", "UnipusHelperPro/1.0")
         .header("Connection", "keep-alive")
         .header("x-annotator-auth-token", token)
         .build();
      String reqTaskId = Thread.currentThread().getName();
      return this.executeAndRecord(request, reqTaskId, "Get Task Info");
   }

   public Response getTaskInfo(String courseResourceId, String taskId, String version, String openId) {
      return this.getTaskInfo(courseResourceId, taskId, version, openId, null);
   }

   public void clearCookies() {
      this.cookieJar.clear();
      LOGGER.debug("All cookies cleared.");
   }

   public void addCookie(Cookie cookie) {
      this.cookieJar.addCookie(cookie);
      LOGGER.debug("Cookie added: {}", cookie.toString());
   }

   public PersistentCookieJar getCookieJar() {
      return this.cookieJar;
   }
}
