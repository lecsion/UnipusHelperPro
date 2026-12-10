package org.unipus.web.response;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

public class RequiredPartofCourseResponse extends Response {
   private int code;
   private String msg;
   private RequiredPartofCourseResponse.Value value;
   private boolean success;

   public List<List<String>> getAllRequiredTasks() {
      if (this.value != null && this.value.courseUnitStrategyList != null) {
         List<List<String>> result = new ArrayList<>();

         for (RequiredPartofCourseResponse.CourseUnitStrategy cus : this.value.courseUnitStrategyList) {
            result.add(cus != null && cus.requiredTask != null ? cus.requiredTask : Collections.emptyList());
         }

         return result;
      } else {
         return Collections.emptyList();
      }
   }

   public HashMap<String, List<String>> getAllRequiredTasksinMap() {
      if (this.value != null && this.value.courseUnitStrategyList != null) {
         HashMap<String, List<String>> result = new HashMap<>();

         for (RequiredPartofCourseResponse.CourseUnitStrategy cus : this.value.courseUnitStrategyList) {
            if (cus != null) {
               result.put(cus.unitId, cus.requiredTask == null ? Collections.emptyList() : cus.requiredTask);
            }
         }

         return result;
      } else {
         return new HashMap<>();
      }
   }

   public List<String> getRequiredTaskByUnitId(String unitId) {
      if (unitId != null && this.value != null && this.value.courseUnitStrategyList != null) {
         for (RequiredPartofCourseResponse.CourseUnitStrategy cus : this.value.courseUnitStrategyList) {
            if (cus != null && unitId.equals(cus.unitId)) {
               return cus.requiredTask == null ? Collections.emptyList() : cus.requiredTask;
            }
         }

         return Collections.emptyList();
      } else {
         return Collections.emptyList();
      }
   }

   public boolean isSuccess() {
      return this.success;
   }

   private static class CourseInfo {
      private String curriculaName;
      private String courseName;
      private String term;
      private String grade;
      private String className;
      private String classId;
      private String updateName;
      private Long startTime;
      private Long endTime;
      private String seriesTemplate;
   }

   private static class CourseStudyStrategy {
      private long id;
      private long schId;
      private long strategyId;
      private String strategyName;
      private String resourceId;
      private String instantId;
      private Integer unitUnlock;
      private Integer unitInnerUnlock;
      private Integer scoringMode;
      private Integer tchUpdateEnable;
      private Integer settingSource;
      private Long createTime;
      private Long updateTime;
      private Long studyStartTime;
      private Long studyEndTime;
      private Integer strategyType;
      private String openId;
      private Long parentId;
      private Long courseResourceId;
      private Integer delFlag;
      private Integer roleType;
   }

   private static class CourseUnitStrategy {
      private long id;
      private long strategyId;
      private String unitId;
      private String passScore;
      private String scoreType;
      private List<String> requiredTask;
      private Long studyStartTime;
      private Long studyEndTime;
      private Integer sort;
      private String unitName;
      private String caption;
      private String requireNodeType;
   }

   private static class Value {
      private List<RequiredPartofCourseResponse.CourseUnitStrategy> courseUnitStrategyList;
      private RequiredPartofCourseResponse.CourseInfo courseInfo;
      private RequiredPartofCourseResponse.CourseStudyStrategy courseStudyStrategy;
   }
}
