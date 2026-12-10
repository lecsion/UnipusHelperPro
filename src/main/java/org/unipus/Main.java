package org.unipus;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.unipus.log.LoggingSetup;
import org.unipus.ui.MainGUI;

public class Main {
   private static final Logger LOGGER = LogManager.getLogger(Main.class);

   public static void main(String[] args) {
      LOGGER.info("Application starting...");
      LoggingSetup.install();
      start();
   }

   public static void start() {
      MainGUI.getInstance();
   }
}
