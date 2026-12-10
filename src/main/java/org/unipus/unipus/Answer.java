package org.unipus.unipus;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.List;

public class Answer {
   private static final transient Gson gson = new Gson();
   private long id;
   private String content;
   private String answer;
   private String analysis;
   private String quesId;
   private Answer.Analysis questionAnalysis;
   private Answer.AnswerContent questionAnswers;

   public Answer parse() {
      this.questionAnswers = isBlank(this.answer) ? null : gson.fromJson(this.answer, Answer.AnswerContent.class);
      this.questionAnalysis = isBlank(this.analysis) ? null : gson.fromJson(this.analysis, Answer.Analysis.class);
      return this;
   }

   private static boolean isBlank(String value) {
      return value == null || value.isBlank();
   }

   public static Answer getInstanceByJSON(String answerJSON, int index) {
      JsonElement ans = JsonParser.parseString(answerJSON).getAsJsonArray().get(index);
      Answer instance = gson.fromJson(ans, Answer.class);
      return instance.parse();
   }

   private Answer() {
   }

   public long getId() {
      return this.id;
   }

   public Answer.AnswerContent getQuestionAnswers() {
      return this.questionAnswers;
   }

   public Answer.Analysis getQuestionAnalysis() {
      return this.questionAnalysis;
   }

   public static class Analysis {
      private List<Answer.ChildAnalysis> children;
      private String analysis;

      public List<Answer.ChildAnalysis> getChildren() {
         return this.children == null ? Collections.emptyList() : this.children;
      }

      public String getAnalysis() {
         return this.analysis;
      }
   }

   public static class AnswerContent {
      private List<Answer.Answers> children;

      public List<Answer.Answers> getChildren() {
         return this.children == null ? Collections.emptyList() : this.children;
      }
   }

   public static class Answers {
      private List<String> answers;

      public List<String> getAnswer() {
         return this.answers == null ? Collections.emptyList() : this.answers;
      }
   }

   public static class ChildAnalysis {
      private String analysis;

      public String getAnalysis() {
         return this.analysis;
      }
   }
}
