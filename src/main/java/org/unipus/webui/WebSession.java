package org.unipus.webui;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.apache.logging.log4j.core.LogEvent;
import org.unipus.exceptions.LoginException;
import org.unipus.exceptions.TaskInitFailedException;
import org.unipus.log.BroadcastAppender;
import org.unipus.log.LogCapture;
import org.unipus.log.Reporter;
import org.unipus.unipus.Task;
import org.unipus.unipus.TaskManager;
import org.unipus.unipus.User;
import org.unipus.web.RequestManager;
import org.unipus.web.response.CourseListResponse;

public final class WebSession {
   private static final int MAX_LOG_ENTRIES = 1500;
   private static final int MAX_NOTICES = 100;
   private static final int MAX_NETWORK_ENTRIES = 300;
   private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
   private final Gson gson = new Gson();
   private final Path appDir;
   private final Object logLock = new Object();
   private final Object noticeLock = new Object();
   private final Deque<Map<String, Object>> logs = new ArrayDeque<>();
   private final Set<String> logKeys = new HashSet<>();
   private final Deque<String> logKeyOrder = new ArrayDeque<>();
   private final Deque<Map<String, Object>> notices = new ArrayDeque<>();
   private long logSequence;
   private long noticeSequence;

   public WebSession(Path appDir) {
      this.appDir = appDir;
      this.installLogCapture();
      this.installTaskNotices();
   }

   private void installLogCapture() {
      BroadcastAppender appender = BroadcastAppender.getInstance();
      if (appender != null) {
         LogCapture.addListener(this::captureLog);
      }
   }

   private void captureLog(LogEvent event) {
      String message = event.getMessage() == null ? "" : event.getMessage().getFormattedMessage();
      if (message == null) {
         message = "";
      }

      if (message.length() > 12000) {
         message = message.substring(0, 12000) + "\n...";
      }

      String key = event.getTimeMillis() + "|" + event.getThreadName() + "|" + event.getLoggerName() + "|" + event.getLevel() + "|" + message;
      Map<String, Object> entry = new LinkedHashMap<>();
      synchronized (this.logLock) {
         if (this.logKeys.add(key)) {
            this.logKeyOrder.addLast(key);

            while (this.logKeyOrder.size() > 6000) {
               this.logKeys.remove(this.logKeyOrder.removeFirst());
            }

            entry.put("id", ++this.logSequence);
            entry.put("time", event.getTimeMillis());
            entry.put("timeText", TIME_FORMAT.format(Instant.ofEpochMilli(event.getTimeMillis())));
            entry.put("level", event.getLevel() == null ? "INFO" : event.getLevel().name());
            entry.put("logger", event.getLoggerName() == null ? "" : this.shortLogger(event.getLoggerName()));
            entry.put("thread", event.getThreadName() == null ? "" : event.getThreadName());
            entry.put("message", message);
            this.logs.addLast(entry);

            while (this.logs.size() > 1500) {
               this.logs.removeFirst();
            }
         }
      }
   }

   private void installTaskNotices() {
      TaskManager.getInstance().addListener(new TaskManager.Listener() {
         {
            Objects.requireNonNull(WebSession.this);
         }

         @Override
         public void onTaskAdded(Task task) {
         }

         @Override
         public void onTaskRemoved(String taskId) {
         }

         @Override
         public void onTaskUpdated(Task task) {
         }

         @Override
         public void onAllCleared() {
         }

         @Override
         public void onExceptionOccurred(String taskId, Throwable ex) {
            WebSession.this.addNotice("error", taskId, "任务异常", ex == null ? "任务发生未知异常" : String.valueOf(ex.getMessage()));
         }

         @Override
         public void onWarningOccurred(String taskId, String warning) {
            WebSession.this.addNotice("warning", taskId, "任务警告", warning);
         }
      });
   }

   public Map<String, Object> state(long logAfter, long noticeAfter) {
      this.syncLogsFromAppender();
      Map<String, Object> out = new LinkedHashMap<>();
      out.put("ok", true);
      out.put("version", "1.0.3-webview2");
      out.put("now", System.currentTimeMillis());
      List<Map<String, Object>> taskViews = new ArrayList<>();
      List<Task> tasks = new ArrayList<>(TaskManager.getInstance().getAllTasks());
      tasks.sort(Comparator.comparing(t -> t.getName() == null ? t.getTaskId() : t.getName()));

      for (Task task : tasks) {
         taskViews.add(this.toTaskView(task));
      }

      out.put("tasks", taskViews);
      List<Map<String, Object>> logViews = new ArrayList<>();
      synchronized (this.logLock) {
         for (Map<String, Object> log : this.logs) {
            if ((Long)log.get("id") > logAfter) {
               logViews.add(log);
            }

            if (logViews.size() >= 400) {
               break;
            }
         }

         out.put("lastLogId", this.logSequence);
      }

      out.put("logs", logViews);
      List<Map<String, Object>> noticeViews = new ArrayList<>();
      synchronized (this.noticeLock) {
         for (Map<String, Object> notice : this.notices) {
            if ((Long)notice.get("id") > noticeAfter) {
               noticeViews.add(notice);
            }
         }

         out.put("lastNoticeId", this.noticeSequence);
      }

      out.put("notices", noticeViews);
      return out;
   }

   public Map<String, Object> createTask(String username, String password) {
      if (username == null || username.isBlank()) {
         throw new IllegalArgumentException("请输入用户名、手机号或邮箱");
      } else if (password != null && !password.isEmpty()) {
         String taskId = "task-" + UUID.randomUUID();

         try {
            boolean created = TaskManager.getInstance().createAndAddTask(taskId, username.trim(), password);
            if (!created) {
               throw new IllegalStateException("任务创建失败，请稍后重试");
            } else {
               Task task = TaskManager.getInstance().getTask(taskId);
               this.addNotice("success", taskId, "账号已添加", task == null ? "登录成功" : task.getName());
               return this.toTaskView(task);
            }
         } catch (LoginException var6) {
            this.addNotice("error", taskId, "登录失败", this.readableLoginError(var6));
            throw var6;
         } catch (TaskInitFailedException var7) {
            this.addNotice("error", taskId, "初始化失败", String.valueOf(var7.getMessage()));
            throw var7;
         }
      } else {
         throw new IllegalArgumentException("请输入密码");
      }
   }

   public Map<String, Object> taskAction(String taskId, String action) {
      TaskManager manager = TaskManager.getInstance();
      Task task = manager.getTask(taskId);
      if (task == null) {
         throw new IllegalArgumentException("任务不存在或已被移除");
      } else {
         boolean changed = switch (action) {
            case "start" -> manager.startTask(taskId);
            case "pause" -> manager.suspendTask(taskId);
            case "resume" -> manager.resumeTask(taskId);
            case "stop" -> manager.stopTask(taskId);
            default -> throw new IllegalArgumentException("未知操作: " + action);
         };
         if (!changed) {
            throw new IllegalStateException("当前状态无法执行该操作");
         } else {
            return this.toTaskView(manager.getTask(taskId));
         }
      }
   }

   public boolean removeTask(String taskId) {
      boolean removed = TaskManager.getInstance().removeTask(taskId);
      if (removed) {
         this.addNotice("info", taskId, "任务已移除", "任务已从列表中移除");
      }

      return removed;
   }

   public void clearTasks() {
      TaskManager.getInstance().clearAll();
      this.addNotice("info", null, "列表已清空", "所有任务均已停止并移除");
   }

   public Map<String, Object> selectCourse(String taskId, int courseIndex, int resourceIndex) {
      Task task = TaskManager.getInstance().getTask(taskId);
      if (task == null) {
         throw new IllegalArgumentException("任务不存在或已被移除");
      } else {
         List<CourseListResponse.Course> courses = task.getCourseList();
         if (courses != null && courseIndex >= 0 && courseIndex < courses.size()) {
            CourseListResponse.Course course = courses.get(courseIndex);
            List<CourseListResponse.CourseResource> resources = course.getCourseResourceList();
            if (resources != null && resourceIndex >= 0 && resourceIndex < resources.size()) {
               task.setCurrentCourse(course);
               task.setCurrentCourseResource(resources.get(resourceIndex));
               task.resumeTask();
               TaskManager.getInstance().notifyUpdated(task);
               this.addNotice("success", taskId, "教程已选择", course.getName() + " / " + resources.get(resourceIndex).getName());
               return this.toTaskView(task);
            } else {
               throw new IllegalArgumentException("教程选择无效");
            }
         } else {
            throw new IllegalArgumentException("课程选择无效");
         }
      }
   }

   public List<Map<String, Object>> networkRecords() {
      List<RequestManager.RequestRecord> all = RequestManager.getInstance().getRecords();
      int from = Math.max(0, all.size() - 300);
      List<Map<String, Object>> result = new ArrayList<>();

      for (int i = from; i < all.size(); i++) {
         RequestManager.RequestRecord record = all.get(i);
         Map<String, Object> item = new LinkedHashMap<>();
         item.put("time", record.timestamp);
         item.put("timeText", TIME_FORMAT.format(Instant.ofEpochMilli(record.timestamp)));
         item.put("taskId", record.taskId);
         item.put("method", record.requestMethod);
         item.put("url", this.stripQuery(record.requestUrl));
         item.put("status", record.statusCode);
         item.put("duration", record.durationMs);
         item.put("size", record.responseSize);
         item.put("error", record.error);
         result.add(item);
      }

      return result;
   }

   public void clearLogs() {
      synchronized (this.logLock) {
         this.logs.clear();
      }
   }

   private void syncLogsFromAppender() {
      BroadcastAppender appender = BroadcastAppender.getInstance();
      if (appender != null) {
         for (LogEvent event : appender.getAllLogs()) {
            this.captureLog(event);
         }
      }
   }

   public void clearNetworkRecords() {
      RequestManager.getInstance().clear();
   }

   public Map<String, Object> generateReport() throws Exception {
      Path reportDir = this.appDir.resolve("reports");
      Files.createDirectories(reportDir);
      String fileName = "unipus-report-" + System.currentTimeMillis() + ".zip";
      Path report = reportDir.resolve(fileName);
      Reporter.generateAndSaveReports(report.toString());
      this.addNotice("success", null, "报告已生成", report.toString());
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("ok", true);
      result.put("path", report.toAbsolutePath().toString());
      return result;
   }

   public String toJson(Object value) {
      return this.gson.toJson(value);
   }

   private Map<String, Object> toTaskView(Task task) {
      Map<String, Object> view = new LinkedHashMap<>();
      if (task == null) {
         return view;
      } else {
         Task.Status status = task.getStatus();
         User user = task.getUser();
         view.put("id", task.getTaskId());
         view.put("name", this.valueOr(task.getName(), "未命名任务"));
         view.put("description", this.valueOr(task.getProcessDescription(), ""));
         view.put("status", status == null ? "INITIALIZING" : status.name());
         view.put("statusText", this.statusText(status));
         view.put("completed", task.getTasksCompleted());
         view.put("total", task.getTotalTasks());
         view.put("percent", task.getProgressPercent());
         if (user != null) {
            Map<String, Object> userView = new LinkedHashMap<>();
            userView.put("username", this.valueOr(user.getUsername(), ""));
            userView.put("name", this.valueOr(user.getName(), ""));
            userView.put("school", this.valueOr(user.getSchoolName(), ""));
            view.put("user", userView);
         }

         boolean needsCourse = status == Task.Status.NEED_OPERATION && task.getUserOpration() == Task.UserOpration.CHOOSE_COURSE;
         view.put("needsCourseSelection", needsCourse);
         view.put("courseList", this.toCourseViews(task.getCourseList()));
         boolean active = status == Task.Status.RUNNING
            || status == Task.Status.WAITING
            || status == Task.Status.PAUSED
            || status == Task.Status.NEED_OPERATION;
         view.put("canStart", status == Task.Status.READY || status == Task.Status.ERROR);
         view.put("canPause", status == Task.Status.RUNNING || status == Task.Status.WAITING || status == Task.Status.NEED_OPERATION);
         view.put("canResume", status == Task.Status.PAUSED || status == Task.Status.WAITING || status == Task.Status.NEED_OPERATION);
         view.put("canStop", active);
         view.put("active", active);
         return view;
      }
   }

   private List<Map<String, Object>> toCourseViews(List<CourseListResponse.Course> courses) {
      List<Map<String, Object>> result = new ArrayList<>();
      if (courses == null) {
         return result;
      } else {
         for (CourseListResponse.Course course : courses) {
            Map<String, Object> courseView = new LinkedHashMap<>();
            courseView.put("id", course.getId());
            courseView.put("name", this.valueOr(course.getName(), "未命名课程"));
            courseView.put("className", this.valueOr(course.getClassName(), ""));
            courseView.put("gradeName", this.valueOr(course.getGradeName(), ""));
            List<Map<String, Object>> resources = new ArrayList<>();
            if (course.getCourseResourceList() != null) {
               for (CourseListResponse.CourseResource resource : course.getCourseResourceList()) {
                  Map<String, Object> resourceView = new LinkedHashMap<>();
                  resourceView.put("id", resource.getId());
                  resourceView.put("name", this.valueOr(resource.getName(), "未命名教程"));
                  resourceView.put("completed", resource.getFinishPointNum());
                  resourceView.put("total", resource.getTotalPointNum());
                  resources.add(resourceView);
               }
            }

            courseView.put("resources", resources);
            result.add(courseView);
         }

         return result;
      }
   }

   private void addNotice(String type, String taskId, String title, String message) {
      Map<String, Object> notice = new LinkedHashMap<>();
      synchronized (this.noticeLock) {
         notice.put("id", ++this.noticeSequence);
         notice.put("time", System.currentTimeMillis());
         notice.put("type", type);
         notice.put("taskId", taskId);
         notice.put("title", title);
         notice.put("message", message == null ? "" : message);
         this.notices.addLast(notice);

         while (this.notices.size() > 100) {
            this.notices.removeFirst();
         }
      }
   }

   private String statusText(Task.Status status) {
      if (status == null) {
         return "初始化";
      } else {
         return switch (status) {
            case INITIALIZING -> "初始化";
            case READY -> "待启动";
            case NEED_OPERATION -> "需要操作";
            case WAITING -> "等待中";
            case RUNNING -> "运行中";
            case PAUSED -> "已暂停";
            case COMPLETED -> "已完成";
            case ERROR -> "出错";
         };
      }
   }

   private String readableLoginError(Throwable error) {
      String message = error.getMessage();
      if (message == null || message.isBlank()) {
         message = "登录失败，请检查账号密码和网络";
      }

      if (message.contains("username and password")) {
         return "登录失败，请检查账号密码";
      } else {
         return message.contains("internet") ? "登录失败，请检查网络连接" : message;
      }
   }

   private String shortLogger(String logger) {
      int dot = logger.lastIndexOf(46);
      return dot >= 0 ? logger.substring(dot + 1) : logger;
   }

   private String stripQuery(String url) {
      if (url == null) {
         return "";
      } else {
         int query = url.indexOf(63);
         return query >= 0 ? url.substring(0, query) : url;
      }
   }

   private String valueOr(String value, String fallback) {
      return value != null && !value.isBlank() ? value : fallback;
   }
}
