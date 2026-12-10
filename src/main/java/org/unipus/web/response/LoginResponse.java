package org.unipus.web.response;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

public class LoginResponse extends Response {
   private String code;
   private String msg;
   private LoginResponse.Rs rs;

   public String getCode() {
      return this.code;
   }

   public String getMsg() {
      return this.msg;
   }

   public LoginResponse.Rs getRs() {
      return this.rs;
   }

   private class Link {
      private String rel;
      private String href;

      private Link() {
         Objects.requireNonNull(LoginResponse.this);
         super();
      }
   }

   public class Rs {
      private String grantingTicket;
      private String serviceTicket;
      private long tgtExpiredTime;
      @SerializedName("openid")
      private String openId;
      private String nickname;
      @Nullable
      private String fullname;
      private String username;
      private String mobile;
      @Nullable
      private String email;
      private String perms;
      private String isSsoLogin;
      @Nullable
      private String openidHash;
      private String jwt;
      private String rt;
      private int status;
      private List<LoginResponse.Link> links;

      public Rs() {
         Objects.requireNonNull(LoginResponse.this);
         super();
      }

      public String getOpenId() {
         return this.openId;
      }

      public String getUsername() {
         return this.username;
      }

      public String getJwt() {
         return this.jwt;
      }
   }
}
