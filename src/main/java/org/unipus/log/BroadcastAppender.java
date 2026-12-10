package org.unipus.log;

import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.Layout;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.config.plugins.Plugin;
import org.apache.logging.log4j.core.config.plugins.PluginAttribute;
import org.apache.logging.log4j.core.config.plugins.PluginElement;
import org.apache.logging.log4j.core.config.plugins.PluginFactory;
import org.apache.logging.log4j.core.layout.PatternLayout;

@Plugin(
   name = "BroadcastAppender",
   category = "Core",
   elementType = "appender",
   printObject = true
)
public final class BroadcastAppender extends AbstractAppender {
   private static volatile BroadcastAppender instance;
   private final ReadWriteLock lock = new ReentrantReadWriteLock();
   private final List<LogCapture.LogListener> listeners = new CopyOnWriteArrayList<>();
   private final Deque<LogEvent> history = new ArrayDeque<>();
   private final int historyCapacity;

   private BroadcastAppender(
      String name, Filter filter, Layout<? extends Serializable> layout, boolean ignoreExceptions, Property[] properties, int historyCapacity
   ) {
      super(name, filter, layout, ignoreExceptions, properties);
      this.historyCapacity = historyCapacity;
      instance = this;
   }

   @PluginFactory
   public static BroadcastAppender createAppender(
      @PluginAttribute("name") String name,
      @PluginAttribute("historyCapacity") Integer historyCapacity,
      @PluginElement("Layout") Layout<? extends Serializable> layout,
      @PluginElement("Filter") Filter filter
   ) {
      if (name == null) {
         LOGGER.error("No name provided for BroadcastAppender");
         return null;
      } else {
         if (layout == null) {
            layout = PatternLayout.createDefaultLayout();
         }

         int capacity = historyCapacity != null && historyCapacity > 0 ? historyCapacity : 5000;
         return new BroadcastAppender(name, filter, layout, true, null, capacity);
      }
   }

   public static BroadcastAppender createAndStart(String name, Integer historyCapacity, Layout<? extends Serializable> layout, Filter filter) {
      if (name == null || name.isEmpty()) {
         name = "GuiAppender";
      }

      if (layout == null) {
         layout = PatternLayout.createDefaultLayout();
      }

      int capacity = historyCapacity != null && historyCapacity > 0 ? historyCapacity : 5000;
      BroadcastAppender appender = new BroadcastAppender(name, filter, layout, true, null, capacity);
      appender.start();
      return appender;
   }

   public static BroadcastAppender getInstance() {
      return instance;
   }

   @Override
   public void append(LogEvent event) {
      LogEvent logEvent = event.toImmutable();
      this.lock.writeLock().lock();

      try {
         if (this.history.size() >= this.historyCapacity) {
            this.history.removeFirst();
         }

         this.history.addLast(logEvent);
      } finally {
         this.lock.writeLock().unlock();
      }

      for (LogCapture.LogListener listener : this.listeners) {
         listener.onEvent(logEvent);
      }
   }

   public void addListener(LogCapture.LogListener listener) {
      this.listeners.add(listener);
      this.lock.readLock().lock();

      List<LogEvent> snapshot;
      try {
         snapshot = new ArrayList<>(this.history);
      } finally {
         this.lock.readLock().unlock();
      }

      for (LogEvent event : snapshot) {
         listener.onEvent(event);
      }
   }

   public void removeListener(LogCapture.LogListener listener) {
      this.listeners.remove(listener);
   }

   public List<LogEvent> getAllLogs() {
      this.lock.readLock().lock();

      ArrayList var1;
      try {
         var1 = new ArrayList<>(this.history);
      } finally {
         this.lock.readLock().unlock();
      }

      return var1;
   }
}
