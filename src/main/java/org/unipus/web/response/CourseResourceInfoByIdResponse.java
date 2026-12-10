package org.unipus.web.response;

public class CourseResourceInfoByIdResponse extends Response {
   private int code;
   private String msg;
   private CourseResourceInfoByIdResponse.Value value;
   private boolean success;

   public int getCode() {
      return this.code;
   }

   public String getMsg() {
      return this.msg;
   }

   public CourseResourceInfoByIdResponse.Value getValue() {
      return this.value;
   }

   public boolean isSuccess() {
      return this.success;
   }

   public static class CourseResource {
      private long courseId;
      private String courseName;
      private String classId;
      private long schCourseId;
      private long courseResourceId;
      private String resourceId;
      private String courseInstanceId;
      private int strategyId;
      private int type;
      private CourseResourceInfoByIdResponse.Tutorial tutorial;
      private boolean zhoudaoTutorial;

      public long getCourseId() {
         return this.courseId;
      }

      public String getCourseName() {
         return this.courseName;
      }

      public String getClassId() {
         return this.classId;
      }

      public long getSchCourseId() {
         return this.schCourseId;
      }

      public long getCourseResourceId() {
         return this.courseResourceId;
      }

      public String getResourceId() {
         return this.resourceId;
      }

      public String getCourseInstanceId() {
         return this.courseInstanceId;
      }

      public int getStrategyId() {
         return this.strategyId;
      }

      public int getType() {
         return this.type;
      }

      public CourseResourceInfoByIdResponse.Tutorial getTutorial() {
         return this.tutorial;
      }

      public boolean isZhoudaoTutorial() {
         return this.zhoudaoTutorial;
      }
   }

   public static class Tutorial {
      private String resourceId;
      private String resourceName;
      private String resourcePcImage;
      private String resourceMobileImage;
      private String bookCoverImage;
      private Object seriesTemplate;
      private String resourceDesc;
      private String extra;
      private Object skuId;
      private Object courseVersion;
      private Object instanceId;
      private Object introduceUrl;
      private Object ssxResourceRelation;
      private boolean zhoudaoTutorial;
      private int goodsType;
      private Object collectionFlag;

      public String getResourceId() {
         return this.resourceId;
      }

      public String getResourceName() {
         return this.resourceName;
      }

      public String getResourcePcImage() {
         return this.resourcePcImage;
      }

      public String getResourceMobileImage() {
         return this.resourceMobileImage;
      }

      public String getBookCoverImage() {
         return this.bookCoverImage;
      }

      public Object getSeriesTemplate() {
         return this.seriesTemplate;
      }

      public String getResourceDesc() {
         return this.resourceDesc;
      }

      public String getExtra() {
         return this.extra;
      }

      public Object getSkuId() {
         return this.skuId;
      }

      public Object getCourseVersion() {
         return this.courseVersion;
      }

      public Object getInstanceId() {
         return this.instanceId;
      }

      public Object getIntroduceUrl() {
         return this.introduceUrl;
      }

      public Object getSsxResourceRelation() {
         return this.ssxResourceRelation;
      }

      public boolean isZhoudaoTutorial() {
         return this.zhoudaoTutorial;
      }

      public int getGoodsType() {
         return this.goodsType;
      }

      public Object getCollectionFlag() {
         return this.collectionFlag;
      }
   }

   public static class Value {
      private CourseResourceInfoByIdResponse.CourseResource courseResource;

      public CourseResourceInfoByIdResponse.CourseResource getCourseResource() {
         return this.courseResource;
      }
   }
}
