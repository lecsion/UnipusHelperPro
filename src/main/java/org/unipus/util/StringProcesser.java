package org.unipus.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

public class StringProcesser {
   public static String processIlligalCharacter(String string) {
      String y = "a-zA-ZёЁÀ-ÿ0-9一-龥Ѐ–ӿ\uff00-\uffef\ufff0-\uffff　 ⼀-\u2fdf㐀-䶵豈-\ufaff\ue863가-\ud7afᄀ-ᇿ\u3130-\u318fꥠ-\ua97fힰ-\ud7ff\u3040-ゟ゠-ヿㇰ-ㇿĀ-ſ\u0080-ÿḀ-ỿ„€「」『』々ヽヾ\\[],\\.\\{}\\(\\)<>?/\\|`~\"'@#\\$%&*《》（）+=_￥¥。，、;:：；【】…？！!”“’‘•·\n\t\\\\-\\s";
      String regex = "[^" + y + "]";
      return string.replaceAll(regex, " ");
   }

   public static String decrypt(String dataWithPrefix, String k) {
      if (dataWithPrefix != null && dataWithPrefix.startsWith("unipus.")) {
         String hexCipher = dataWithPrefix.substring("unipus.".length());
         String keyString = "1a2b3c4d" + k;
         byte[] keyBytes = keyString.getBytes(StandardCharsets.UTF_8);
         SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
         byte[] cipherBytes = hexStringToByteArray(hexCipher);
         String base64Cipher = Base64.getEncoder().encodeToString(cipherBytes);
         byte[] decryptedPadded = new byte[0];

         try {
            Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
            cipher.init(2, keySpec);
            decryptedPadded = cipher.doFinal(Base64.getDecoder().decode(base64Cipher));
         } catch (Exception var12) {
            throw new RuntimeException(var12);
         }

         int i = decryptedPadded.length;

         while (i > 0 && decryptedPadded[i - 1] == 0) {
            i--;
         }

         byte[] decrypted = new byte[i];
         System.arraycopy(decryptedPadded, 0, decrypted, 0, i);
         return new String(decrypted, StandardCharsets.UTF_8);
      } else {
         return dataWithPrefix;
      }
   }

   public static String toPlainText(String html) {
      if (html == null) {
         return "";
      } else {
         Document doc = Jsoup.parse(html);

         for (Element br : doc.select("br")) {
            br.after("\n");
         }

         for (Element p : doc.select("p")) {
            p.prepend("\n");
            p.append("\n");
         }

         String text = doc.text();
         return text.replace(' ', ' ').replaceAll("[ \t]+\n", "\n").replaceAll("\n{3,}", "\n\n").trim();
      }
   }

   public static boolean isValidJson(String json) {
      try {
         JsonElement element = JsonParser.parseString(json);
         return true;
      } catch (JsonSyntaxException var2) {
         return false;
      }
   }

   public static byte[] hexStringToByteArray(String s) {
      int len = s.length();
      byte[] data = new byte[len / 2];

      for (int idx = 0; idx < len; idx += 2) {
         data[idx / 2] = (byte)((Character.digit(s.charAt(idx), 16) << 4) + Character.digit(s.charAt(idx + 1), 16));
      }

      return data;
   }

   public static String safeReplaceAll(String text, String regex, String replacement) {
      return regex != null && !regex.isEmpty() && !regex.equals("()") ? text.replaceAll(regex, replacement) : text;
   }
}
