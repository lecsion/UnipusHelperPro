package org.unipus.web.response;

public class AnswerResponse extends Response {
   private int code;
   private String message;
   private String data;
   private long publish_version;
   private String k;

   public String getK() {
      return this.k;
   }

   public String getData() {
      return this.data;
   }

   public int getCode() {
      return this.code;
   }
}
