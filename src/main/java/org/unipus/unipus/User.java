package org.unipus.unipus;

public class User {
   private String username;
   private String jwt;
   private String openId;
   private String name;
   private String schoolName;
   private String appUserId;
   private String ssoId;

   public User(String username, String jwt, String openId) {
      this.username = username;
      this.jwt = jwt;
      this.openId = openId;
   }

   public String getUsername() {
      return this.username;
   }

   public String getJwt() {
      return this.jwt;
   }

   public String getOpenId() {
      return this.openId;
   }

   public String getName() {
      return this.name;
   }

   public String getSchoolName() {
      return this.schoolName;
   }

   public String getAppUserId() {
      return this.appUserId;
   }

   public void setName(String name) {
      this.name = name;
   }

   public void setSchoolName(String schoolName) {
      this.schoolName = schoolName;
   }

   public void setAppUserId(String appUserId) {
      this.appUserId = appUserId;
   }

   public String getSsoId() {
      return this.ssoId;
   }

   public void setSsoId(String ssoId) {
      this.ssoId = ssoId;
   }
}
