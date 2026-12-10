package org.unipus.unipus;

import java.io.IOException;
import java.util.List;
import okhttp3.Response;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.ThreadContext;
import org.unipus.exceptions.LoginException;
import org.unipus.exceptions.TaskInitFailedException;
import org.unipus.util.JSONParsing;
import org.unipus.web.UnipusRequest;
import org.unipus.web.response.CourseListResponse;
import org.unipus.web.response.LoginResponse;
import org.unipus.web.response.UserInfoResponse;

public class Task implements Runnable {
   private static final Logger logger = LogManager.getLogger(Task.class);
   private final String taskId;
   private volatile String name;
   private volatile String processDescription;
   private volatile Task.Status status = Task.Status.INITIALIZING;
   private volatile int tasksCompleted;
   private volatile int totalTasks;
   private final UnipusRequest request;
   private volatile Task.UserOpration userOpration;
   private volatile List<CourseListResponse.Course> courseList;
   private volatile CourseListResponse.Course currentCourse;
   private volatile CourseListResponse.CourseResource currentCourseResource;
   private volatile Learn learn;
   private volatile User user;
   private volatile boolean stopRequested = false;
   private final Object pauseLock = new Object();
   private volatile boolean awaitingUserOperation = false;
   private Task.Listener listener;

   public Task(String taskId, String username, String password) {
      this.taskId = taskId;
      logger.info("Creating task for user: {}", username);

      try {
         this.request = new UnipusRequest(taskId);
      } catch (IOException var5) {
         logger.error("Failed to create UnipusRequest.", (Throwable)var5);
         throw new TaskInitFailedException("Task initialization failed: Failed to create UnipusRequest.");
      }

      this.login(username, password);
      this.status = Task.Status.READY;
   }

   private void login(String username, String password) {
      logger.info("User {} logging in...", username);
      Response response = this.request.login(username, password);
      if (response != null && response.isSuccessful()) {
         LoginResponse logininfo = JSONParsing.parseRequest(response, LoginResponse.class);
         if (logininfo != null && logininfo.getRs() != null) {
            this.user = new User(logininfo.getRs().getUsername(), logininfo.getRs().getJwt(), logininfo.getRs().getOpenId());
            response = this.request.getUserInfo();
            if (response != null && response.isSuccessful()) {
               UserInfoResponse userInfo = JSONParsing.parseRequest(response, UserInfoResponse.class);
               if (userInfo != null && userInfo.isSuccess()) {
                  this.name = userInfo.getValue().getUserInfo().getSchName() + " - " + userInfo.getValue().getUserInfo().getName();
                  this.user.setName(userInfo.getValue().getUserInfo().getName());
                  this.user.setSchoolName(userInfo.getValue().getUserInfo().getSchName());
                  this.user.setAppUserId(userInfo.getValue().getUserInfo().getAppUserId());
                  this.user.setSsoId(userInfo.getValue().getUserInfo().getSsoId());
                  this.setProcessDescription("登录成功，未启动");
                  logger.info("Login successful for user: {}", username);
               } else {
                  throw new LoginException("Get user info failed: Please try again later.");
               }
            } else {
               throw new LoginException("Get user info failed: Please check your internet.");
            }
         } else {
            throw new LoginException("Login failed: Please check your username and password.");
         }
      } else {
         throw new LoginException("Login failed: Please check your internet.");
      }
   }

   @Override
   public void run() {
      ThreadContext.put("taskId", this.taskId);
      Thread.currentThread().setName(this.taskId);

      try {
         this.stopRequested = false;
         this.setStatus(Task.Status.RUNNING);
         this.setProcessDescription("正在启动任务...");
         Response courseListResp = this.request.getCourseList();
         if (courseListResp == null || !courseListResp.isSuccessful()) {
            this.setStatus(Task.Status.ERROR);
            this.setProcessDescription("获取课程列表失败，请检查网络连接。");
            logger.error("Failed to get course list.");
            return;
         }

         CourseListResponse courseListResponse = JSONParsing.parseRequest(courseListResp, CourseListResponse.class);
         if (courseListResponse == null || !courseListResponse.isSuccess()) {
            this.setStatus(Task.Status.ERROR);
            this.setProcessDescription("解析课程列表失败，请稍后再试。");
            logger.error("Failed to parse course list response.");
            return;
         }

         this.courseList = courseListResponse.getValue().getCourseList();
         this.learn = new Learn();
         if (this.courseList.size() == 1) {
            this.currentCourse = this.courseList.getFirst();
            logger.info("Selected course: {}", this.currentCourse.getName());
            List<CourseListResponse.CourseResource> courseResourceList = this.currentCourse.getCourseResourceList();
            if (courseResourceList.size() == 1) {
               this.currentCourseResource = courseResourceList.getFirst();
               logger.info("Selected course resource: {}", this.currentCourseResource.getName());
               this.name = this.currentCourse.getName() + " - " + this.currentCourseResource.getName();
            } else if (!courseResourceList.isEmpty()) {
               this.setProcessDescription("请选择要学习的教程");
               this.userOpration = Task.UserOpration.CHOOSE_COURSE;
               this.waitForUserOperation();
               logger.info("User selected course resource: {}", this.currentCourseResource.getName());
               this.name = this.currentCourse.getName() + " - " + this.currentCourseResource.getName();
            }
         } else {
            if (this.courseList.size() <= 1) {
               this.setStatus(Task.Status.ERROR);
               this.setProcessDescription("未找到可学习的课程，请检查账号信息。");
               logger.error("No courses found for user: {}", this.user.getUsername());
               return;
            }

            this.setProcessDescription("请选择要学习的教程");
            this.userOpration = Task.UserOpration.CHOOSE_COURSE;
            this.waitForUserOperation();
            logger.info("User selected course: {}, course resource: {}", this.currentCourse.getName(), this.currentCourseResource.getName());
            this.name = this.currentCourse.getName() + " - " + this.currentCourseResource.getName();
         }

         if (this.currentCourse.getStartTime() >= System.currentTimeMillis() || this.currentCourse.getEndTime() <= System.currentTimeMillis()) {
            this.setProcessDescription("课程已结束，无法学习。");
            this.setStatus(Task.Status.ERROR);
            logger.error("Canceled learning course because course {} has ended", this.currentCourse.getName());
            return;
         }

         TaskManager.getInstance()
            .updateTaskProgress(this.taskId, this.currentCourseResource.getFinishPointNum(), this.currentCourseResource.getTotalPointNum());
         if (this.learn.startLearn(this, this.currentCourseResource)) {
            this.setStatus(Task.Status.COMPLETED);
            this.setProcessDescription("任务已完成。");
            logger.info("Task {} completed successfully for user: {}", this.taskId, this.user.getUsername());
            return;
         }

         if (!this.stopRequested) {
            this.setStatus(Task.Status.ERROR);
            this.setProcessDescription("任务因未知原因未完成，详情请查看日志。");
            logger.error("Failed to finish learning course for user: {}", this.user.getUsername());
            return;
         }
      } catch (Exception var7) {
         logger.error("Task {} encountered an unexpected error: {}", this.taskId, var7.getMessage(), var7);
         this.setStatus(Task.Status.ERROR);
         TaskManager.getInstance().handleUncaughtTaskException(this.taskId, var7);
         return;
      } finally {
         ThreadContext.remove("taskId");
      }
   }

   public Task.UserOpration getUserOpration() {
      return this.userOpration;
   }

   public String getName() {
      return this.name;
   }

   public String getTaskId() {
      return this.taskId;
   }

   public String getProcessDescription() {
      return this.processDescription;
   }

   public void setProcessDescription(String processDescription) {
      this.processDescription = processDescription;
      this.notifyChanged();
   }

   public Task.Status getStatus() {
      return this.status;
   }

   public void setStatus(Task.Status status) {
      this.status = status;
      this.notifyChanged();
   }

   public int getTasksCompleted() {
      return this.tasksCompleted;
   }

   public int getTotalTasks() {
      return this.totalTasks;
   }

   public void setTasksCompleted(int tasksCompleted) {
      this.tasksCompleted = tasksCompleted;
      this.notifyChanged();
   }

   public void setTotalTasks(int totalTasks) {
      this.totalTasks = totalTasks;
      this.notifyChanged();
   }

   public User getUser() {
      return this.user;
   }

   public List<CourseListResponse.Course> getCourseList() {
      return this.courseList;
   }

   public CourseListResponse.CourseResource getCurrentCourseResource() {
      return this.currentCourseResource;
   }

   public void setCurrentCourseResource(CourseListResponse.CourseResource currentCourseResource) {
      this.currentCourseResource = currentCourseResource;
   }

   public CourseListResponse.Course getCurrentCourse() {
      return this.currentCourse;
   }

   public void setCurrentCourse(CourseListResponse.Course selectedCourse) {
      this.currentCourse = selectedCourse;
   }

   UnipusRequest getRequest() {
      return this.request;
   }

   public int getProgressPercent() {
      if (this.totalTasks <= 0) {
         return 0;
      } else {
         int pct = (int)(this.tasksCompleted * 100L / this.totalTasks);
         if (pct < 0) {
            pct = 0;
         }

         if (pct > 100) {
            pct = 100;
         }

         return pct;
      }
   }

   public void waitForUserOperation() {
      synchronized (this.pauseLock) {
         this.awaitingUserOperation = true;
         this.setStatus(Task.Status.NEED_OPERATION);

         while (true) {
            if (this.status == Task.Status.PAUSED) {
               try {
                  this.pauseLock.wait();
               } catch (InterruptedException var4) {
               }

               if (this.stopRequested) {
                  break;
               }

               this.setStatus(Task.Status.NEED_OPERATION);
            } else {
               if (this.status != Task.Status.NEED_OPERATION) {
                  break;
               }

               try {
                  this.pauseLock.wait();
               } catch (InterruptedException var5) {
               }
            }
         }

         this.awaitingUserOperation = false;
      }
   }

   public void resumeTask() {
      synchronized (this.pauseLock) {
         if (!this.stopRequested && this.status != Task.Status.ERROR) {
            if (!this.awaitingUserOperation) {
               try {
                  this.pauseLock.notifyAll();
               } catch (IllegalMonitorStateException var6) {
               }

               this.setStatus(Task.Status.RUNNING);
            } else if (this.userOpration != Task.UserOpration.CHOOSE_COURSE || this.currentCourse != null && this.currentCourseResource != null) {
               try {
                  this.pauseLock.notifyAll();
               } catch (IllegalMonitorStateException var5) {
               }

               this.setStatus(Task.Status.RUNNING);
            } else {
               this.setStatus(Task.Status.NEED_OPERATION);

               try {
                  this.pauseLock.notifyAll();
               } catch (IllegalMonitorStateException var4) {
               }
            }
         }
      }
   }

   public void suspendTask() {
      synchronized (this.pauseLock) {
         if (!this.stopRequested) {
            this.setStatus(Task.Status.PAUSED);

            try {
               this.pauseLock.wait();
            } catch (InterruptedException var8) {
            } finally {
               if (!this.stopRequested && this.status != Task.Status.ERROR) {
                  this.setStatus(Task.Status.RUNNING);
               }
            }
         }
      }
   }

   public void requestPause() {
      synchronized (this.pauseLock) {
         if (!this.stopRequested) {
            this.setStatus(Task.Status.PAUSED);

            try {
               this.pauseLock.notifyAll();
            } catch (IllegalMonitorStateException var4) {
            }
         }
      }
   }

   public void requestStop() {
      synchronized (this.pauseLock) {
         this.stopRequested = true;
         this.setProcessDescription("已停止，未启动");
         this.setStatus(Task.Status.READY);

         try {
            this.pauseLock.notifyAll();
         } catch (IllegalMonitorStateException var4) {
         }
      }
   }

   public boolean isStopRequested() {
      return this.stopRequested;
   }

   public void waitForCooldown(long millis, String waitingDesc, String afterDesc) {
      if (millis > 0L && !this.stopRequested) {
         String originalDesc = this.getProcessDescription();
         this.setStatus(Task.Status.WAITING);
         if (waitingDesc != null && !waitingDesc.isEmpty()) {
            this.setProcessDescription(waitingDesc);
         }

         long deadline = System.currentTimeMillis() + millis;
         boolean showingWaitingDesc = true;
         long lastToggleTime = System.currentTimeMillis();
         synchronized (this.pauseLock) {
            while (!this.stopRequested && (this.status == Task.Status.WAITING || this.status == Task.Status.PAUSED)) {
               if (this.status == Task.Status.PAUSED) {
                  try {
                     this.pauseLock.wait(0L);
                  } catch (InterruptedException var19) {
                  }
               } else {
                  long now = System.currentTimeMillis();
                  if (now >= deadline) {
                     break;
                  }

                  if (now - lastToggleTime >= 5000L) {
                     showingWaitingDesc = !showingWaitingDesc;
                     this.setProcessDescription(showingWaitingDesc ? waitingDesc : "[WAITING] - " + originalDesc);
                     lastToggleTime = now;
                  }

                  long toWait = Math.min(1000L, Math.max(1L, deadline - now));

                  try {
                     this.pauseLock.wait(toWait);
                  } catch (InterruptedException var18) {
                  }
               }
            }
         }

         if (!this.stopRequested) {
            this.setStatus(Task.Status.RUNNING);
            if (afterDesc != null && !afterDesc.isEmpty()) {
               this.setProcessDescription(afterDesc);
            } else {
               this.setProcessDescription(originalDesc);
            }
         }
      } else {
         if (!this.stopRequested) {
            this.setStatus(Task.Status.RUNNING);
         }

         if (!this.stopRequested && afterDesc != null && !afterDesc.isEmpty()) {
            this.setProcessDescription(afterDesc);
         }
      }
   }

   public boolean isWaitingForUser() {
      return this.status == Task.Status.NEED_OPERATION;
   }

   public void setListener(Task.Listener listener) {
      this.listener = listener;
   }

   private void notifyChanged() {
      if (this.listener != null) {
         this.listener.onTaskChanged(this);
      }
   }

   public interface Listener {
      void onTaskChanged(Task var1);
   }

   public static enum Status {
      INITIALIZING,
      READY,
      NEED_OPERATION,
      WAITING,
      RUNNING,
      PAUSED,
      COMPLETED,
      ERROR;
   }

   public static enum UserOpration {
      CHOOSE_COURSE;
   }
}
