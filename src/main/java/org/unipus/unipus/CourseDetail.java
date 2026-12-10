package org.unipus.unipus;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.unipus.exceptions.CourseInstanceInitException;
import org.unipus.exceptions.UnknownQuestionTypeException;
import org.unipus.util.JSONParsing;

public class CourseDetail {
   public static final List<CourseDetail.Node.BaseType> INVALID_TYPES = List.of(
      CourseDetail.Node.BaseType.DISCUSSION,
      CourseDetail.Node.BaseType.MULTI_FILE_UPLOAD,
      CourseDetail.Node.BaseType.EXIT_TICKET,
      CourseDetail.Node.BaseType.UNKNOWN
   );
   public static final List<CourseDetail.Node.BaseType> STUDY_MODES = List.of(
      CourseDetail.Node.BaseType.RICH_TEXT_READ,
      CourseDetail.Node.BaseType.TEXT_LEARN,
      CourseDetail.Node.BaseType.VIDEO_POPUP,
      CourseDetail.Node.BaseType.VOCABULARY,
      CourseDetail.Node.BaseType.DISCUSSION,
      CourseDetail.Node.BaseType.INPUT,
      CourseDetail.Node.BaseType.VIDEO_POINT_READ
   );
   public static final List<CourseDetail.Node.BaseType> PRESET_MODES = List.of(
      CourseDetail.Node.BaseType.RICH_TEXT_READ,
      CourseDetail.Node.BaseType.TEXT_LEARN,
      CourseDetail.Node.BaseType.VOCABULARY,
      CourseDetail.Node.BaseType.INPUT,
      CourseDetail.Node.BaseType.VIDEO_POINT_READ
   );
   private static final Logger LOGGER = LogManager.getLogger(CourseDetail.class);
   private List<CourseDetail.Node> units;
   private Map<String, CourseDetail.Node> nodeIndex;
   private String name;
   private String type;
   private Map<String, Long> taskStartTimes = new HashMap<>();
   private Map<String, Long> taskEndTimes = new HashMap<>();

   private CourseDetail() {
   }

   public static CourseDetail valueOf(String courseJSON) throws CourseInstanceInitException {
      try {
         CourseDetail courseDetail = new CourseDetail();
         Gson gson = new Gson();
         JsonElement root = JsonParser.parseString(courseJSON);
         courseDetail.name = root.getAsJsonObject().get("name").getAsString();
         courseDetail.name = JSONParsing.safeGetString(root.getAsJsonObject(), "name", new CourseInstanceInitException("Course name not found in JSON"));
         courseDetail.type = JSONParsing.safeGetString(root.getAsJsonObject(), "type", "unknown");
         List<CourseDetail.Node> units = new ArrayList<>();
         courseDetail.units = units;
         courseDetail.nodeIndex = new HashMap<>();

         for (JsonElement element : root.getAsJsonObject().get("units").getAsJsonArray()) {
            CourseDetail.Node node = new CourseDetail.Node();
            units.add(node);
            traverse(node, element, gson, courseDetail.nodeIndex);
         }

         return courseDetail;
      } catch (Throwable var8) {
         LOGGER.error("Error while parsing CourseDetail JSON", var8);
         throw new CourseInstanceInitException("Failed to parse CourseDetail JSON", var8);
      }
   }

   private static void traverse(CourseDetail.Node node, JsonElement element, Gson gson, Map<String, CourseDetail.Node> nodeIndex) {
      JsonObject jsonObject = element.getAsJsonObject();
      node.id = JSONParsing.safeGetString(
         jsonObject,
         "id",
         (Supplier<String>) () -> JSONParsing.safeGetString(
            jsonObject, "url", new CourseInstanceInitException("Course id not found in JSON")
         )
      );
      node.role = CourseDetail.Node.Role.fromString(
         JSONParsing.safeGetString(jsonObject, "role", new CourseInstanceInitException("Course role not found in JSON"))
      );
      node.caption = JSONParsing.safeGetString(jsonObject, "caption", "");
      node.name = JSONParsing.safeGetString(jsonObject, "name", "Unknown name");
      if (node.role != CourseDetail.Node.Role.SECTION) {
         node.url = JSONParsing.safeGetString(jsonObject, "url", "Unknown url");
         node.ref_out = JSONParsing.safeGetString(jsonObject, "ref-out", "Unknown ref-out");
      }

      nodeIndex.put(node.id, node);
      if (jsonObject.has("children")) {
         ArrayList<CourseDetail.Node> children = new ArrayList<>();
         node.children = children;

         for (JsonElement childNodeElement : JSONParsing.safeGetJsonArray(jsonObject, "children", new JsonArray())) {
            CourseDetail.Node childNode = new CourseDetail.Node();
            children.add(childNode);
            traverse(childNode, childNodeElement, gson, nodeIndex);
         }
      } else {
         node.question_num = JSONParsing.safeGetInt(jsonObject, "question_num", 0);
         node.bases = Arrays.stream(JSONParsing.safeGetString(jsonObject, "base", "unknown").split(","))
            .map(String::trim)
            .map(CourseDetail.Node.BaseType::ofOrUnknown)
            .toList();
         node.tab_type = JSONParsing.safeGetString(jsonObject, "tab_type", "unknown");
         if (jsonObject.has("scoreDetail") && jsonObject.get("scoreDetail").isJsonArray()) {
            node.scoreDetail = new ArrayList<>();

            for (JsonElement score : jsonObject.getAsJsonArray("scoreDetail")) {
               if (score != null && !score.isJsonNull()) {
                  node.scoreDetail.add(score.getAsInt());
               }
            }
         }

         if (node.role == CourseDetail.Node.Role.LINK) {
            node.linkType = JSONParsing.safeGetString(jsonObject, "linkType", "unknown");
         }
      }
   }

   public boolean initTaskTimes(String taskTimesJSON) {
      JsonElement root = JsonParser.parseString(taskTimesJSON);
      if (root.getAsJsonObject().has("code")
         && JSONParsing.safeGetInt(root.getAsJsonObject(), "code", new CourseInstanceInitException("Failed to initialize task times: code isn't exist in JSON"))
            != 0) {
         LOGGER.warn("Failed to initialize task times: code isn't 0 in JSON");
         return false;
      } else {
         JsonObject rt = JSONParsing.safeGetJsonObject(
            root.getAsJsonObject(), "rt", new CourseInstanceInitException("Failed to initialize task times : rt field not found in JSON")
         );
         if (!rt.has("leafs")) {
            LOGGER.warn("Failed to initialize task times: 'leafs' field not found in JSON");
            return false;
         } else {
            JsonObject leafs = JSONParsing.safeGetJsonObject(
               rt, "leafs", new CourseInstanceInitException("Failed to initialize task times : leafs field not found in JSON")
            );
            leafs.keySet()
               .forEach(
                  nodeId -> {
                     JsonObject strategies = JSONParsing.safeGetJsonObject(
                        leafs, nodeId, new CourseInstanceInitException("Failed to initialize task times : leafs node not found in JSON")
                     );
                     this.taskStartTimes.put(nodeId, JSONParsing.safeGetLong(strategies, "start_time", 0L));
                     this.taskEndTimes.put(nodeId, JSONParsing.safeGetLong(strategies, "end_time", 32503651200L));
                  }
               );
            return true;
         }
      }
   }

   public long getTaskStartTime(String taskId) {
      if (this.taskStartTimes == null) {
         throw new CourseInstanceInitException("Course instance not initialized");
      } else {
         Long time = this.taskStartTimes.get(taskId);
         if (time == null) {
            LOGGER.warn("Task start time not found for taskId: {}", taskId);
         }

         return time == null ? 0L : time;
      }
   }

   public long getTaskEndTime(String taskId) {
      if (this.taskEndTimes == null) {
         throw new CourseInstanceInitException("Course instance not initialized");
      } else {
         Long time = this.taskEndTimes.get(taskId);
         if (time == null) {
            LOGGER.warn("Task end time not found for taskId: {}", taskId);
         }

         return time == null ? 0L : time;
      }
   }

   public CourseDetail.Node.BaseType getQuestionType(String id, int index) {
      CourseDetail.Node node = this.nodeIndex == null ? null : this.nodeIndex.get(id);
      if (node == null) {
         throw new UnknownQuestionTypeException("Unknown Node of TaskId : " + id);
      } else if (node.bases.get(index) == CourseDetail.Node.BaseType.UNKNOWN) {
         throw new UnknownQuestionTypeException("Unknown question type of " + id);
      } else if (node.role != CourseDetail.Node.Role.GROUP && node.role != CourseDetail.Node.Role.LINK) {
         throw new UnknownQuestionTypeException("Question type query failed: " + id + " is not a task");
      } else {
         return node.bases.get(index);
      }
   }

   public CourseDetail.Node.BaseType getQuestionType(String id) {
      return this.getQuestionType(id, 0);
   }

   public List<CourseDetail.Node.BaseType> getQuestionTypes(String id) {
      CourseDetail.Node node = this.nodeIndex == null ? null : this.nodeIndex.get(id);
      if (node == null) {
         throw new UnknownQuestionTypeException("Unknown Node of TaskId : " + id);
      } else if (node.bases.contains(CourseDetail.Node.BaseType.UNKNOWN)) {
         throw new UnknownQuestionTypeException("Unknown question type of " + id);
      } else if (node.role != CourseDetail.Node.Role.GROUP && node.role != CourseDetail.Node.Role.LINK) {
         throw new UnknownQuestionTypeException("Question type query failed: " + id + " is not a task");
      } else {
         return node.bases;
      }
   }

   public CourseDetail.Node getNode(String id) {
      return this.nodeIndex == null ? null : this.nodeIndex.get(id);
   }

   public boolean hasNode(String id) {
      return this.nodeIndex != null && this.nodeIndex.containsKey(id);
   }

   public Set<String> getAllNodeIds() {
      return this.nodeIndex == null ? Collections.emptySet() : Collections.unmodifiableSet(this.nodeIndex.keySet());
   }

   public List<CourseDetail.Node> getUnits() {
      return this.units;
   }

   public String getName() {
      return this.name;
   }

   public String getType() {
      return this.type;
   }

   public static class Node {
      private String id;
      private CourseDetail.Node.Role role;
      private String caption;
      private String name;
      private String url;
      private String ref_out;
      private List<CourseDetail.Node> children;
      private int question_num;
      private List<CourseDetail.Node.BaseType> bases;
      private String tab_type;
      private List<Integer> scoreDetail;
      private String linkType;

      public String getId() {
         return this.id;
      }

      public CourseDetail.Node.Role getRole() {
         return this.role;
      }

      public String getCaption() {
         return this.caption;
      }

      public String getName() {
         return this.name;
      }

      public String getUrl() {
         return this.url;
      }

      public String getRef_out() {
         return this.ref_out;
      }

      public List<CourseDetail.Node> getChildren() {
         return this.children;
      }

      public int getQuestion_num() {
         return this.question_num;
      }

      public List<CourseDetail.Node.BaseType> getBases() {
         return this.bases;
      }

      public String getTab_type() {
         return this.tab_type;
      }

      public List<Integer> getScoreDetail() {
         return this.scoreDetail;
      }

      public static enum BaseType {
         MATERIAL_BANKED_CLOZE("material-banked-cloze"),
         SINGLE_CHOICE("single-choice"),
         SHORT_ANSWER("short_answer"),
         TRANSLATION("translation"),
         TEXT_LEARN("text-learn"),
         DISCUSSION("discussion"),
         INPUT("input"),
         VIDEO_POINT_READ("video-point-read"),
         RICH_TEXT_READ("rich-text-read"),
         VOCABULARY("vocabulary"),
         SEQUENCE("sequence"),
         BASIC_SCOOP_CONTENT("basic-scoop-content"),
         BASIC_SCOOP_CONTENT_DROPDOWN("basic-scoop-content-dropdown"),
         VIDEO_POPUP("video-popup"),
         WRITING("writing"),
         MULTI_FILE_UPLOAD("multiFileUpload"),
         EXIT_TICKET("exit-ticket"),
         MULTICHOICE("multichoice"),
         UNKNOWN("__unknown__");

         private final String value;
         private static final Map<String, CourseDetail.Node.BaseType> LOOKUP;

         private BaseType(String value) {
            this.value = value;
         }

         @Override
         public String toString() {
            return this.value;
         }

         public static Optional<CourseDetail.Node.BaseType> fromString(String s) {
            if (s != null && !s.isEmpty()) {
               String k = normalizeKey(s);
               CourseDetail.Node.BaseType t = LOOKUP.get(k);
               if (t != null) {
                  return Optional.of(t);
               } else {
                  String alt = k.replace('_', '-');
                  t = LOOKUP.get(alt);
                  if (t != null) {
                     return Optional.of(t);
                  } else {
                     String kebab = normalizeKey(camelToKebab(s));
                     t = LOOKUP.get(kebab);
                     return t != null ? Optional.of(t) : Optional.empty();
                  }
               }
            } else {
               return Optional.empty();
            }
         }

         public static CourseDetail.Node.BaseType ofOrUnknown(String s) {
            return fromString(s).orElse(UNKNOWN);
         }

         private static String normalizeKey(String s) {
            return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
         }

         private static String camelToKebab(String s) {
            return s != null && !s.isEmpty() ? s.replaceAll("([a-z])([A-Z])", "$1-$2") : s;
         }

         static {
            Map<String, CourseDetail.Node.BaseType> map = new HashMap<>();

            for (CourseDetail.Node.BaseType t : values()) {
               map.put(normalizeKey(t.value), t);
               String alt = t.value.replace('_', '-');
               map.put(normalizeKey(alt), t);
               String kebab = camelToKebab(t.value);
               map.put(normalizeKey(kebab), t);
            }

            LOOKUP = Collections.unmodifiableMap(map);
         }
      }

      public static enum Role {
         UNIT,
         SECTION,
         NODE,
         LINK,
         GROUP;

         @Override
         public String toString() {
            return this.name().toLowerCase();
         }

         public static CourseDetail.Node.Role fromString(String s) {
            if (s != null && !s.isEmpty()) {
               return valueOf(s.toUpperCase());
            } else {
               throw new IllegalArgumentException("Role string cannot be null or empty");
            }
         }
      }
   }
}
