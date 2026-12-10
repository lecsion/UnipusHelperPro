package org.unipus.log;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;

public final class LoggingSetup {
   private static final Logger LOGGER = LogManager.getLogger(LoggingSetup.class);
   private static boolean installed;

   private LoggingSetup() {
   }

   public static synchronized void install() {
      if (!installed) {
         try {
            LoggerContext ctx = (LoggerContext)LogManager.getContext(LoggingSetup.class.getClassLoader(), false);
            Configuration config = ctx.getConfiguration();
            if (config.getAppenders().get("GuiAppender") == null) {
               BroadcastAppender appender = BroadcastAppender.createAndStart("GuiAppender", 5000, null, null);
               config.addAppender(appender);
               LoggerConfig root = config.getRootLogger();
               root.addAppender(appender, Level.TRACE, null);
               ctx.updateLoggers();
            }

            installed = true;
         } catch (Throwable var4) {
            LOGGER.error("Failed to initialize broadcast log appender", var4);
         }
      }
   }
}
