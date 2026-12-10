package org.unipus.unipus;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.Response;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.unipus.exceptions.NetworkException;
import org.unipus.exceptions.UnknownQuestionTypeException;
import org.unipus.util.JSONParsing;
import org.unipus.util.StringProcesser;
import org.unipus.util.WebUtils;
import org.unipus.web.UnipusRequest;
import org.unipus.web.response.AllTaskofCourseResponse;
import org.unipus.web.response.AnswerResponse;
import org.unipus.web.response.CourseListResponse;
import org.unipus.web.response.CourseResourceInfoByIdResponse;
import org.unipus.web.response.RequiredPartofCourseResponse;
import org.unipus.web.response.SubmitResponse;
import org.unipus.web.response.TaskInfoResponse;
import org.unipus.web.response.TotalAndUnitSituationResponse;

public class Learn {
   private static final Logger logger = LogManager.getLogger(Learn.class);
   UnipusRequest request;
   private String courseName;
   private long resourceId;
   private String courseResourceId;
   private String courseInstanceId;
   private int strategyId;
   private String courseResourceName;
   private CourseDetail course;
   private HashMap<String, List<String>> requiredTasks;
   private TotalAndUnitSituationResponse totalProgress;
   private UnitTaskSituation unitProgress;
   private final int MAX_SUBMIT_PER_MINUTE = 5;
   private final LinkedList<Long> submitTimestamps = new LinkedList<>();

   public boolean startLearn(Task task, CourseListResponse.CourseResource resource) {
      logger.info("Start learning.");
      if (!this.checkpoint(task)) {
         return false;
      } else {
         task.setProcessDescription("正在获取教程信息");
         this.request = task.getRequest();
         if (!this.checkpoint(task)) {
            return false;
         } else {
            Response courseResourceInfo = this.request.getCourseResourceInfoById(String.valueOf(resource.getId()));
            if (task.isStopRequested()) {
               return false;
            } else if (courseResourceInfo != null && courseResourceInfo.isSuccessful()) {
               CourseResourceInfoByIdResponse courseInfo = JSONParsing.parseRequest(courseResourceInfo, CourseResourceInfoByIdResponse.class);
               if (!this.checkpoint(task)) {
                  return false;
               } else if (courseInfo != null && courseInfo.isSuccess()) {
                  this.courseName = courseInfo.getValue().getCourseResource().getCourseName();
                  this.resourceId = courseInfo.getValue().getCourseResource().getCourseResourceId();
                  this.courseResourceId = courseInfo.getValue().getCourseResource().getResourceId();
                  this.courseInstanceId = courseInfo.getValue().getCourseResource().getCourseInstanceId();
                  this.strategyId = courseInfo.getValue().getCourseResource().getStrategyId();
                  this.courseResourceName = courseInfo.getValue().getCourseResource().getTutorial().getResourceName();
                  if (!this.checkpoint(task)) {
                     return false;
                  } else {
                     task.setProcessDescription("正在获取所有题目信息");
                     Response allTaskInfo = this.request.getAllTasksofCourse(resource.getInstanceId());
                     if (!this.checkpoint(task)) {
                        return false;
                     } else if (allTaskInfo != null && allTaskInfo.isSuccessful()) {
                        AllTaskofCourseResponse courseDetailInfo = JSONParsing.parseRequest(allTaskInfo, AllTaskofCourseResponse.class);
                        if (!this.checkpoint(task)) {
                           return false;
                        } else if (courseDetailInfo != null && courseDetailInfo.getCode() == 0) {
                           this.course = CourseDetail.valueOf(courseDetailInfo.getCourse());
                           if (!this.checkpoint(task)) {
                              return false;
                           } else {
                              task.setProcessDescription("正在获取必修课程信息");
                              Response requiredPartofCourse = this.request.getRequiredPartofCourse(resource.getStrategyId(), String.valueOf(this.resourceId));
                              if (!this.checkpoint(task)) {
                                 return false;
                              } else if (requiredPartofCourse != null && requiredPartofCourse.isSuccessful()) {
                                 RequiredPartofCourseResponse requiredTasksDetail = JSONParsing.parseRequest(
                                    requiredPartofCourse, RequiredPartofCourseResponse.class
                                 );
                                 if (!this.checkpoint(task)) {
                                    return false;
                                 } else if (requiredTasksDetail != null && requiredTasksDetail.isSuccess()) {
                                    this.requiredTasks = requiredTasksDetail.getAllRequiredTasksinMap();
                                    if (!this.checkpoint(task)) {
                                       return false;
                                    } else {
                                       task.setProcessDescription("正在查询学习进度");
                                       Response totalAndUnitSituation = this.request.getTotalAndUnitSituation(this.resourceId, task.getUser().getAppUserId());
                                       if (!this.checkpoint(task)) {
                                          return false;
                                       } else if (totalAndUnitSituation != null && totalAndUnitSituation.isSuccessful()) {
                                          TotalAndUnitSituationResponse totalAndUnitSituationResponse = JSONParsing.parseRequest(
                                             totalAndUnitSituation, TotalAndUnitSituationResponse.class
                                          );
                                          if (!this.checkpoint(task)) {
                                             return false;
                                          } else if (totalAndUnitSituationResponse != null && totalAndUnitSituationResponse.isSuccess()) {
                                             this.totalProgress = totalAndUnitSituationResponse;
                                             if (!this.checkpoint(task)) {
                                                return false;
                                             } else if (this.totalProgress.getValue().getTotalDetail().getFinishProgress() == 100.0) {
                                                logger.info("All units have been completed.");
                                                task.setProcessDescription("所有单元已完成学习");
                                                task.setStatus(Task.Status.COMPLETED);
                                                return true;
                                             } else {
                                                for (TotalAndUnitSituationResponse.Unit unit : this.totalProgress.getValue().getUnitList()) {
                                                   if (task.isStopRequested()) {
                                                      return false;
                                                   }

                                                   task.setProcessDescription("正在学习" + unit.getCaption() + " : " + unit.getName());
                                                   if (unit.getFinishProgress() == 100.0) {
                                                      logger.info("{} : {} has been completed.", unit.getCaption(), unit.getName());
                                                      task.setProcessDescription(unit.getCaption() + " : " + unit.getName() + "已完成");
                                                   } else {
                                                      if (task.isStopRequested()) {
                                                         return false;
                                                      }

                                                      if (this.learnUnit(task, unit)) {
                                                         task.setProcessDescription(unit.getCaption() + " : " + unit.getName() + "已完成");
                                                      } else {
                                                         if (task.isStopRequested()) {
                                                            return false;
                                                         }

                                                         task.setProcessDescription("单元 " + unit.getCaption() + " : " + unit.getName() + " 已跳过: 无必修课程或均已完成");
                                                         logger.info("All task completed unit: {} : {}, skipped.", unit.getCaption(), unit.getName());
                                                      }
                                                   }
                                                }

                                                return true;
                                             }
                                          } else {
                                             logger.error("Failed to obtain the learning progress of the unit");
                                             task.setStatus(Task.Status.ERROR);
                                             task.setProcessDescription("获取学习进度失败，请检查网络连接然后重试");
                                             throw new NetworkException("Get learning progress id failed: Please try again later。");
                                          }
                                       } else {
                                          logger.error("Failed to obtain the learning progress of the unit");
                                          task.setStatus(Task.Status.ERROR);
                                          task.setProcessDescription("获取学习进度失败，请检查网络连接然后重试");
                                          throw new NetworkException("Get learning progress id failed: Please try again later.");
                                       }
                                    }
                                 } else {
                                    logger.error("Failed to get all task info of course.");
                                    task.setStatus(Task.Status.ERROR);
                                    task.setProcessDescription("获取必修课程信息失败，请检查网络连接然后重试");
                                    throw new NetworkException("Get required task id failed: Please try again later.");
                                 }
                              } else {
                                 logger.error("Failed to get required part of course.");
                                 task.setStatus(Task.Status.ERROR);
                                 task.setProcessDescription("获取必修课程信息失败，请检查网络连接然后重试");
                                 throw new NetworkException("Get required task id failed: Please try again later.");
                              }
                           }
                        } else {
                           logger.error("Failed to get all task info of course.");
                           task.setStatus(Task.Status.ERROR);
                           task.setProcessDescription("获取教程信息失败，请检查网络连接然后重试");
                           throw new NetworkException("Get course info failed: Please try again later.");
                        }
                     } else {
                        logger.error("Failed to get course detail info.");
                        task.setStatus(Task.Status.ERROR);
                        task.setProcessDescription("获取教程信息失败，请检查网络连接然后重试");
                        throw new NetworkException("Get course info failed: Please try again later.");
                     }
                  }
               } else {
                  logger.error("Failed to get course resource info.");
                  task.setStatus(Task.Status.ERROR);
                  task.setProcessDescription("获取教程信息失败，请检查网络连接然后重试");
                  throw new NetworkException("Get course info failed: Please try again later.");
               }
            } else {
               logger.error("Failed to get course resource info.");
               task.setStatus(Task.Status.ERROR);
               task.setProcessDescription("获取教程信息失败，请检查网络连接然后重试");
               throw new NetworkException("Get course info failed: Please try again later.");
            }
         }
      }
   }

   private boolean learnUnit(Task task, TotalAndUnitSituationResponse.Unit unit) {
      if (!this.checkpoint(task)) {
         return false;
      } else {
         task.setProcessDescription("正在学习" + unit.getCaption() + " : " + unit.getName());
         Response courseTimeResponse = this.request.getTaskTimeInfo(this.courseInstanceId, task.getUser().getOpenId(), unit.getNodeId());

         try {
            Response unitTaskSituationResponse = courseTimeResponse;

            try {
               if (courseTimeResponse == null || !courseTimeResponse.isSuccessful()) {
                  throw new IOException();
               }

               this.course.initTaskTimes(courseTimeResponse.body().string());
            } catch (Throwable var10) {
               if (courseTimeResponse != null) {
                  try {
                     unitTaskSituationResponse.close();
                  } catch (Throwable var9) {
                     var10.addSuppressed(var9);
                  }
               }

               throw var10;
            }

            if (courseTimeResponse != null) {
               courseTimeResponse.close();
            }
         } catch (IOException var11) {
            logger.error("Failed to get the time info of tasks");
            task.setStatus(Task.Status.ERROR);
            task.setProcessDescription("获取任务开始结束时间失败，请检查网络连接然后重试");
            throw new NetworkException("Get time info of tasks failed: Please try again later.");
         }

         Response unitTaskSituationResponse = this.request
            .getUnitTaskSituation(unit.getNodeId(), this.resourceId, task.getUser().getAppUserId(), task.getUser().getSsoId());
         if (!this.checkpoint(task)) {
            return false;
         } else if (unitTaskSituationResponse != null && unitTaskSituationResponse.isSuccessful()) {
            this.unitProgress = UnitTaskSituation.parse(unitTaskSituationResponse);
            if (!this.checkpoint(task)) {
               return false;
            } else if (this.unitProgress == null) {
               logger.error("Failed to get the learning progress of the task");
               task.setStatus(Task.Status.ERROR);
               task.setProcessDescription("获取单元学习进度失败，请检查网络连接然后重试");
               throw new NetworkException("Get unit learning progress id failed: Please try again later.");
            } else if (!this.checkpoint(task)) {
               return false;
            } else {
               List<String> unitRequiredTasks = this.requiredTasks.get(unit.getNodeId());
               if (unitRequiredTasks != null && !unitRequiredTasks.isEmpty()) {
                  if (!this.checkpoint(task)) {
                     return false;
                  } else {
                     List<String> needLearnTasks = unitRequiredTasks.stream()
                        .filter(taskIdx -> this.unitProgress.getNodeByNodeId(taskIdx).getFinishProgress() != 100.0)
                        .toList();
                     if (needLearnTasks.isEmpty()) {
                        return false;
                     } else {
                        for (String taskId : needLearnTasks) {
                           task.setProcessDescription("正在学习任务 " + unit.getCaption() + " : " + unit.getName() + " - " + this.course.getNode(taskId).getName());
                           if (!this.learnTask(task, taskId)) {
                              if (task.isStopRequested()) {
                                 return false;
                              }

                              task.setProcessDescription("不支持的任务 " + unit.getCaption() + " : " + unit.getName() + " - " + this.course.getNode(taskId).getName());
                           }
                        }

                        return true;
                     }
                  }
               } else {
                  return false;
               }
            }
         } else {
            logger.error("Failed to get the learning progress of the task");
            task.setStatus(Task.Status.ERROR);
            task.setProcessDescription("获取单元学习进度失败，请检查网络连接然后重试");
            throw new NetworkException("Get unit learning progress id failed: Please try again later.");
         }
      }
   }

   private boolean learnTask(Task task, String taskId) {
      if (!this.checkpoint(task)) {
         return false;
      } else {
         List<Long> ids = new ArrayList<>();
         List<List<List<String>>> answers = new ArrayList<>();
         long now = System.currentTimeMillis() / 1000L;
         long taskStartTime = this.course.getTaskStartTime(taskId);
         long taskEndTime = this.course.getTaskEndTime(taskId);
         if (taskStartTime == 0L || taskEndTime == 0L || taskStartTime < now && now < taskEndTime) {
            List<CourseDetail.Node.BaseType> questionTypes;
            try {
               questionTypes = this.course.getQuestionTypes(taskId);
            } catch (UnknownQuestionTypeException var24) {
               logger.warn("Unknown question type of task {}, skipped.", taskId);
               return false;
            }

            if (questionTypes.size() != 1) {
               return false;
            } else {
               List<CourseDetail.Node.BaseType> typesNeedSkip = List.of(
                  CourseDetail.Node.BaseType.DISCUSSION,
                  CourseDetail.Node.BaseType.MULTI_FILE_UPLOAD,
                  CourseDetail.Node.BaseType.EXIT_TICKET,
                  CourseDetail.Node.BaseType.UNKNOWN
               );
               if (!Collections.disjoint(questionTypes, typesNeedSkip)) {
                  logger.info("Unsupported question type of task {} : {}, skipped.", taskId, Arrays.toString(questionTypes.toArray()));
                  return false;
               } else {
                  boolean ungradedTask = this.isUngraded(taskId);
                  if (!new HashSet<>(CourseDetail.PRESET_MODES).containsAll(questionTypes)) {
                     if (!this.checkpoint(task)) {
                        return false;
                     }

                     Response answerRes = this.request.getAnswer(this.courseInstanceId, taskId, task.getUser().getOpenId());
                     if (!this.checkpoint(task)) {
                        return false;
                     }

                     if (answerRes == null || !answerRes.isSuccessful()) {
                        task.setStatus(Task.Status.ERROR);
                        task.setProcessDescription("获取题目答案失败，请检查网络连接然后重试");
                        throw new NetworkException("Get answer of task " + taskId + " failed: Please try again later.");
                     }

                     AnswerResponse answerResponse = JSONParsing.parseRequest(answerRes, AnswerResponse.class);
                     if (!this.checkpoint(task)) {
                        return false;
                     }

                     if (answerResponse == null || answerResponse.getCode() != 0) {
                        task.setStatus(Task.Status.ERROR);
                        task.setProcessDescription("获取题目答案失败，请检查网络连接然后重试");
                        throw new NetworkException("Get answer of task " + taskId + " failed: Please try again later.");
                     }

                     String answerString = StringProcesser.decrypt(answerResponse.getData(), answerResponse.getK());
                     logger.trace("Decrypted answer string of task {} : {}", taskId, answerString);
                     if (!this.checkpoint(task)) {
                        return false;
                     }

                     for (int i = 0; i < this.course.getNode(taskId).getQuestion_num(); i++) {
                        Answer answer;
                        try {
                           answer = Answer.getInstanceByJSON(answerString, i);
                        } catch (RuntimeException var23) {
                           logger.warn("Parse answer of task {} question {} failed, skipped for manual completion: {}", taskId, i, var23.getMessage());
                           this.skipTaskForEmptyAnswer(task, taskId, i);
                           return false;
                        }

                        CourseDetail.Node.BaseType questionType = this.course.getQuestionType(taskId, i);
                        List<List<String>> questionAnswers = this.extractAnswers(answer, questionType, taskId, i);
                        if (ungradedTask && questionType == CourseDetail.Node.BaseType.MULTICHOICE && this.hasEmptyAnswerSlot(questionAnswers)) {
                           List<List<String>> contentAnswers = this.extractOptionsFromContent(taskId, i, task.getUser().getOpenId());
                           if (!this.hasEmptyAnswerSlot(contentAnswers)) {
                              questionAnswers = contentAnswers;
                              logger.info("Task {} question {} has no server answer; using options from task content for an ungraded survey.", taskId, i);
                           }
                        }

                        logger.trace("Extracted answers for task {} question {} ({}): {}", taskId, i, questionType, questionAnswers);
                        if (this.requiresSubmittedAnswer(questionType) && this.hasEmptyAnswerSlot(questionAnswers)) {
                           this.skipTaskForEmptyAnswer(task, taskId, i);
                           return false;
                        }

                        answers.add(questionAnswers);
                        ids.add(answer.getId());
                     }

                     if (questionTypes.stream().anyMatch(this::requiresSubmittedAnswer) && answers.stream().noneMatch(this::hasUsableAnswer)) {
                        this.skipTaskForEmptyAnswer(task, taskId, -1);
                        return false;
                     }
                  } else {
                     for (int i = 0; i < this.course.getNode(taskId).getQuestion_num(); i++) {
                        answers.add(new ArrayList<>());
                        ids.add(0L);
                     }
                  }

                  String submitBody = WebUtils.createSubmitBody(ids, answers, taskId, this.courseInstanceId, task.getUser().getOpenId(), questionTypes);
                  logger.trace("Submit body of task {}: {}", taskId, submitBody);
                  boolean submitSuccess = false;

                  while (this.checkpoint(task)) {
                     taskEndTime = System.currentTimeMillis();

                     while (!this.submitTimestamps.isEmpty() && this.submitTimestamps.peek() + 60000L < taskEndTime) {
                        this.submitTimestamps.poll();
                     }

                     if (!this.checkpoint(task)) {
                        return false;
                     }

                     if (this.submitTimestamps.size() >= 5) {
                        long waitMs = Math.max(0L, this.submitTimestamps.peek() + 60000L - taskEndTime);
                        logger.info("Submit too frequently, wait {} ms", waitMs);
                        task.waitForCooldown(waitMs, "提交速度太快了，休息一下", "继续提交");
                        if (!this.checkpoint(task)) {
                           return false;
                        }
                     }

                     Response submit = this.request.submit(submitBody, task.getUser().getOpenId());
                     if (!this.checkpoint(task)) {
                        return false;
                     }

                     this.submitTimestamps.offer(System.currentTimeMillis());
                     if (submit == null) {
                        throw this.submitFailure(task, taskId, null, null, null, "request failed", null);
                     }

                     String submitPreview = this.previewResponse(submit);

                     SubmitResponse submitResponse;
                     try {
                        submitResponse = JSONParsing.parseRequest(submit, SubmitResponse.class);
                     } catch (RuntimeException var21) {
                        throw this.submitFailure(task, taskId, submit, null, submitPreview, "cannot parse response: " + var21.getMessage(), var21);
                     }

                     if (!this.checkpoint(task)) {
                        return false;
                     }

                     if (!submit.isSuccessful()
                        || submitResponse == null
                        || submitResponse.getCode() != 0 && submitResponse.getCode() != 600001 && submitResponse.getCode() != 600002) {
                        throw this.submitFailure(task, taskId, submit, submitResponse, submitPreview, "unexpected HTTP status or business code", null);
                     }

                     if (!this.checkpoint(task)) {
                        return false;
                     }

                     if (submitResponse.getCode() != 600001 && submitResponse.getCode() != 600002) {
                        SubmitResponse.Data submitData = submitResponse.getData();
                        if (submitData == null) {
                           logger.warn("Submit response for task {} has no data object; skipping score check.", taskId);
                           submitSuccess = true;
                        } else {
                           String version = submitData.getVersion();
                           boolean skipped = false;
                           Response taskInfo = this.request.getTaskInfo(this.courseInstanceId, taskId, version, task.getUser().getOpenId());
                           if (!this.checkpoint(task)) {
                              return false;
                           }

                           if (taskInfo == null || !taskInfo.isSuccessful()) {
                              task.setProcessDescription("获取题目信息失败");
                              logger.warn("Get task info " + taskId + " failed, skipped check 0 score.");
                              skipped = true;
                           }

                           TaskInfoResponse taskInfoResponse = null;
                           if (!skipped) {
                              try {
                                 taskInfoResponse = JSONParsing.parseRequest(taskInfo, TaskInfoResponse.class);
                              } catch (RuntimeException var22) {
                                 logger.warn("Failed to parse task info for task {}: {}", taskId, var22.getMessage());
                              }
                           }

                           if (!this.checkpoint(task)) {
                              return false;
                           }

                           if (!this.hasTaskInfoSummary(taskInfoResponse)) {
                              task.setProcessDescription("获取题目信息失败");
                              logger.warn("Get task info " + taskId + " failed, skipped check 0 score.");
                              skipped = true;
                           }

                           if (ungradedTask) {
                              logger.info("Task {} is an ungraded survey (scoreDetail all zero); skip zero-score suspension.", taskId);
                           }

                           if (!skipped && !ungradedTask) {
                              AtomicBoolean counted = new AtomicBoolean(false);
                              taskInfoResponse.getData().getState().getExtendData().getSummary().getAnswerList().forEach((e, a) -> {
                                 if (a.getQuestionType() == 1 || a.getQuestionType() == 3) {
                                    counted.set(true);
                                 }
                              });
                              if (counted.get() && submitData.getState() != null && submitData.getState().getScoreAvg() == 0.0) {
                                 logger.warn("The score of task {} is 0, please check it later.", taskId);
                                 task.setProcessDescription("注意：任务 " + this.course.getNode(taskId).getName() + " 的得分为0，已自动暂停");
                                 task.suspendTask();
                                 TaskManager.getInstance()
                                    .notifyWarning(
                                       task.getTaskId(),
                                       "任务 "
                                          + this.course.getNode(taskId).getName()
                                          + " 目前的得分为0，为防止事件再次发生，Task已自动暂停，您可能需要排查情况。\n可能的原因包括但不限于：\n1. 未知的新题型，程序的提交逻辑有问题。\n2. U校园服务端给定的答案或逻辑有误\n3. 其他未知原因\n\n您现在可以开始排查：\n1. 在U校园中找到这个题目并查看这个题目是否唯一，若只有这个题和其他题目不一样，可以继续恢复运行\n2. 若这个题目类型非唯一，或您已确认这个是不支持的新题型，可以在github issue页面反馈开发者\n\n正在进行的题目id："
                                          + taskId
                                    );
                              }
                           }

                           submitSuccess = true;
                        }
                     } else {
                        logger.info("Submitting too frequently, wait 2 minutes.");
                        task.waitForCooldown(120000L, "提交速度太快了，休息两分钟", "继续提交");
                     }

                     if (submitSuccess) {
                        if (!this.checkpoint(task)) {
                           return false;
                        }

                        Response courseListResp = this.request.getCourseList();
                        if (courseListResp != null && courseListResp.isSuccessful()) {
                           if (!this.checkpoint(task)) {
                              return false;
                           }

                           CourseListResponse courseListResponse = JSONParsing.parseRequest(courseListResp, CourseListResponse.class);
                           if (courseListResponse != null && courseListResponse.isSuccess()) {
                              boolean progressUpdated = false;

                              label200:
                              for (CourseListResponse.Course course : courseListResponse.getValue().getCourseList()) {
                                 for (CourseListResponse.CourseResource courseResource : course.getCourseResourceList()) {
                                    if (courseResource.equals(task.getCurrentCourseResource())) {
                                       TaskManager.getInstance()
                                          .updateTaskProgress(task.getTaskId(), courseResource.getFinishPointNum(), courseResource.getTotalPointNum());
                                       logger.debug("Updated task progress: {}/{}", courseResource.getFinishPointNum(), courseResource.getTotalPointNum());
                                       progressUpdated = true;
                                       break label200;
                                    }
                                 }
                              }

                              if (!progressUpdated) {
                                 logger.warn(
                                    "Did not find matching CourseResource to update progress for task {} (instanceId={}), UI may not refresh.",
                                    task.getTaskId(),
                                    task.getCurrentCourseResource() != null ? task.getCurrentCourseResource().getInstanceId() : "null"
                                 );
                              }

                              return true;
                           }

                           logger.warn("Failed to update course progress because of network issues.");
                           return true;
                        }

                        logger.warn("Failed to update course progress because of network issues.");
                        return true;
                     }
                  }

                  return false;
               }
            }
         } else {
            logger.info("Task {} has not started yet, skipped.", taskId);
            return false;
         }
      }
   }

   private boolean isUngraded(String taskId) {
      CourseDetail.Node node = this.course.getNode(taskId);
      return node != null
         && node.getScoreDetail() != null
         && !node.getScoreDetail().isEmpty()
         && node.getScoreDetail().stream().allMatch(score -> score != null && score == 0);
   }

   private boolean hasEmptyAnswerSlot(List<List<String>> answers) {
      return answers == null || answers.isEmpty() || answers.stream().anyMatch(List::isEmpty);
   }

   private void skipTaskForEmptyAnswer(Task task, String taskId, int index) {
      CourseDetail.Node node = this.course.getNode(taskId);
      String name = node == null ? taskId : node.getName();
      String question = index >= 0 ? "（第 " + (index + 1) + " 题）" : "";
      logger.warn("Task {} {} has no usable answer; skipped for manual completion.", taskId, question);
      task.setProcessDescription("任务 " + name + question + " 的答案为空，已跳过，请手动完成");
      TaskManager.getInstance().notifyWarning(task.getTaskId(), "任务 " + name + question + " 未提供可用答案，已自动跳过。\n请在U校园中手动完成该任务后继续。\n任务ID：" + taskId);
   }

   private List<List<String>> extractOptionsFromContent(String taskId, int index, String openId) {
      try {
         List body;
         try (Response contentResponse = this.request.getTaskContent(this.courseInstanceId, taskId, openId)) {
            if (contentResponse != null && contentResponse.isSuccessful()) {
               String bodyx = contentResponse.peekBody(4000000L).string();
               JsonObject root = JsonParser.parseString(bodyx).getAsJsonObject();
               if (root.has("code") && !root.get("code").isJsonNull() && root.get("code").getAsInt() != 0) {
                  logger.warn("Get content of task {} failed: code={}", taskId, root.get("code"));
                  return Collections.emptyList();
               }

               JsonElement content = root.get("content");
               JsonElement key = root.get("k");
               if (content != null && !content.isJsonNull() && key != null && !key.isJsonNull()) {
                  String plain = StringProcesser.decrypt(content.getAsString(), key.getAsString());
                  JsonArray questions = JsonParser.parseString(plain).getAsJsonArray();
                  if (index >= 0 && index < questions.size()) {
                     JsonObject item = questions.get(index).getAsJsonObject();
                     JsonObject questionContent = this.embeddedObject(item.get("content"));
                     if (questionContent == null) {
                        return Collections.emptyList();
                     }

                     List<List<String>> extracted = new ArrayList<>();
                     this.collectOptions(questionContent, extracted);
                     logger.trace("Extracted {} option slot(s) from content of task {} question {}", extracted.size(), taskId, index);
                     return extracted;
                  }

                  return Collections.emptyList();
               }

               logger.warn("Get content of task {} returned no encrypted content.", taskId);
               return Collections.emptyList();
            }

            body = Collections.emptyList();
         }

         return body;
      } catch (Exception var17) {
         logger.warn("Failed to extract options from content of task {} question {}: {}", taskId, index, var17.getMessage());
         return Collections.emptyList();
      }
   }

   private void collectOptions(JsonObject node, List<List<String>> extracted) {
      if (node != null) {
         JsonElement childrenElement = node.get("children");
         if (childrenElement != null && childrenElement.isJsonArray() && childrenElement.getAsJsonArray().size() > 0) {
            for (JsonElement childElement : childrenElement.getAsJsonArray()) {
               if (childElement != null && childElement.isJsonObject()) {
                  JsonObject child = childElement.getAsJsonObject();
                  String value = this.firstOptionValue(child);
                  if (value == null) {
                     this.collectOptions(child, extracted);
                  } else {
                     extracted.add(new ArrayList<>(List.of(value)));
                  }
               }
            }
         } else {
            String value = this.firstOptionValue(node);
            if (value != null) {
               extracted.add(new ArrayList<>(List.of(value)));
            }
         }
      }
   }

   private String firstOptionValue(JsonObject node) {
      if (node == null) {
         return null;
      } else {
         JsonElement optionsElement = node.get("options");
         if (optionsElement != null && optionsElement.isJsonArray()) {
            for (JsonElement optionElement : optionsElement.getAsJsonArray()) {
               if (optionElement != null && optionElement.isJsonObject()) {
                  JsonObject option = optionElement.getAsJsonObject();
                  String value = this.stringMember(option, "value");
                  if (value == null || value.isBlank()) {
                     value = this.stringMember(option, "name");
                  }

                  if (value != null && !value.isBlank()) {
                     return value.trim();
                  }
               }
            }

            return null;
         } else {
            return null;
         }
      }
   }

   private String stringMember(JsonObject object, String key) {
      JsonElement element = object.get(key);
      if (element != null && !element.isJsonNull() && element.isJsonPrimitive()) {
         try {
            return element.getAsString();
         } catch (RuntimeException var5) {
            return null;
         }
      } else {
         return null;
      }
   }

   private JsonObject embeddedObject(JsonElement element) {
      if (element == null || element.isJsonNull()) {
         return null;
      } else if (element.isJsonObject()) {
         return element.getAsJsonObject();
      } else {
         if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            String value = element.getAsString();
            if (value != null && !value.isBlank()) {
               JsonElement parsed = JsonParser.parseString(value);
               if (parsed.isJsonObject()) {
                  return parsed.getAsJsonObject();
               }
            }
         }

         return null;
      }
   }

   private List<List<String>> extractAnswers(Answer answer, CourseDetail.Node.BaseType questionType, String taskId, int index) {
      if (questionType == CourseDetail.Node.BaseType.VIDEO_POPUP) {
         List<String> merged = new ArrayList<>();
         if (answer.getQuestionAnswers() != null) {
            for (Answer.Answers child : answer.getQuestionAnswers().getChildren()) {
               if (child != null) {
                  merged.addAll(this.nonBlankValues(child.getAnswer()));
               }
            }
         }

         if (merged.isEmpty() && answer.getQuestionAnalysis() != null) {
            for (Answer.ChildAnalysis childx : answer.getQuestionAnalysis().getChildren()) {
               if (childx != null) {
                  this.addAnswerValue(merged, childx.getAnalysis());
               }
            }

            if (merged.isEmpty()) {
               this.addAnswerValue(merged, answer.getQuestionAnalysis().getAnalysis());
            }
         }

         List<List<String>> extracted = new ArrayList<>();
         if (!merged.isEmpty()) {
            extracted.add(merged);
         } else {
            logger.warn("Answer for task {} question {} has no video-popup content.", taskId, index);
         }

         return extracted;
      } else {
         List<List<String>> directAnswers = new ArrayList<>();
         if (answer.getQuestionAnswers() != null) {
            for (Answer.Answers childxx : answer.getQuestionAnswers().getChildren()) {
               if (childxx != null) {
                  directAnswers.add(this.nonBlankValues(childxx.getAnswer()));
               }
            }
         }

         List<List<String>> analyses = new ArrayList<>();
         String singleAnalysis = null;
         if (answer.getQuestionAnalysis() != null) {
            for (Answer.ChildAnalysis childxxx : answer.getQuestionAnalysis().getChildren()) {
               if (childxxx != null) {
                  List<String> values = new ArrayList<>();
                  this.addAnswerValue(values, childxxx.getAnalysis());
                  analyses.add(values);
               }
            }

            singleAnalysis = answer.getQuestionAnalysis().getAnalysis();
         }

         boolean preferAnalysis = questionType == CourseDetail.Node.BaseType.SHORT_ANSWER || questionType == CourseDetail.Node.BaseType.WRITING;
         List<List<String>> primary = preferAnalysis ? analyses : directAnswers;
         List<List<String>> secondary = preferAnalysis ? directAnswers : analyses;
         int groupCount = Math.max(primary.size(), secondary.size());
         List<List<String>> extracted = new ArrayList<>(groupCount);
         boolean usedFallback = false;

         for (int part = 0; part < groupCount; part++) {
            List<String> values = part < primary.size() ? new ArrayList<>(primary.get(part)) : new ArrayList<>();
            if (values.isEmpty() && part < secondary.size()) {
               values.addAll(secondary.get(part));
               if (!values.isEmpty()) {
                  usedFallback = true;
               }
            }

            extracted.add(values);
         }

         if (extracted.isEmpty()) {
            List<String> values = new ArrayList<>();
            this.addAnswerValue(values, singleAnalysis);
            if (!values.isEmpty()) {
               extracted.add(values);
            }
         } else if (extracted.size() == 1 && extracted.getFirst().isEmpty()) {
            List<String> values = new ArrayList<>();
            this.addAnswerValue(values, singleAnalysis);
            if (!values.isEmpty()) {
               extracted.set(0, values);
               usedFallback = true;
            }
         }

         if (usedFallback) {
            logger.warn("Answer for task {} question {} has empty answer content; using analysis fallback.", taskId, index);
         }

         return extracted;
      }
   }

   private List<String> nonBlankValues(List<String> source) {
      List<String> values = new ArrayList<>();

      for (String value : source) {
         this.addAnswerValue(values, value);
      }

      return values;
   }

   private void addAnswerValue(List<String> values, String value) {
      if (value != null && !value.isBlank()) {
         values.add(value.trim());
      }
   }

   private boolean requiresSubmittedAnswer(CourseDetail.Node.BaseType questionType) {
      return switch (questionType) {
         case MATERIAL_BANKED_CLOZE, SINGLE_CHOICE, MULTICHOICE, SEQUENCE, BASIC_SCOOP_CONTENT, BASIC_SCOOP_CONTENT_DROPDOWN, TRANSLATION, SHORT_ANSWER, WRITING, VIDEO_POPUP -> true;
         default -> false;
      };
   }

   private boolean hasUsableAnswer(List<List<String>> answers) {
      return answers.stream().anyMatch(values -> !values.isEmpty());
   }

   private String previewResponse(Response response) {
      if (response == null) {
         return "<no response>";
      } else {
         try {
            return response.peekBody(8192L).string();
         } catch (Exception var3) {
            return "<unavailable: " + var3.getMessage() + ">";
         }
      }
   }

   private NetworkException submitFailure(
      Task task, String taskId, Response response, SubmitResponse submitResponse, String responseBody, String reason, Throwable cause
   ) {
      String httpStatus = response == null ? "no response" : "HTTP " + response.code();
      String businessCode = submitResponse == null ? "unavailable" : String.valueOf(submitResponse.getCode());
      String serverMessage = submitResponse == null ? null : submitResponse.getMessage();
      String detail = reason
         + " ("
         + httpStatus
         + ", code="
         + businessCode
         + (serverMessage != null && !serverMessage.isBlank() ? ", message=" + serverMessage : "")
         + ", body="
         + this.abbreviate(responseBody, 800)
         + ")";
      logger.error("Submit answer of task {} failed: {}", taskId, detail);
      task.setStatus(Task.Status.ERROR);
      task.setProcessDescription("提交答案失败：" + reason + "（" + httpStatus + "，code=" + businessCode + "）");
      return cause == null
         ? new NetworkException("Submit answer of task " + taskId + " failed: " + detail)
         : new NetworkException("Submit answer of task " + taskId + " failed: " + detail, cause);
   }

   private String abbreviate(String value, int maxLength) {
      if (value == null) {
         return "<null>";
      } else {
         return value.length() <= maxLength ? value : value.substring(0, maxLength) + "...";
      }
   }

   private boolean checkpoint(Task task) {
      if (task.isStopRequested()) {
         return false;
      } else {
         if (task.getStatus().equals(Task.Status.PAUSED)) {
            task.suspendTask();
         }

         return true;
      }
   }

   private boolean hasTaskInfoSummary(TaskInfoResponse response) {
      return response != null
         && response.getCode() == 0
         && response.getData() != null
         && response.getData().getState() != null
         && response.getData().getState().getExtendData() != null
         && response.getData().getState().getExtendData().getSummary() != null
         && response.getData().getState().getExtendData().getSummary().getAnswerList() != null;
   }
}
