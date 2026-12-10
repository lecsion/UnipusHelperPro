package org.unipus.webui;

import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HexFormat;
import org.unipus.log.LoggingSetup;

public final class WebMain {
   private WebMain() {
   }

   public static void main(String[] args) {
      LoggingSetup.install();
      int port = 0;
      String token = null;
      Path appDir = Path.of(System.getProperty("user.dir"));

      for (String arg : args) {
         if (arg.startsWith("--port=")) {
            port = Integer.parseInt(arg.substring("--port=".length()));
         } else if (arg.startsWith("--token=")) {
            token = arg.substring("--token=".length());
         } else if (arg.startsWith("--app-dir=")) {
            appDir = Path.of(arg.substring("--app-dir=".length()));
         }
      }

      if (token == null || token.length() < 16) {
         token = randomToken();
      }

      try {
         WebSession session = new WebSession(appDir);
         WebServer server = new WebServer(token, session);
         int actualPort = server.start(port);
         System.out.println("UNIPUS_READY " + actualPort + " " + token);
         System.out.flush();
      } catch (Throwable var8) {
         var8.printStackTrace(System.err);
         System.exit(1);
      }
   }

   private static String randomToken() {
      byte[] bytes = new byte[24];
      new SecureRandom().nextBytes(bytes);
      return HexFormat.of().formatHex(bytes);
   }
}
