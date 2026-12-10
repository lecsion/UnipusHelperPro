package org.unipus.web.response;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

public class SubmitResponse extends Response {
   private int code;
   @Nullable
   private String message;
   @Nullable
   private String msg;
   @Nullable
   private SubmitResponse.Data data;

   public int getCode() {
      return this.code;
   }

   public String getMessage() {
      return this.message != null ? this.message : this.msg;
   }

   @Nullable
   public SubmitResponse.Data getData() {
      return this.data;
   }

   public static class Data {
      @SerializedName("course_id")
      private String courseId;
      @SerializedName("group_id")
      private String groupId;
      @SerializedName("user_id")
      private Long userId;
      private Long strategyId;
      private String version;
      @SerializedName("record_grade")
      private SubmitResponse.RecordGrade recordGrade;
      private SubmitResponse.State state;
      private SubmitResponse.Strategy strategy;

      public String getCourseId() {
         return this.courseId;
      }

      public String getGroupId() {
         return this.groupId;
      }

      public Long getUserId() {
         return this.userId;
      }

      public Long getStrategyId() {
         return this.strategyId;
      }

      public String getVersion() {
         return this.version;
      }

      public SubmitResponse.RecordGrade getRecordGrade() {
         return this.recordGrade;
      }

      public SubmitResponse.State getState() {
         return this.state;
      }

      public SubmitResponse.Strategy getStrategy() {
         return this.strategy;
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

   @JsonAdapter(SubmitResponse.StateDeserializer.class)
   public static class State {
      private boolean expired;
      private long lastSubmit;
      @SerializedName("not_start")
      private boolean notStart;
      @SerializedName("real_score_pct")
      private double realScorePct;
      private List<Integer> score;
      @SerializedName("score_avg")
      private double scoreAvg;
      @SerializedName("score_pct")
      private double scorePct;
      private int state;

      public boolean isExpired() {
         return this.expired;
      }

      public long getLastSubmit() {
         return this.lastSubmit;
      }

      public boolean isNotStart() {
         return this.notStart;
      }

      public double getRealScorePct() {
         return this.realScorePct;
      }

      public List<Integer> getScore() {
         return this.score;
      }

      public double getScoreAvg() {
         return this.scoreAvg;
      }

      public double getScorePct() {
         return this.scorePct;
      }

      public int getState() {
         return this.state;
      }
   }

   public static class StateDeserializer implements JsonDeserializer<SubmitResponse.State> {
      public SubmitResponse.State deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
         JsonObject jsonObject = json.getAsJsonObject();
         SubmitResponse.State state = new SubmitResponse.State();
         if (jsonObject.has("expired")) {
            state.expired = !jsonObject.get("expired").isJsonNull() && jsonObject.get("expired").getAsBoolean();
         }

         if (jsonObject.has("lastSubmit")) {
            state.lastSubmit = jsonObject.get("lastSubmit").isJsonNull() ? 0L : jsonObject.get("lastSubmit").getAsLong();
         }

         if (jsonObject.has("not_start")) {
            state.notStart = !jsonObject.get("not_start").isJsonNull() && jsonObject.get("not_start").getAsBoolean();
         }

         if (jsonObject.has("real_score_pct")) {
            state.realScorePct = jsonObject.get("real_score_pct").getAsDouble();
         }

         if (jsonObject.has("score_avg")) {
            state.scoreAvg = jsonObject.get("score_avg").isJsonNull() ? 0.0 : jsonObject.get("score_avg").getAsDouble();
         }

         if (jsonObject.has("score_pct")) {
            state.scorePct = jsonObject.get("score_pct").isJsonNull() ? 0.0 : jsonObject.get("score_pct").getAsDouble();
         }

         if (jsonObject.has("state")) {
            state.state = jsonObject.get("state").isJsonNull() ? 0 : jsonObject.get("state").getAsInt();
         }

         JsonElement scoreElement = jsonObject.get("score");
         if (scoreElement != null && !scoreElement.isJsonNull()) {
            if (scoreElement.isJsonArray()) {
               state.score = context.deserialize(scoreElement, (new TypeToken<List<Integer>>() {
                  {
                     Objects.requireNonNull(StateDeserializer.this);
                  }
               }).getType());
            } else if (scoreElement.isJsonPrimitive()) {
               state.score = List.of(scoreElement.getAsInt());
            }
         }

         return state;
      }
   }

   @JsonAdapter(SubmitResponse.StrategyDeserializer.class)
   public static class Strategy {
      @Nullable
      private Long endTime;
      @SerializedName("record_every_submit")
      private boolean recordEverySubmit;
      @SerializedName("record_max_submit")
      private boolean recordMaxSubmit;
      private boolean required;
      @Nullable
      private Long startTime;
      @SerializedName("task_mini_score_pct")
      private double taskMiniScorePct;

      @Nullable
      public Long getEndTime() {
         return this.endTime;
      }

      public boolean isRecordEverySubmit() {
         return this.recordEverySubmit;
      }

      public boolean isRecordMaxSubmit() {
         return this.recordMaxSubmit;
      }

      public boolean isRequired() {
         return this.required;
      }

      @Nullable
      public Long getStartTime() {
         return this.startTime;
      }

      public double getTaskMiniScorePct() {
         return this.taskMiniScorePct;
      }
   }

   public static class StrategyDeserializer implements JsonDeserializer<SubmitResponse.Strategy> {
      public SubmitResponse.Strategy deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
         JsonObject obj = json.getAsJsonObject();
         SubmitResponse.Strategy s = new SubmitResponse.Strategy();
         s.endTime = parseMaybeEmptyLong(obj.get("endTime"));
         s.startTime = parseMaybeEmptyLong(obj.get("startTime"));
         JsonElement recEvery = obj.get("record_every_submit");
         s.recordEverySubmit = recEvery != null && !recEvery.isJsonNull() && recEvery.getAsBoolean();
         JsonElement recMax = obj.get("record_max_submit");
         s.recordMaxSubmit = recMax != null && !recMax.isJsonNull() && recMax.getAsBoolean();
         JsonElement requiredEl = obj.get("required");
         s.required = requiredEl != null && !requiredEl.isJsonNull() && requiredEl.getAsBoolean();
         JsonElement miniPct = obj.get("task_mini_score_pct");
         s.taskMiniScorePct = miniPct != null && !miniPct.isJsonNull() ? miniPct.getAsDouble() : 0.0;
         return s;
      }

      private static Long parseMaybeEmptyLong(@Nullable JsonElement el) {
         if (el != null && !el.isJsonNull()) {
            if (el.isJsonPrimitive()) {
               JsonPrimitive p = el.getAsJsonPrimitive();
               if (p.isNumber()) {
                  return p.getAsLong();
               }

               if (p.isString()) {
                  String s = p.getAsString();
                  if (s != null && !s.isEmpty()) {
                     try {
                        return Long.parseLong(s);
                     } catch (NumberFormatException var4) {
                        return null;
                     }
                  }

                  return null;
               }
            }

            return null;
         } else {
            return null;
         }
      }
   }
}
