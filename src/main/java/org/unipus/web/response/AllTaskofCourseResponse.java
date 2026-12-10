package org.unipus.web.response;

public class AllTaskofCourseResponse extends Response {
   private int code;
   private String course;
   private int version;
   private int publish_version;
   private String k;

   public int getCode() {
      return this.code;
   }

   public String getCourse() {
      return this.course;
   }

   public int getVersion() {
      return this.version;
   }

   public int getPublish_version() {
      return this.publish_version;
   }

   public String getK() {
      return this.k;
   }
}
