package org.unipus.unipus;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import okhttp3.Response;
import org.unipus.util.JSONParsing;

public class UnitTaskSituation {
   private int code;
   private String msg;
   private boolean success;
   private List<UnitTaskSituation.Node> list = new ArrayList<>();
   private Map<String, UnitTaskSituation.Node> pathIndex = new HashMap<>();
   private Map<String, UnitTaskSituation.Node> nodeIdIndex = new HashMap<>();

   private UnitTaskSituation() {
   }

   public static UnitTaskSituation parse(Response response) {
      try {
         Response e = response;

         UnitTaskSituation var3;
         label50: {
            Object body;
            try {
               if (response != null && response.isSuccessful()) {
                  String bodyx = response.body().string();
                  var3 = parse(bodyx);
                  break label50;
               }

               body = null;
            } catch (Throwable var5) {
               if (response != null) {
                  try {
                     e.close();
                  } catch (Throwable var4) {
                     var5.addSuppressed(var4);
                  }
               }

               throw var5;
            }

            if (response != null) {
               response.close();
            }

            return (UnitTaskSituation)body;
         }

         if (response != null) {
            response.close();
         }

         return var3;
      } catch (IOException var6) {
         return null;
      }
   }

   public static UnitTaskSituation parse(String json) {
      JsonObject root = JsonParser.parseString(json).getAsJsonObject();
      UnitTaskSituation resp = new UnitTaskSituation();
      if (root.has("code")) {
         resp.code = JSONParsing.safeGetInt(root, "code", 0);
      }

      if (root.has("msg")) {
         resp.msg = JSONParsing.safeGetString(root, "msg", "");
      }

      if (root.has("success")) {
         resp.success = JSONParsing.safeGetBoolean(root, "success", false);
      }

      if (root.has("value") && root.get("value").isJsonObject()) {
         JsonObject value = root.getAsJsonObject("value");
         if (value.has("list") && value.get("list").isJsonArray()) {
            for (JsonElement el : value.getAsJsonArray("list")) {
               if (el != null && el.isJsonObject()) {
                  UnitTaskSituation.Node node = parseNode(el.getAsJsonObject());
                  resp.list.add(node);
                  resp.indexNodeRecursive(node);
               }
            }
         }
      }

      return resp;
   }

   private static UnitTaskSituation.Node parseNode(JsonObject obj) {
      UnitTaskSituation.Node n = new UnitTaskSituation.Node();
      n.nodeId = JSONParsing.safeGetString(obj, "nodeId", "");
      n.caption = JSONParsing.safeGetString(obj, "caption", "");
      n.name = JSONParsing.safeGetString(obj, "name", "");
      n.path = JSONParsing.safeGetString(obj, "path", "");
      n.required = obj.has("required") ? JSONParsing.safeGetBoolean(obj, "required", false) : false;
      n.role = JSONParsing.safeGetString(obj, "role", "");
      if (obj.has("finishProgress") && obj.get("finishProgress").isJsonPrimitive()) {
         try {
            n.finishProgress = obj.get("finishProgress").getAsDouble();
         } catch (Exception var9) {
         }
      }

      if (obj.has("duration") && obj.get("duration").isJsonPrimitive()) {
         try {
            n.duration = obj.get("duration").getAsLong();
         } catch (Exception var8) {
         }
      }

      if (obj.has("scoreTaskFlag") && obj.get("scoreTaskFlag").isJsonPrimitive()) {
         try {
            n.scoreTaskFlag = obj.get("scoreTaskFlag").getAsBoolean();
         } catch (Exception var7) {
         }
      }

      if (obj.has("taskQuesTotalScore") && obj.get("taskQuesTotalScore").isJsonPrimitive()) {
         try {
            n.taskQuesTotalScore = obj.get("taskQuesTotalScore").getAsInt();
         } catch (Exception var6) {
         }
      }

      if (obj.has("children") && obj.get("children").isJsonArray()) {
         for (JsonElement el : obj.getAsJsonArray("children")) {
            if (el != null && el.isJsonObject()) {
               UnitTaskSituation.Node child = parseNode(el.getAsJsonObject());
               n.children.add(child);
            }
         }
      }

      return n;
   }

   private void indexNodeRecursive(UnitTaskSituation.Node node) {
      if (node.path != null && !node.path.isEmpty()) {
         this.pathIndex.put(node.path, node);
      }

      if (node.nodeId != null && !node.nodeId.isEmpty()) {
         this.nodeIdIndex.put(node.nodeId, node);
      }

      if (node.children != null) {
         for (UnitTaskSituation.Node c : node.children) {
            this.indexNodeRecursive(c);
         }
      }
   }

   public UnitTaskSituation.Node getNodeByPath(String path) {
      return path != null && this.pathIndex != null ? this.pathIndex.get(path) : null;
   }

   public UnitTaskSituation.Node getNodeByNodeId(String nodeId) {
      return nodeId != null && !nodeId.isEmpty() && this.nodeIdIndex != null ? this.nodeIdIndex.get(nodeId) : null;
   }

   public static class Node {
      private Double finishProgress;
      private Long duration;
      private String nodeId;
      private String caption;
      private String name;
      private String path;
      private Boolean required;
      private String role;
      private Boolean scoreTaskFlag;
      private Integer taskQuesTotalScore;
      private List<UnitTaskSituation.Node> children = new ArrayList<>();

      public Double getFinishProgress() {
         return this.finishProgress == null ? 0.0 : this.finishProgress;
      }

      public Long getDuration() {
         return this.duration == null ? 0L : this.duration;
      }

      @Override
      public String toString() {
         return "Node{name='"
            + this.name
            + "', role='"
            + this.role
            + "', path='"
            + this.path
            + "', children="
            + (this.children == null ? 0 : this.children.size())
            + "}";
      }
   }
}
