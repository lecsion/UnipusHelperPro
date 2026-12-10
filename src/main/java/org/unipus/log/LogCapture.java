package org.unipus.log;

import org.apache.logging.log4j.core.LogEvent;

public final class LogCapture {
   private LogCapture() {
   }

   public static void addListener(LogCapture.LogListener listener) {
      BroadcastAppender appender = BroadcastAppender.getInstance();
      if (appender != null) {
         appender.addListener(listener);
      }
   }

   public static void removeListener(LogCapture.LogListener listener) {
      BroadcastAppender appender = BroadcastAppender.getInstance();
      if (appender != null) {
         appender.removeListener(listener);
      }
   }

   public interface LogListener {
      void onEvent(LogEvent var1);
   }
}
