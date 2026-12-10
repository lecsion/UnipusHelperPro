package org.unipus.web.response;

import java.util.List;

public class TotalAndUnitSituationResponse extends Response {
   private int code;
   private String msg;
   private TotalAndUnitSituationResponse.Value value;
   private boolean success;

   public boolean isSuccess() {
      return this.success;
   }

   public TotalAndUnitSituationResponse.Value getValue() {
      return this.value;
   }

   public static class TotalDetail {
      private Double finishProgress;
      private Long duration;
      private Double score;

      public Double getFinishProgress() {
         return this.finishProgress == null ? 0.0 : this.finishProgress;
      }

      public Long getDuration() {
         return this.duration == null ? 0L : this.duration;
      }

      public Double getScore() {
         return this.score == null ? 0.0 : this.score;
      }
   }

   public static class Unit {
      private Double finishProgress;
      private Long duration;
      private Double score;
      private String nodeId;
      private String caption;
      private String name;
      private String path;
      private Boolean required;
      private String role;

      public Double getFinishProgress() {
         return this.finishProgress == null ? 0.0 : this.finishProgress;
      }

      public Long getDuration() {
         return this.duration == null ? 0L : this.duration;
      }

      public Double getScore() {
         return this.score == null ? 0.0 : this.score;
      }

      public String getNodeId() {
         return this.nodeId;
      }

      public String getPath() {
         return this.path;
      }

      public Boolean getRequired() {
         return this.required;
      }

      public String getCaption() {
         return this.caption;
      }

      public String getName() {
         return this.name;
      }
   }

   public static class User {
      private String ssoId;
      private String appUserId;
      private String stuName;
      private String stuCode;
      private String img;
   }

   public static class Value {
      private TotalAndUnitSituationResponse.User user;
      private TotalAndUnitSituationResponse.TotalDetail totalDetail;
      private List<TotalAndUnitSituationResponse.Unit> unitList;

      public List<TotalAndUnitSituationResponse.Unit> getUnitList() {
         return this.unitList;
      }

      public TotalAndUnitSituationResponse.TotalDetail getTotalDetail() {
         return this.totalDetail;
      }
   }
}
