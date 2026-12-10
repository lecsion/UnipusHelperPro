package org.unipus.web.response;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;

public class TaskInfoResponse extends Response {
   private int code;
   private boolean success;
   private String msg;
   private TaskInfoResponse.Data data;

   public int getCode() {
      return this.code;
   }

   public boolean isSuccess() {
      return this.success;
   }

   public String getMsg() {
      return this.msg;
   }

   public TaskInfoResponse.Data getData() {
      return this.data;
   }

   public static class AnswerInfo {
      private boolean done;
      private int questionType;
      private String question_type;
      private boolean right;
      private String rule;
      private String signature;
      private TaskInfoResponse.StudentAnswer student_answer;
      private TaskInfoResponse.Versions versions;

      public boolean isDone() {
         return this.done;
      }

      public int getQuestionType() {
         return this.questionType;
      }

      public String getQuestion_type() {
         return this.question_type;
      }

      public boolean isRight() {
         return this.right;
      }

      public String getRule() {
         return this.rule;
      }

      public String getSignature() {
         return this.signature;
      }

      public TaskInfoResponse.StudentAnswer getStudent_answer() {
         return this.student_answer;
      }

      public TaskInfoResponse.Versions getVersions() {
         return this.versions;
      }
   }

   public static class Data {
      private String course;
      private String module;
      private String base;
      private String commit;
      private TaskInfoResponse.State state;

      public String getCourse() {
         return this.course;
      }

      public String getModule() {
         return this.module;
      }

      public String getBase() {
         return this.base;
      }

      public String getCommit() {
         return this.commit;
      }

      public TaskInfoResponse.State getState() {
         return this.state;
      }
   }

   public static class ExtendData {
      @SerializedName("__SUBMIT_INFO__")
      private TaskInfoResponse.SubmitInfo submitInfo;
      @SerializedName("__SUMMARY__")
      private TaskInfoResponse.Summary summary;

      public TaskInfoResponse.SubmitInfo getSubmitInfo() {
         return this.submitInfo;
      }

      public TaskInfoResponse.Summary getSummary() {
         return this.summary;
      }
   }

   public static class RecordGrade {
      private double scorePct;
      private long ts;

      public double getScorePct() {
         return this.scorePct;
      }

      public long getTs() {
         return this.ts;
      }
   }

   public static class State {
      @SerializedName("__EXTEND_DATA__")
      private TaskInfoResponse.ExtendData extendData;
      private Object correlationData;
      private String quesData;
      private String version;

      public TaskInfoResponse.ExtendData getExtendData() {
         return this.extendData;
      }

      public Object getCorrelationData() {
         return this.correlationData;
      }

      public String getQuesData() {
         return this.quesData;
      }

      public String getVersion() {
         return this.version;
      }
   }

   public static class Strategy {
      private long endTime;
      private boolean record_every_submit;
      private boolean record_max_submit;
      private boolean required;
      private long startTime;
      private float task_mini_score_pct;

      public long getEndTime() {
         return this.endTime;
      }

      public boolean isRecord_every_submit() {
         return this.record_every_submit;
      }

      public boolean isRecord_max_submit() {
         return this.record_max_submit;
      }

      public boolean isRequired() {
         return this.required;
      }

      public long getStartTime() {
         return this.startTime;
      }

      public float getTask_mini_score_pct() {
         return this.task_mini_score_pct;
      }
   }

   public static class StudentAnswer {
   }

   public static class SubmitInfo {
      private String course_id;
      private String group_id;
      private TaskInfoResponse.RecordGrade record_grade;
      private TaskInfoResponse.SubmitState state;
      private TaskInfoResponse.Strategy strategy;
      private int strategyId;
      private int user_id;
      private String version;

      public String getCourse_id() {
         return this.course_id;
      }

      public String getGroup_id() {
         return this.group_id;
      }

      public TaskInfoResponse.RecordGrade getRecord_grade() {
         return this.record_grade;
      }

      public TaskInfoResponse.SubmitState getState() {
         return this.state;
      }

      public TaskInfoResponse.Strategy getStrategy() {
         return this.strategy;
      }

      public int getStrategyId() {
         return this.strategyId;
      }

      public int getUser_id() {
         return this.user_id;
      }

      public String getVersion() {
         return this.version;
      }
   }

   public static class SubmitState {
      private boolean expired;
      private long lastSubmit;
      private boolean not_start;
      private int real_score_pct;
      private List<Integer> score;
      private int score_avg;
      private int score_pct;
      private int state;

      public boolean isExpired() {
         return this.expired;
      }

      public long getLastSubmit() {
         return this.lastSubmit;
      }

      public boolean isNot_start() {
         return this.not_start;
      }

      public int getReal_score_pct() {
         return this.real_score_pct;
      }

      public List<Integer> getScore() {
         return this.score;
      }

      public int getScore_avg() {
         return this.score_avg;
      }

      public int getScore_pct() {
         return this.score_pct;
      }

      public int getState() {
         return this.state;
      }
   }

   public static class Summary {
      private Map<String, TaskInfoResponse.AnswerInfo> answerList;

      public Map<String, TaskInfoResponse.AnswerInfo> getAnswerList() {
         return this.answerList;
      }
   }

   public static class Versions {
      private int answer;
      private int content;
      private int course;
      private int group;
      private int template;

      public int getAnswer() {
         return this.answer;
      }

      public int getContent() {
         return this.content;
      }

      public int getCourse() {
         return this.course;
      }

      public int getGroup() {
         return this.group;
      }

      public int getTemplate() {
         return this.template;
      }
   }
}
