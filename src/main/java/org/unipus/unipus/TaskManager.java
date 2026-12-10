package org.unipus.unipus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.unipus.exceptions.CourseInstanceInitException;
import org.unipus.exceptions.LoginException;
import org.unipus.exceptions.TaskInitFailedException;

public class TaskManager {
   private static final Logger logger = LogManager.getLogger(TaskManager.class);
   private static TaskManager instance;
   private final Map<String, Task> tasks = new ConcurrentHashMap<>();
   private final Map<String, Future<?>> futures = new ConcurrentHashMap<>();
   private final List<TaskManager.Listener> listeners = new CopyOnWriteArrayList<>();
   private final ExecutorService executor;

   private TaskManager() {
      int threads = Math.max(1, Runtime.getRuntime().availableProcessors());
      this.executor = Executors.newFixedThreadPool(threads);
   }

   public static synchronized TaskManager getInstance() {
      if (instance == null) {
         instance = new TaskManager();
      }

      return instance;
   }

   public void addListener(TaskManager.Listener l) {
      if (l != null) {
         this.listeners.add(l);
      }
   }

   public void removeListener(TaskManager.Listener l) {
      this.listeners.remove(l);
   }

   private void notifyAdded(Task task) {
      for (TaskManager.Listener l : this.listeners) {
         try {
            l.onTaskAdded(task);
         } catch (Exception var5) {
         }
      }
   }

   private void notifyRemoved(String taskId) {
      for (TaskManager.Listener l : this.listeners) {
         try {
            l.onTaskRemoved(taskId);
         } catch (Exception var5) {
         }
      }
   }

   public void notifyUpdated(Task task) {
      for (TaskManager.Listener l : this.listeners) {
         try {
            l.onTaskUpdated(task);
         } catch (Exception var5) {
         }
      }
   }

   private void notifyAllCleared() {
      for (TaskManager.Listener l : this.listeners) {
         try {
            l.onAllCleared();
         } catch (Exception var4) {
         }
      }
   }

   public boolean createAndAddTask(String taskId, String username, String password) {
      if (taskId == null) {
         return false;
      } else if (this.tasks.containsKey(taskId)) {
         return false;
      } else {
         try {
            Task t = new Task(taskId, username, password);
            t.setTotalTasks(0);
            t.setTasksCompleted(0);
            t.setListener(this::notifyUpdated);
            this.tasks.put(taskId, t);
            this.notifyAdded(t);
            logger.info("Task {} added.", taskId);
            return true;
         } catch (LoginException var5) {
            logger.error("Login Failed.", (Throwable)var5);
            throw new LoginException(var5);
         } catch (TaskInitFailedException var6) {
            logger.error("Task Init Failed.", (Throwable)var6);
            throw new TaskInitFailedException(var6);
         } catch (Exception var7) {
            logger.error("Failed to create task {}", taskId, var7);
            return false;
         }
      }
   }

   public boolean addTask(Task task) {
      if (task != null && task.getTaskId() != null) {
         String id = task.getTaskId();
         if (this.tasks.containsKey(id)) {
            return false;
         } else {
            task.setListener(this::notifyUpdated);
            this.tasks.put(id, task);
            this.notifyAdded(task);
            logger.info("Task {} added.", id);
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean startTask(String taskId) {
      Task t = this.tasks.get(taskId);
      if (t == null) {
         return false;
      } else if (this.futures.containsKey(taskId)) {
         return false;
      } else {
         Future<?> f = this.executor.submit(() -> {
            try {
               t.run();
            } catch (CourseInstanceInitException var4) {
               this.unsupportedCourseException(taskId, var4);
            } catch (Throwable var5) {
               this.handleUncaughtTaskException(taskId, var5);
            }
         });
         this.futures.put(taskId, f);
         this.executor.submit(() -> {
            try {
               f.get();
            } catch (Exception var8) {
            } finally {
               this.futures.remove(taskId);
               this.notifyUpdated(t);
            }
         });
         return true;
      }
   }

   public boolean suspendTask(String taskId) {
      Task t = this.tasks.get(taskId);
      if (t == null) {
         return false;
      } else {
         try {
            Task.Status s = t.getStatus();
            if (s == Task.Status.PAUSED) {
               this.notifyUpdated(t);
               return true;
            } else {
               t.setProcessDescription("已暂停，等待用户恢复");
               t.requestPause();
               this.notifyUpdated(t);
               return true;
            }
         } catch (Exception var4) {
            logger.error("Failed to suspend task {}", taskId, var4);
            return false;
         }
      }
   }

   public boolean resumeTask(String taskId) {
      Task t = this.tasks.get(taskId);
      if (t == null) {
         return false;
      } else {
         try {
            t.resumeTask();
            this.notifyUpdated(t);
            return true;
         } catch (Exception var4) {
            logger.error("Failed to resume task {}", taskId, var4);
            return false;
         }
      }
   }

   public boolean stopTask(String taskId) {
      Task t = this.tasks.get(taskId);
      if (t != null) {
         try {
            t.requestStop();
         } catch (Exception var7) {
         }
      }

      Future<?> f = this.futures.remove(taskId);
      boolean cancelled = false;
      if (f != null) {
         try {
            cancelled = f.cancel(true);
         } catch (Exception var6) {
            logger.warn("Cancel future failed for task {}", taskId, var6);
         }

         logger.info("Cancel task {} -> {}", taskId, cancelled);
      }

      if (t != null) {
         this.notifyUpdated(t);
      }

      return cancelled || t != null;
   }

   public boolean removeTask(String taskId) {
      if (taskId == null) {
         return false;
      } else {
         this.stopTask(taskId);
         Task removed = this.tasks.remove(taskId);
         this.futures.remove(taskId);
         if (removed != null) {
            this.notifyRemoved(taskId);
            logger.info("Task {} removed.", taskId);
            return true;
         } else {
            return false;
         }
      }
   }

   public void clearAll() {
      for (Future<?> f : this.futures.values()) {
         try {
            f.cancel(true);
         } catch (Exception var4) {
         }
      }

      this.futures.clear();
      this.tasks.clear();
      this.notifyAllCleared();
      logger.info("All tasks cleared.");
   }

   public Task getTask(String taskId) {
      return this.tasks.get(taskId);
   }

   public List<Task> getAllTasks() {
      return Collections.unmodifiableList(new ArrayList<>(this.tasks.values()));
   }

   public void updateTaskProgress(String taskId, int completed, int total) {
      Task t = this.tasks.get(taskId);
      if (t != null) {
         t.setTotalTasks(total);
         t.setTasksCompleted(completed);
         this.notifyUpdated(t);
      }
   }

   public List<Task> getWaitingTasks() {
      List<Task> res = new ArrayList<>();

      for (Task t : this.tasks.values()) {
         if (t.isWaitingForUser()) {
            res.add(t);
         }
      }

      return res;
   }

   public boolean isTaskWaiting(String taskId) {
      Task t = this.tasks.get(taskId);
      return t != null && t.isWaitingForUser();
   }

   public void shutdown() {
      try {
         this.executor.shutdownNow();
      } catch (Exception var2) {
      }
   }

   public void notifyWarning(String taskId, String warning) {
      for (TaskManager.Listener l : this.listeners) {
         try {
            l.onWarningOccurred(taskId, warning);
         } catch (Exception var6) {
         }
      }
   }

   public void unsupportedCourseException(String taskId, Exception e) {
      String warning = "当前程序不支持你的教程，如果要获取支持，请按照以下步骤反馈：\n\n1. 点击 调试 -> 生成报告 导出报告文件\n2. 在Github Issues页面创建新的Issue，描述你遇到的问题，包括日志报错信息和你的教程信息。\n3. 将导出的报告文件发送到邮箱 1362105606@qq.com，请在邮件正文中注明 Issue 编号，比如 #114514。\n\n注意：虽然导出的报告文件已经过滤掉绝大多数你的隐私信息，但仍然不保证有其他方式可以还原出你的隐私信息，所以尽量不要在 Github Issues 附件中上传。\n---------------------\n具体异常信息：\n"
         + e.getMessage();
      Task t = this.tasks.get(taskId);
      if (t != null) {
         try {
            t.setStatus(Task.Status.ERROR);
            t.setProcessDescription("不支持的教程类型");
            this.stopTask(taskId);
         } catch (Exception var6) {
         }
      }

      this.notifyWarning(taskId, warning);
   }

   public void handleUncaughtTaskException(String taskId, Throwable ex) {
      logger.error("Uncaught exception in task {}: {}", taskId, ex.toString(), ex);
      Task t = this.tasks.get(taskId);
      if (t != null) {
         try {
            t.setStatus(Task.Status.ERROR);
            String msg = ex.getClass().getSimpleName();
            if (ex.getMessage() != null && !ex.getMessage().isEmpty()) {
               msg = msg + " - " + ex.getMessage();
            }

            t.setProcessDescription("发生未捕获异常：" + msg);
         } catch (Exception var9) {
         }
      }

      for (TaskManager.Listener l : this.listeners) {
         try {
            l.onExceptionOccurred(taskId, ex);
         } catch (Exception var8) {
         }
      }

      try {
         this.stopTask(taskId);
      } catch (Exception var7) {
      }
   }

   public interface Listener {
      void onTaskAdded(Task var1);

      void onTaskRemoved(String var1);

      void onTaskUpdated(Task var1);

      void onAllCleared();

      void onExceptionOccurred(String var1, Throwable var2);

      void onWarningOccurred(String var1, String var2);
   }
}
