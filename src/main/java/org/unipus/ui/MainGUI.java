package org.unipus.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.util.Objects;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.ButtonGroup;
import javax.swing.InputMap;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JRootPane;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import org.unipus.ui.theme.DarkTheme;
import org.unipus.ui.theme.LightTheme;

public class MainGUI {
   private static MainGUI mainGUI = null;
   private JFrame frame;
   public static LookAndFeel FLATLAF_LIGHT = new FlatLightLaf();
   public static LookAndFeel FLATLAF_DARK = new FlatDarkLaf();
   public static LookAndFeel FLATLAF_INTELLIJ = new FlatIntelliJLaf();
   public static LookAndFeel LIGHT_THEME = new LightTheme();
   public static LookAndFeel DARK_THEME = new DarkTheme();
   private JFrame debugFrame;
   private JTabbedPane debugTabs;
   private LogPanel logPanel;
   private NetworkActivityPanel networkPanel;

   public void setup(LookAndFeel theme) {
      try {
         UIManager.setLookAndFeel(theme);
      } catch (UnsupportedLookAndFeelException var3) {
         throw new RuntimeException(var3);
      }

      this.frame = new JFrame("Unipus Helper Pro");
      this.frame.setDefaultCloseOperation(3);
      this.frame.setSize(720, 480);
      this.frame.setLocationRelativeTo(null);
      this.frame.setIconImage(Toolkit.getDefaultToolkit().getImage(MainGUI.class.getResource("/icon/icon.png")));
   }

   private MainGUI() {
      this.setup(LIGHT_THEME);
      SwingUtilities.invokeLater(() -> {
         this.initMainContent();
         this.initMenus();
         this.initKeyBindings();
         this.frame.setVisible(true);
      });
   }

   private void initMainContent() {
      this.frame.getContentPane().setLayout(new BorderLayout());
      this.frame.getContentPane().add(TaskManagerPanel.getInstance(), "Center");
   }

   private void initDebugWindow() {
      this.logPanel = new LogPanel();
      this.networkPanel = new NetworkActivityPanel();
      this.debugTabs = new JTabbedPane(1);
      this.debugTabs.addTab("日志", this.logPanel);
      this.debugTabs.addTab("网络", this.networkPanel);
      this.debugFrame = new JFrame("调试");
      this.debugFrame.setDefaultCloseOperation(1);
      this.debugFrame.getContentPane().add(this.debugTabs, "Center");
      this.debugFrame.setSize(1100, 750);
      this.debugFrame.setLocationRelativeTo(this.frame);
   }

   public void setTheme(LookAndFeel theme) {
      try {
         UIManager.setLookAndFeel(theme);

         for (Window w : Window.getWindows()) {
            SwingUtilities.updateComponentTreeUI(w);
         }

         TaskManagerPanel.getInstance().applyThemeFromUI();
      } catch (UnsupportedLookAndFeelException var6) {
         throw new RuntimeException(var6);
      }
   }

   private void initMenus() {
      JMenuBar menuBar = new JMenuBar();
      JMenu settingsMenu = new JMenu("设置");
      JMenu appearanceSub = new JMenu("外观");
      JRadioButtonMenuItem lightItem = new JRadioButtonMenuItem("浅色模式", true);
      JRadioButtonMenuItem darkItem = new JRadioButtonMenuItem("深色模式");
      ButtonGroup themeGroup = new ButtonGroup();
      themeGroup.add(lightItem);
      themeGroup.add(darkItem);
      lightItem.addActionListener(e -> this.setTheme(LIGHT_THEME));
      darkItem.addActionListener(e -> this.setTheme(DARK_THEME));
      appearanceSub.add((JMenuItem)lightItem);
      appearanceSub.add((JMenuItem)darkItem);
      settingsMenu.add((JMenuItem)appearanceSub);
      JMenu debugMenu = new JMenu("调试");
      JMenuItem logItem = new JMenuItem("日志 (F6)");
      JMenuItem netItem = new JMenuItem("网络 (F12)");
      JMenuItem reportItem = new JMenuItem("生成报告");
      logItem.addActionListener(e -> this.showDebugWindow(0));
      netItem.addActionListener(e -> this.showDebugWindow(1));
      reportItem.addActionListener(e -> ReportDialog.showReportDialog(this.frame));
      debugMenu.add(logItem);
      debugMenu.add(netItem);
      debugMenu.addSeparator();
      debugMenu.add(reportItem);
      menuBar.add(settingsMenu);
      menuBar.add(debugMenu);
      this.frame.setJMenuBar(menuBar);
   }

   private void initKeyBindings() {
      JRootPane root = this.frame.getRootPane();
      InputMap im = root.getInputMap(2);
      ActionMap am = root.getActionMap();
      im.put(KeyStroke.getKeyStroke("F6"), "showLogs");
      am.put("showLogs", new AbstractAction() {
         {
            Objects.requireNonNull(MainGUI.this);
         }

         @Override
         public void actionPerformed(ActionEvent e) {
            MainGUI.this.showDebugWindow(0);
         }
      });
      im.put(KeyStroke.getKeyStroke("F12"), "showNetwork");
      am.put("showNetwork", new AbstractAction() {
         {
            Objects.requireNonNull(MainGUI.this);
         }

         @Override
         public void actionPerformed(ActionEvent e) {
            MainGUI.this.showDebugWindow(1);
         }
      });
   }

   private void showDebugWindow(int tabIndex) {
      if (this.debugFrame == null) {
         this.initDebugWindow();
      }

      if (this.debugFrame != null) {
         if (tabIndex >= 0 && tabIndex < this.debugTabs.getTabCount()) {
            this.debugTabs.setSelectedIndex(tabIndex);
         }

         if (!this.debugFrame.isVisible()) {
            this.tryPlaceDebugRightOfMain();
            this.debugFrame.setVisible(true);
         }

         this.debugFrame.toFront();
         this.debugFrame.requestFocus();
      }
   }

   private void tryPlaceDebugRightOfMain() {
      if (this.frame != null && this.debugFrame != null) {
         Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
         int desiredX = this.frame.getX() + this.frame.getWidth() + 12;
         int desiredY = this.frame.getY();
         int w = this.debugFrame.getWidth();
         int h = this.debugFrame.getHeight();
         if (desiredX + w <= screen.x + screen.width) {
            this.debugFrame.setLocation(desiredX, Math.max(screen.y, desiredY));
         } else if (this.frame.getX() - 12 - w >= screen.x) {
            this.debugFrame.setLocation(this.frame.getX() - 12 - w, Math.max(screen.y, desiredY));
         } else {
            this.debugFrame.setLocationRelativeTo(this.frame);
         }
      }
   }

   public void warnPopup(String message, String title) {
      JOptionPane.showMessageDialog(this.frame, message, title, 2);
   }

   public void infoPopup(String message, String title) {
      JOptionPane.showMessageDialog(this.frame, message, title, 1);
   }

   public static synchronized MainGUI getInstance() {
      if (mainGUI == null) {
         mainGUI = new MainGUI();
      }

      return mainGUI;
   }
}
