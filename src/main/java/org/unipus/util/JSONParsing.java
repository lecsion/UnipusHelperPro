package org.unipus.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.function.Supplier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.Nullable;
import org.unipus.web.response.Response;
import org.unipus.web.response.SubmitResponse;
import org.unipus.web.response.TaskInfoResponse;

public class JSONParsing {
   private static final Logger LOGGER = LogManager.getLogger(JSONParsing.class);
   public static final Gson GSON = new GsonBuilder()
      .registerTypeAdapter(Long.class, new JSONParsing.LenientLongAdapter(false))
      .registerTypeAdapter(long.class, new JSONParsing.LenientLongAdapter(true))
      .registerTypeAdapter(Double.class, new JSONParsing.LenientDoubleAdapter(false))
      .registerTypeAdapter(double.class, new JSONParsing.LenientDoubleAdapter(true))
      .create();

   public static boolean isValidJSON(String jsonString) {
      try {
         GSON.fromJson(jsonString, Object.class);
         return true;
      } catch (Exception var2) {
         return false;
      }
   }

   public static <T> T parseJSON(String jsonString, Class<T> clazz) {
      return GSON.fromJson(jsonString, clazz);
   }

   public static JsonObject toJsonObject(String jsonString) {
      return JsonParser.parseString(jsonString).getAsJsonObject();
   }

   public static <T extends Response> T parseRequest(String requestBodyJSON, Class<T> clazz) {
      if (clazz == SubmitResponse.class || clazz == TaskInfoResponse.class) {
         requestBodyJSON = normalizeObjectData(requestBodyJSON, clazz.getSimpleName());
      }

      return GSON.fromJson(requestBodyJSON, clazz);
   }

   private static String normalizeObjectData(String json, String responseName) {
      if (json != null && !json.isBlank()) {
         try {
            JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) {
               return json;
            } else {
               JsonObject root = parsed.getAsJsonObject();
               JsonElement data = root.get("data");
               if (data != null && data.isJsonPrimitive() && data.getAsJsonPrimitive().isString()) {
                  String text = data.getAsString();
                  String trimmed = text == null ? "" : text.trim();
                  if (trimmed.startsWith("{")) {
                     try {
                        JsonElement nested = JsonParser.parseString(trimmed);
                        if (nested.isJsonObject()) {
                           root.add("data", nested);
                           LOGGER.warn("{} returned stringified data object; parsed it.", responseName);
                           return GSON.toJson((JsonElement)root);
                        }
                     } catch (Exception var8) {
                     }
                  }

                  root.remove("data");
                  if (!trimmed.isEmpty() && !hasText(root, "message") && !hasText(root, "msg")) {
                     root.addProperty("message", trimmed);
                  }

                  LOGGER.warn("{} returned non-object data ({}); treating data as absent.", responseName, abbreviate(trimmed, 300));
                  return GSON.toJson((JsonElement)root);
               } else {
                  return json;
               }
            }
         } catch (Exception var9) {
            LOGGER.warn("Failed to normalize {} response: {}", responseName, var9.getMessage());
            return json;
         }
      } else {
         return json;
      }
   }

   private static boolean hasText(JsonObject object, String key) {
      JsonElement value = object.get(key);
      return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() && !value.getAsString().isBlank();
   }

   private static String abbreviate(String value, int max) {
      if (value == null) {
         return "";
      } else {
         return value.length() <= max ? value : value.substring(0, max) + "...";
      }
   }

   @Nullable
   public static <T extends Response> T parseRequest(okhttp3.Response response, Class<T> clazz) {
      try {
         okhttp3.Response e = response;

         Response var3;
         try {
            var3 = parseRequest(response.body().string(), clazz);
         } catch (Throwable var6) {
            if (response != null) {
               try {
                  e.close();
               } catch (Throwable var5) {
                  var6.addSuppressed(var5);
               }
            }

            throw var6;
         }

         if (response != null) {
            response.close();
         }

         return (T)var3;
      } catch (IOException var7) {
         return null;
      }
   }

   public static String safeGetString(JsonObject o, String key, String def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsString();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Boolean safeGetBoolean(JsonObject o, String key, Boolean def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsBoolean();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Byte safeGetByte(JsonObject o, String key, Byte def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsByte();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Short safeGetShort(JsonObject o, String key, Short def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsShort();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Integer safeGetInt(JsonObject o, String key, Integer def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsInt();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Long safeGetLong(JsonObject o, String key, Long def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsLong();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Float safeGetFloat(JsonObject o, String key, Float def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsFloat();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Double safeGetDouble(JsonObject o, String key, Double def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsDouble();
      } catch (Exception var4) {
         return def;
      }
   }

   public static BigDecimal safeGetBigDecimal(JsonObject o, String key, BigDecimal def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsBigDecimal();
      } catch (Exception var4) {
         return def;
      }
   }

   public static BigInteger safeGetBigInteger(JsonObject o, String key, BigInteger def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsBigInteger();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Number safeGetNumber(JsonObject o, String key, Number def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsNumber();
      } catch (Exception var4) {
         return def;
      }
   }

   public static Character safeGetCharacter(JsonObject o, String key, Character def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsCharacter();
      } catch (Exception var4) {
         return def;
      }
   }

   public static JsonArray safeGetJsonArray(JsonObject o, String key, JsonArray def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsJsonArray();
      } catch (Exception var4) {
         return def;
      }
   }

   public static JsonObject safeGetJsonObject(JsonObject o, String key, JsonObject def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsJsonObject();
      } catch (Exception var4) {
         return def;
      }
   }

   public static JsonPrimitive safeGetJsonPrimitive(JsonObject o, String key, JsonPrimitive def) {
      try {
         return o.get(key).isJsonNull() ? def : o.get(key).getAsJsonPrimitive();
      } catch (Exception var4) {
         return def;
      }
   }

   public static JsonElement safeGetJsonElement(JsonObject o, String key, JsonElement def) {
      try {
         JsonElement elem = o.get(key);
         return elem != null && !elem.isJsonNull() ? elem : def;
      } catch (Exception var4) {
         return def;
      }
   }

   public static <E extends Exception> String safeGetString(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsString();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Boolean safeGetBoolean(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsBoolean();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Byte safeGetByte(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsByte();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Short safeGetShort(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsShort();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Integer safeGetInt(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsInt();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Long safeGetLong(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsLong();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Float safeGetFloat(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsFloat();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Double safeGetDouble(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsDouble();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> BigDecimal safeGetBigDecimal(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsBigDecimal();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> BigInteger safeGetBigInteger(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsBigInteger();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Number safeGetNumber(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsNumber();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> Character safeGetCharacter(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsCharacter();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> JsonArray safeGetJsonArray(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsJsonArray();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> JsonObject safeGetJsonObject(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsJsonObject();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> JsonPrimitive safeGetJsonPrimitive(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem.getAsJsonPrimitive();
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static <E extends Exception> JsonElement safeGetJsonElement(JsonObject o, String key, E exception) throws E {
      try {
         JsonElement elem = o.get(key);
         if (elem != null && !elem.isJsonNull()) {
            return elem;
         } else {
            throw exception;
         }
      } catch (Exception var4) {
         if (var4 == exception) {
            throw exception;
         } else {
            throw exception;
         }
      }
   }

   public static String safeGetString(JsonObject json, String key, Supplier<String> defaultSupplier) {
      if (json == null || key == null) {
         return defaultSupplier.get();
      } else {
         return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsString() : defaultSupplier.get();
      }
   }

   private static class LenientDoubleAdapter extends TypeAdapter<Double> {
      private final boolean primitive;

      LenientDoubleAdapter(boolean primitive) {
         this.primitive = primitive;
      }

      public void write(JsonWriter out, Double value) throws IOException {
         if (value == null) {
            out.nullValue();
         } else {
            out.value(value);
         }
      }

      public Double read(JsonReader in) throws IOException {
         JsonToken t = in.peek();
         if (t == JsonToken.NULL) {
            in.nextNull();
            return this.primitive ? 0.0 : null;
         } else if (t != JsonToken.STRING) {
            if (t == JsonToken.NUMBER) {
               try {
                  return in.nextDouble();
               } catch (NumberFormatException var5) {
                  return this.primitive ? 0.0 : null;
               }
            } else {
               in.skipValue();
               return this.primitive ? 0.0 : null;
            }
         } else {
            String s = in.nextString();
            if (s != null && !s.isEmpty()) {
               try {
                  return Double.parseDouble(s.trim());
               } catch (NumberFormatException var6) {
                  return this.primitive ? 0.0 : null;
               }
            } else {
               return this.primitive ? 0.0 : null;
            }
         }
      }
   }

   private static class LenientLongAdapter extends TypeAdapter<Long> {
      private final boolean primitive;

      LenientLongAdapter(boolean primitive) {
         this.primitive = primitive;
      }

      public void write(JsonWriter out, Long value) throws IOException {
         if (value == null) {
            out.nullValue();
         } else {
            out.value(value);
         }
      }

      public Long read(JsonReader in) throws IOException {
         JsonToken t = in.peek();
         if (t == JsonToken.NULL) {
            in.nextNull();
            return this.primitive ? 0L : null;
         } else if (t != JsonToken.STRING) {
            if (t == JsonToken.NUMBER) {
               try {
                  return in.nextLong();
               } catch (NumberFormatException var5) {
                  return this.primitive ? 0L : null;
               }
            } else {
               in.skipValue();
               return this.primitive ? 0L : null;
            }
         } else {
            String s = in.nextString();
            if (s != null && !s.isEmpty()) {
               try {
                  return Long.parseLong(s.trim());
               } catch (NumberFormatException var6) {
                  return this.primitive ? 0L : null;
               }
            } else {
               return this.primitive ? 0L : null;
            }
         }
      }
   }
}
