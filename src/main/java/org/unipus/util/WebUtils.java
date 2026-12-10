package org.unipus.util;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.crypto.SecretKey;
import org.jetbrains.annotations.NotNull;
import org.unipus.unipus.CourseDetail;

public class WebUtils {
   public static final Gson GSON = new Gson();
   private static final String SECRET = "a824b379f126b8b7aa5e33dee83fb0a05aa7462c";

   public static String generateAuthToken(String openId) {
      long expMillis = System.currentTimeMillis() + 31536000000L;
      Map<String, Object> claims = new HashMap<>();
      claims.put("open_id", openId == null ? "" : openId);
      claims.put("name", "");
      claims.put("email", "");
      claims.put("administrator", false);
      claims.put("exp", expMillis);
      claims.put("iss", "c4f772063dcfa98e9c50");
      claims.put("aud", "edx.unipus.cn");
      SecretKey key = Keys.hmacShaKeyFor("a824b379f126b8b7aa5e33dee83fb0a05aa7462c".getBytes(StandardCharsets.UTF_8));
      return Jwts.builder().setHeaderParam("typ", "JWT").setClaims(claims).signWith(key, SignatureAlgorithm.HS256).compact();
   }

   public static String createSubmitBody(
      long instanceId, List<List<String>> answers, String groupId, String courseId, String openId, @NotNull CourseDetail.Node.BaseType questionType
   ) {
      if (CourseDetail.INVALID_TYPES.contains(questionType)) {
         throw new IllegalArgumentException("Unsupported question type recieved : " + questionType);
      } else if (CourseDetail.PRESET_MODES.contains(questionType)) {
         return "{\n  \"quesDatas\": [],\n  \"groupId\": \""
            + groupId
            + "\",\n  \"isCompleted\": [],\n  \"thirdPartyJudges\": \"[]\",\n  \"submitType\": 2,\n  \"hideLoading\": true,\n  \"associationGroupId\": \"\",\n  \"courseId\": \""
            + courseId
            + "\",\n  \"openId\": \""
            + openId
            + "\",\n  \"version\": \"default\"\n}";
      } else {
         boolean videoPopup = questionType == CourseDetail.Node.BaseType.VIDEO_POPUP;
         JsonObject body = new JsonObject();
         JsonArray quesDatas = new JsonArray();
         JsonArray isCompleted = new JsonArray();
         JsonArray thirdPartyJudges = new JsonArray();
         JsonObject quesData = new JsonObject();
         JsonObject answer = new JsonObject();
         answer.add("value", new JsonArray());
         JsonArray children = new JsonArray();

         for (List<String> answerValues : answers) {
            List<String> sanitized = sanitizeAnswerValues(answerValues);
            JsonObject child = new JsonObject();
            JsonArray arr = new JsonArray();
            sanitized.forEach(arr::add);
            child.add("value", arr);
            child.addProperty("isDone", true);
            children.add(child);
            JsonObject thirdPartyJudge = new JsonObject();
            JsonObject payload = new JsonObject();
            JsonArray payloads = new JsonArray();
            JsonObject recordDetail = new JsonObject();
            recordDetail.addProperty("score", 100.0);
            recordDetail.addProperty("comment", "");
            payload.add("recordDetail", recordDetail);
            payloads.add(payload);
            thirdPartyJudge.addProperty("value", String.join(",", sanitized));
            thirdPartyJudge.addProperty("question_type", videoPopup ? "video-popup" : "basic");
            if (videoPopup) {
               thirdPartyJudge.addProperty("reply_type", "multichoice");
               JsonObject versions = new JsonObject();
               versions.addProperty("course", 0);
               versions.addProperty("group", 1);
               versions.addProperty("template", 1);
               versions.addProperty("answer", 0);
               versions.addProperty("content", 0);
               thirdPartyJudge.add("versions", versions);
            }

            thirdPartyJudge.add("payloads", payloads);
            isCompleted.add(true);
            thirdPartyJudges.add(thirdPartyJudge);
         }

         answer.add("children", children);
         JsonObject progress = new JsonObject();
         if (videoPopup) {
            progress.addProperty("0", true);
         }

         answer.add("progress", progress);
         JsonObject record = new JsonObject();
         record.addProperty("url", "");
         answer.add("record", record);
         quesData.addProperty("instanceId", String.valueOf(instanceId));
         quesData.addProperty("answer", GSON.toJson((JsonElement)answer));
         quesData.addProperty("context", "{\"state\":\"submitted\"}");
         quesData.addProperty("contextVersion", videoPopup ? 1 : 0);
         quesData.addProperty("answerVersion", videoPopup ? 1 : 0);
         quesDatas.add(quesData);
         body.add("quesDatas", quesDatas);
         body.addProperty("groupId", groupId);
         body.add("isCompleted", isCompleted);
         body.addProperty("thirdPartyJudges", GSON.toJson((JsonElement)thirdPartyJudges));
         int submitType = questionType != CourseDetail.Node.BaseType.VIDEO_POPUP && CourseDetail.STUDY_MODES.contains(questionType) ? 2 : 1;
         body.addProperty("submitType", submitType);
         body.addProperty("hideLoading", false);
         body.addProperty("associationGroupId", "");
         body.addProperty("courseId", courseId);
         body.addProperty("openId", openId);
         body.addProperty("version", "default");
         return GSON.toJson((JsonElement)body);
      }
   }

   public static String createSubmitBody(
      List<Long> instanceId,
      List<List<List<String>>> answers,
      String groupId,
      String courseId,
      String openId,
      @NotNull List<CourseDetail.Node.BaseType> questionTypes
   ) {
      if (instanceId.size() == answers.size() && answers.size() == questionTypes.size()) {
         int n = instanceId.size();
         if (n == 1) {
            return createSubmitBody(instanceId.getFirst(), answers.getFirst(), groupId, courseId, openId, questionTypes.getFirst());
         } else {
            List<List<List<String>>> safeAnswers = new ArrayList<>(n);
            if (answers == null) {
               for (int i = 0; i < n; i++) {
                  safeAnswers.add(Collections.emptyList());
               }
            } else {
               for (int i = 0; i < n; i++) {
                  safeAnswers.add(answers.get(i) != null ? answers.get(i) : Collections.emptyList());
               }
            }

            List<CourseDetail.Node.BaseType> safeTypes = new ArrayList<>(n);

            for (int i = 0; i < n; i++) {
               CourseDetail.Node.BaseType t = questionTypes.get(i) != null ? questionTypes.get(i) : questionTypes.getFirst();
               safeTypes.add(t);
            }

            int totalBlanks = 0;
            int[] perQuestionBlanks = new int[n];

            for (int i = 0; i < n; i++) {
               int k = safeAnswers.get(i).size();
               perQuestionBlanks[i] = k;
               totalBlanks += k;
            }

            long nowMs = System.currentTimeMillis();
            long nowSec = nowMs / 1000L;
            Map<String, Object> submitInfo = buildSubmitInfoFullScore(groupId, totalBlanks, nowMs, nowSec);
            List<Map<String, Object>> quesDatas = new ArrayList<>(n);
            List<Boolean> isCompleted = new ArrayList<>(totalBlanks);
            List<Map<String, Object>> judges = new ArrayList<>(totalBlanks);
            Map<String, Object> sharedCourseAnswerMap = new LinkedHashMap<>();

            for (int j = 0; j < n; j++) {
               String qid = String.valueOf(instanceId.get(j));
               sharedCourseAnswerMap.put(qid, buildCourseAnswerBlock(groupId, qid, perQuestionBlanks[j], submitInfo));
            }

            for (int i = 0; i < n; i++) {
               String qid = String.valueOf(instanceId.get(i));
               List<List<String>> ans = safeAnswers.get(i);
               List<List<String>> sanitizedAnswers = sanitizeAnswerGroups(ans);
               CourseDetail.Node.BaseType qType = safeTypes.get(i);
               String answerStr = buildInnerAnswerString(sanitizedAnswers, true);
               String contextStr = GSON.toJson(Collections.singletonMap("state", "submitted"));

               for (List<String> v : sanitizedAnswers) {
                  isCompleted.add(true);
                  Map<String, Object> judge = new LinkedHashMap<>();
                  judge.put("value", String.join(",", v));
                  judge.put("question_type", mapQuestionType(qType));
                  judge.put("reply_type", mapReplyType(qType));
                  Map<String, Object> versions = new LinkedHashMap<>();
                  versions.put("course", 0);
                  versions.put("group", 1);
                  versions.put("template", 1);
                  versions.put("answer", 0);
                  versions.put("content", 0);
                  judge.put("versions", versions);
                  judge.put("payloads", Collections.emptyList());
                  judges.add(judge);
               }

               Map<String, Object> oneQ = new LinkedHashMap<>();
               oneQ.put("courseAnswer", buildCourseAnswerBlock(groupId, qid, sanitizedAnswers.size(), submitInfo));
               oneQ.put("courseAnswerMap", sharedCourseAnswerMap);
               oneQ.put("instanceId", qid);
               oneQ.put("answer", answerStr);
               oneQ.put("context", contextStr);
               oneQ.put("contextVersion", 1);
               oneQ.put("answerVersion", 0);
               quesDatas.add(oneQ);
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("quesDatas", quesDatas);
            body.put("groupId", groupId);
            body.put("isCompleted", isCompleted);
            body.put("thirdPartyJudges", GSON.toJson(judges));
            int submitType = 2;

            for (CourseDetail.Node.BaseType questionType : questionTypes) {
               if (questionType == CourseDetail.Node.BaseType.VIDEO_POPUP || !CourseDetail.STUDY_MODES.contains(questionType)) {
                  submitType = 1;
                  break;
               }
            }

            body.put("submitType", submitType);
            body.put("hideLoading", false);
            body.put("associationGroupId", "");
            body.put("courseId", courseId);
            body.put("openId", openId);
            body.put("version", "default");
            return GSON.toJson(body);
         }
      } else {
         throw new IllegalArgumentException(
            "The size of instanceId, answers and questionTypes must be equal when answers is provided. Got sizes: instanceId="
               + instanceId.size()
               + ", answers="
               + answers.size()
               + ", questionTypes="
               + questionTypes.size()
         );
      }
   }

   private static Map<String, Object> buildCourseAnswerBlock(String groupId, String quesId, int blanks, Map<String, Object> submitInfo) {
      List<Boolean> boolTrue = repeatBoolean(true, blanks);
      List<Integer> ones = repeatInt(1, blanks);
      Map<String, Object> ca = new LinkedHashMap<>();
      ca.put("isStudy", false);
      ca.put("groupId", groupId);
      ca.put("quesId", quesId);
      ca.put("isRight", boolTrue);
      ca.put("isDone", repeatBoolean(true, blanks));
      ca.put("subPct", ones);
      ca.put("counted", repeatBoolean(true, blanks));
      ca.put("isObjective", repeatBoolean(true, blanks));
      ca.put("firstSubmit", false);
      ca.put("submitInfo", submitInfo);
      return ca;
   }

   private static Map<String, Object> buildSubmitInfoFullScore(String groupId, int totalBlanks, long nowMs, long nowSec) {
      Map<String, Object> recordGrade = new LinkedHashMap<>();
      recordGrade.put("scorePct", 1.0);
      recordGrade.put("ts", nowMs);
      Map<String, Object> state = new LinkedHashMap<>();
      state.put("expired", false);
      state.put("lastSubmit", nowSec);
      state.put("not_start", false);
      state.put("real_score_pct", "1.0");
      state.put("score", repeatInt(1, totalBlanks));
      state.put("score_avg", "100");
      state.put("score_pct", "1.0");
      state.put("state", 0);
      Map<String, Object> strategy = new LinkedHashMap<>();
      strategy.put("endTime", nowSec + 2592000L);
      strategy.put("record_every_submit", false);
      strategy.put("record_max_submit", false);
      strategy.put("required", true);
      strategy.put("startTime", nowSec);
      strategy.put("task_mini_score_pct", 0);
      Map<String, Object> submitInfo = new LinkedHashMap<>();
      submitInfo.put("group_id", groupId);
      submitInfo.put("strategyId", 0);
      submitInfo.put("record_grade", recordGrade);
      submitInfo.put("state", state);
      submitInfo.put("strategy", strategy);
      submitInfo.put("version", String.valueOf(nowSec));
      submitInfo.put("pass", true);
      return submitInfo;
   }

   private static List<String> sanitizeAnswerValues(List<String> answerValues) {
      List<String> sanitized = new ArrayList<>(answerValues == null ? 0 : answerValues.size());
      if (answerValues == null) {
         return sanitized;
      } else {
         for (String value : answerValues) {
            sanitized.add(StringProcesser.processIlligalCharacter(StringProcesser.toPlainText(value)));
         }

         return sanitized;
      }
   }

   private static List<List<String>> sanitizeAnswerGroups(List<List<String>> answerGroups) {
      List<List<String>> sanitized = new ArrayList<>(answerGroups == null ? 0 : answerGroups.size());
      if (answerGroups == null) {
         return sanitized;
      } else {
         for (List<String> answerValues : answerGroups) {
            sanitized.add(sanitizeAnswerValues(answerValues));
         }

         return sanitized;
      }
   }

   private static String buildInnerAnswerString(List<List<String>> ans, boolean fullRight) {
      List<Map<String, Object>> children = new ArrayList<>(ans.size());

      for (List<String> v : ans) {
         Map<String, Object> child = new LinkedHashMap<>();
         child.put("value", v);
         child.put("isDone", true);
         child.put("isRight", fullRight ? Boolean.TRUE : null);
         child.put("replyCategory", "objective");
         children.add(child);
      }

      Map<String, Object> answerObj = new LinkedHashMap<>();
      answerObj.put("value", Collections.emptyList());
      answerObj.put("children", children);
      answerObj.put("progress", new LinkedHashMap());
      answerObj.put("record", Collections.singletonMap("url", ""));
      return GSON.toJson(answerObj);
   }

   private static List<Boolean> repeatBoolean(boolean v, int n) {
      List<Boolean> r = new ArrayList<>(n);

      for (int i = 0; i < n; i++) {
         r.add(v);
      }

      return r;
   }

   private static List<Integer> repeatInt(int v, int n) {
      List<Integer> r = new ArrayList<>(n);

      for (int i = 0; i < n; i++) {
         r.add(v);
      }

      return r;
   }

   private static String mapQuestionType(CourseDetail.Node.BaseType type) {
      String name = type.name().toLowerCase(Locale.ROOT);
      return !name.contains("banked") && !name.contains("cloze") ? name.replace('_', '-') : "material-banked-cloze";
   }

   private static String mapReplyType(CourseDetail.Node.BaseType type) {
      String name = type.name().toLowerCase(Locale.ROOT);
      return !name.contains("banked") && !name.contains("cloze") ? "objective" : "bankedcloze";
   }
}
