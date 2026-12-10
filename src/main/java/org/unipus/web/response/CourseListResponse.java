package org.unipus.web.response;

import java.util.List;
import java.util.Objects;

public class CourseListResponse extends Response {
   private int code;
   private String msg;
   private CourseListResponse.Value value;
   private boolean success;

   public int getCode() {
      return this.code;
   }

   public String getMsg() {
      return this.msg;
   }

   public CourseListResponse.Value getValue() {
      return this.value;
   }

   public boolean isSuccess() {
      return this.success;
   }

   public static class Course {
      private long id;
      private String name;
      private String classId;
      private String className;
      private String gradeName;
      private long startTime;
      private long endTime;
      private long schCourseId;
      private List<CourseListResponse.CourseResource> courseResourceList;
      private boolean archived;
      private long createTime;

      public long getId() {
         return this.id;
      }

      public String getName() {
         return this.name;
      }

      public String getClassId() {
         return this.classId;
      }

      public String getClassName() {
         return this.className;
      }

      public String getGradeName() {
         return this.gradeName;
      }

      public long getStartTime() {
         return this.startTime;
      }

      public long getEndTime() {
         return this.endTime;
      }

      public long getSchCourseId() {
         return this.schCourseId;
      }

      public List<CourseListResponse.CourseResource> getCourseResourceList() {
         return this.courseResourceList;
      }

      public boolean isArchived() {
         return this.archived;
      }

      public long getCreateTime() {
         return this.createTime;
      }
   }

   public static class CourseResource {
      private long id;
      private String resourceId;
      private String instanceId;
      private int strategyId;
      private String name;
      private String imgUrl;
      private String mobileImgUrl;
      private String bookCoverImage;
      private int type;
      private int finishPointNum;
      private int totalPointNum;
      private int activation;
      private String bookType;
      private String introduceUrl;
      private int goodsType;
      private boolean zhoudaoTutorial;

      public long getId() {
         return this.id;
      }

      public String getResourceId() {
         return this.resourceId;
      }

      public String getInstanceId() {
         return this.instanceId;
      }

      public int getStrategyId() {
         return this.strategyId;
      }

      public String getName() {
         return this.name;
      }

      public String getImgUrl() {
         return this.imgUrl;
      }

      public String getMobileImgUrl() {
         return this.mobileImgUrl;
      }

      public String getBookCoverImage() {
         return this.bookCoverImage;
      }

      public int getType() {
         return this.type;
      }

      public int getFinishPointNum() {
         return this.finishPointNum;
      }

      public int getTotalPointNum() {
         return this.totalPointNum;
      }

      public int getActivation() {
         return this.activation;
      }

      public String getBookType() {
         return this.bookType;
      }

      public String getIntroduceUrl() {
         return this.introduceUrl;
      }

      public int getGoodsType() {
         return this.goodsType;
      }

      public boolean isZhoudaoTutorial() {
         return this.zhoudaoTutorial;
      }

      @Override
      public boolean equals(Object o) {
         if (this == o) {
            return true;
         } else if (o != null && this.getClass() == o.getClass()) {
            CourseListResponse.CourseResource that = (CourseListResponse.CourseResource)o;
            return this.id == that.id && Objects.equals(this.instanceId, that.instanceId);
         } else {
            return false;
         }
      }

      @Override
      public int hashCode() {
         return Objects.hash(this.id, this.instanceId);
      }
   }

   public static class Value {
      private List<CourseListResponse.Course> courseList;

      public List<CourseListResponse.Course> getCourseList() {
         return this.courseList;
      }
   }
}
