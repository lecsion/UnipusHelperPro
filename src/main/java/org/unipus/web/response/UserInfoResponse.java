package org.unipus.web.response;

public class UserInfoResponse extends Response {
   private int code;
   private String msg;
   private UserInfoResponse.Value value;
   private boolean success;

   public int getCode() {
      return this.code;
   }

   public String getMsg() {
      return this.msg;
   }

   public UserInfoResponse.Value getValue() {
      return this.value;
   }

   public boolean isSuccess() {
      return this.success;
   }

   public static class UserInfo {
      private String ssoId;
      private String name;
      private String code;
      private String phone;
      private long school;
      private String roleType;
      private String unipusCode;
      private String appUserId;
      private String schName;
      private int createType;

      public String getSsoId() {
         return this.ssoId;
      }

      public String getName() {
         return this.name;
      }

      public String getCode() {
         return this.code;
      }

      public String getPhone() {
         return this.phone;
      }

      public long getSchool() {
         return this.school;
      }

      public String getRoleType() {
         return this.roleType;
      }

      public String getUnipusCode() {
         return this.unipusCode;
      }

      public String getAppUserId() {
         return this.appUserId;
      }

      public String getSchName() {
         return this.schName;
      }

      public int getCreateType() {
         return this.createType;
      }
   }

   public static class Value {
      private UserInfoResponse.UserInfo userInfo;

      public UserInfoResponse.UserInfo getUserInfo() {
         return this.userInfo;
      }
   }
}
