package org.unipus.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.Dialog.ModalityType;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.unipus.exceptions.LoginException;
import org.unipus.exceptions.TaskInitFailedException;
import org.unipus.unipus.Task;
import org.unipus.unipus.TaskManager;

public class TaskManagerPanel extends JPanel {
   private static final Logger log = LogManager.getLogger(TaskManagerPanel.class);
   private final JPanel listPanel;
   private final JScrollPane scrollPane;
   private final Map<String, TaskPanel> panels = new LinkedHashMap<>();
   private static TaskManagerPanel taskManagerPanel = null;
   private final JPanel centerCards;
   private static final String CARD_LIST = "LIST";
   private static final String CARD_EMPTY = "EMPTY";
   private final JButton addTaskButton;
   private final JPanel emptyPanel;
   private final JPanel southPanel;

   public static synchronized TaskManagerPanel getInstance() {
      if (taskManagerPanel == null) {
         taskManagerPanel = new TaskManagerPanel();
      }

      return taskManagerPanel;
   }

   private TaskManagerPanel() {
      this.setLayout(new BorderLayout());
      Color bg = UIManager.getColor("Panel.background");
      this.listPanel = new JPanel();
      this.listPanel.setLayout(new BoxLayout(this.listPanel, 1));
      this.listPanel.setBackground(bg);
      this.scrollPane = new JScrollPane(this.listPanel);
      this.scrollPane.setBorder(null);
      this.centerCards = new JPanel(new CardLayout());
      this.centerCards.add(this.scrollPane, "LIST");
      this.emptyPanel = new JPanel(new GridBagLayout());
      this.emptyPanel.setBackground(bg);
      JButton emptyAdd = new JButton("添加任务");
      emptyAdd.addActionListener(e -> this.openLoginDialog());
      JLabel emptyLabel = new JLabel("当前还没有任务，请");
      emptyLabel.setBorder(new EmptyBorder(0, 10, 0, 10));
      this.emptyPanel.add(emptyLabel);
      this.emptyPanel.add(emptyAdd);
      this.centerCards.add(this.emptyPanel, "EMPTY");
      this.add(this.centerCards, "Center");
      this.addTaskButton = new JButton("添加任务");
      this.addTaskButton.addActionListener(e -> this.openLoginDialog());
      this.addTaskButton.setVisible(false);
      this.southPanel = new JPanel(new FlowLayout(2));
      this.southPanel.setBackground(bg);
      this.southPanel.add(this.addTaskButton);
      this.add(this.southPanel, "South");
      TaskManager tm = TaskManager.getInstance();
      tm.addListener(new TaskManager.Listener() {
         {
            Objects.requireNonNull(TaskManagerPanel.this);
         }

         @Override
         public void onTaskAdded(Task task) {
            SwingUtilities.invokeLater(() -> TaskManagerPanel.this.addTask(task));
         }

         @Override
         public void onTaskRemoved(String taskId) {
            SwingUtilities.invokeLater(() -> TaskManagerPanel.this.removeTask(taskId));
         }

         @Override
         public void onTaskUpdated(Task task) {
            SwingUtilities.invokeLater(() -> TaskManagerPanel.this.updateTask(task));
         }

         @Override
         public void onAllCleared() {
            SwingUtilities.invokeLater(() -> TaskManagerPanel.this.clearAll());
         }

         @Override
         public void onExceptionOccurred(String taskId, Throwable ex) {
            SwingUtilities.invokeLater(() -> {
               try {
                  String title = "任务异常";
                  String sb = "任务 " + taskId + " 发生未捕获异常\n" + ex.toString() + "\n\n任务已停止。";
                  JOptionPane.showMessageDialog(null, sb, title, 0);
               } catch (Exception var4) {
               }
            });
         }

         @Override
         public void onWarningOccurred(String taskId, String warning) {
            SwingUtilities.invokeLater(() -> {
               try {
                  String title = "警告";
                  String sb = "任务 " + taskId + " 发生意料外的情况：\n" + warning;
                  JOptionPane.showMessageDialog(null, sb, title, 2);
               } catch (Exception var4) {
               }
            });
         }
      });

      for (Task t : tm.getAllTasks()) {
         this.addTask(t);
      }

      this.updateViewState();
   }

   public void applyThemeFromUI() {
      Color bg = UIManager.getColor("Panel.background");
      this.listPanel.setBackground(bg);
      this.emptyPanel.setBackground(bg);
      this.southPanel.setBackground(bg);
      this.revalidate();
      this.repaint();
   }

   private void updateViewState() {
      CardLayout cl = (CardLayout)this.centerCards.getLayout();
      if (this.panels.isEmpty()) {
         cl.show(this.centerCards, "EMPTY");
         this.addTaskButton.setVisible(false);
      } else {
         cl.show(this.centerCards, "LIST");
         this.addTaskButton.setVisible(true);
      }

      this.revalidate();
      this.repaint();
   }

   private void openLoginDialog() {
      Window owner = SwingUtilities.getWindowAncestor(this);
      JDialog dialog = new JDialog(owner, "登录并添加任务", ModalityType.APPLICATION_MODAL);
      LoginPanel loginPanel = new LoginPanel();
      loginPanel.addLoginListener(e -> {
         String username = loginPanel.getUsername();
         String password = loginPanel.getPassword();

         try {
            TaskManager.getInstance().createAndAddTask("task-" + username, username, password);
         } catch (LoginException var6) {
            JOptionPane.showMessageDialog(dialog, "登录失败，请检查账号密码", "登录失败", 0);
         } catch (TaskInitFailedException var7) {
            JOptionPane.showMessageDialog(dialog, "任务初始化失败", "错误", 0);
         }

         dialog.dispose();
      });
      loginPanel.addCancelListener(e -> dialog.dispose());
      dialog.setContentPane(loginPanel);
      dialog.pack();
      dialog.setLocationRelativeTo(owner);
      dialog.setVisible(true);
   }

   public void addTask(Task task) {
      if (task != null && task.getTaskId() != null) {
         if (!this.panels.containsKey(task.getTaskId())) {
            TaskPanel tp = new TaskPanel(task, e -> this.showManageMenu(task));
            tp.setAlignmentX(0.0F);
            Dimension pref = tp.getPreferredSize();
            tp.setMaximumSize(new Dimension(Integer.MAX_VALUE, pref.height));
            this.panels.put(task.getTaskId(), tp);
            tp.showStartButton(e -> {
               boolean ok = TaskManager.getInstance().startTask(task.getTaskId());
               if (ok) {
                  tp.hideStartButton();
               }
            });
            this.listPanel.add(tp);
            this.listPanel.add(Box.createRigidArea(new Dimension(0, 8)));
            this.updateViewState();
         }
      }
   }

   private void showManageMenu(final Task task) {
      if (task != null) {
         Window owner = SwingUtilities.getWindowAncestor(this);
         final JDialog dialog = new JDialog(owner, "任务详情与管理", ModalityType.APPLICATION_MODAL);
         JPanel content = new JPanel(new BorderLayout(12, 12));
         content.setBorder(new EmptyBorder(12, 16, 12, 16));
         JPanel details = new JPanel(new GridBagLayout());
         GridBagConstraints gbc = new GridBagConstraints();
         gbc.insets = new Insets(4, 4, 4, 4);
         gbc.anchor = 17;
         gbc.fill = 2;
         gbc.weightx = 0.0;
         JLabel idValue = new JLabel(task.getTaskId());
         JLabel nameValue = new JLabel(task.getName());
         JLabel statusValue = new JLabel(task.getStatus() != null ? task.getStatus().name() : "");
         JLabel progressValue = new JLabel(task.getTasksCompleted() + "/" + task.getTotalTasks() + " (" + task.getProgressPercent() + "%)");
         String userStr = "";
         if (task.getUser() != null) {
            String uname = task.getUser().getUsername() != null ? task.getUser().getUsername() : "";
            String real = task.getUser().getName() != null ? task.getUser().getName() : "";
            String sch = task.getUser().getSchoolName() != null ? task.getUser().getSchoolName() : "";
            userStr = String.join(" ", uname, real.isEmpty() ? "" : "/ " + real, sch.isEmpty() ? "" : "/ " + sch).trim();
         }

         JLabel userValue = new JLabel(userStr);
         JLabel descValue = new JLabel(task.getProcessDescription() != null ? task.getProcessDescription() : "");
         int row = 0;
         addDetailRow(details, gbc, row++, "任务 ID:", idValue);
         addDetailRow(details, gbc, row++, "名称:", nameValue);
         addDetailRow(details, gbc, row++, "状态:", statusValue);
         addDetailRow(details, gbc, row++, "进度:", progressValue);
         addDetailRow(details, gbc, row++, "用户:", userValue);
         addDetailRow(details, gbc, row++, "描述:", descValue);
         content.add(details, "Center");
         JButton stopBtn = new JButton("停止任务");
         stopBtn.setForeground(Color.WHITE);
         stopBtn.setBackground(new Color(14233637));
         stopBtn.setOpaque(true);
         stopBtn.setBorderPainted(false);
         JButton pauseResumeBtn = new JButton();
         JButton removeBtn = new JButton("移除");
         JButton cancelBtn = new JButton("取消");
         final Runnable refresh = () -> {
            Task current = TaskManager.getInstance().getTask(task.getTaskId());
            if (current == null) {
               statusValue.setText("已移除");
               pauseResumeBtn.setEnabled(false);
               stopBtn.setEnabled(false);
               removeBtn.setEnabled(false);
            } else {
               statusValue.setText(current.getStatus() != null ? current.getStatus().name() : "");
               progressValue.setText(current.getTasksCompleted() + "/" + current.getTotalTasks() + " (" + current.getProgressPercent() + "%)");
               descValue.setText(current.getProcessDescription() != null ? current.getProcessDescription() : "");
               Task.Status s = current.getStatus();
               boolean canResume = s == Task.Status.PAUSED || s == Task.Status.NEED_OPERATION || s == Task.Status.WAITING;
               boolean canPause = s == Task.Status.RUNNING;
               boolean canStart = s == Task.Status.READY;
               if (canPause) {
                  pauseResumeBtn.setText("暂停");
                  pauseResumeBtn.setEnabled(true);
               } else if (canStart) {
                  pauseResumeBtn.setText("启动");
                  pauseResumeBtn.setEnabled(true);
               } else if (canResume) {
                  pauseResumeBtn.setText("恢复");
                  pauseResumeBtn.setEnabled(true);
               } else {
                  pauseResumeBtn.setText("恢复");
                  pauseResumeBtn.setEnabled(false);
               }

               stopBtn.setEnabled(s == Task.Status.RUNNING || s == Task.Status.NEED_OPERATION || s == Task.Status.WAITING);
            }
         };
         pauseResumeBtn.addActionListener(e -> {
            Task current = TaskManager.getInstance().getTask(task.getTaskId());
            if (current != null) {
               Task.Status s = current.getStatus();

               try {
                  if (s == Task.Status.RUNNING) {
                     TaskManager.getInstance().suspendTask(current.getTaskId());
                  } else if (s == Task.Status.READY) {
                     TaskManager.getInstance().startTask(current.getTaskId());
                  } else if (s == Task.Status.PAUSED || s == Task.Status.NEED_OPERATION || s == Task.Status.WAITING) {
                     current.resumeTask();
                  }
               } catch (Exception var7x) {
                  log.error("Pause/Resume/Start failed for task {}", current.getTaskId(), var7x);
                  JOptionPane.showMessageDialog(dialog, "操作失败：" + var7x.getMessage(), "错误", 0);
               }

               refresh.run();
            }
         });
         stopBtn.addActionListener(e -> {
            int c = JOptionPane.showConfirmDialog(dialog, "确定要停止该任务吗？", "确认停止", 0);
            if (c == 0) {
               boolean ok = TaskManager.getInstance().stopTask(task.getTaskId());
               if (!ok) {
                  JOptionPane.showMessageDialog(dialog, "未能停止任务或任务已不在运行。", "提示", 1);
               }

               refresh.run();
            }
         });
         removeBtn.addActionListener(e -> {
            int c = JOptionPane.showConfirmDialog(dialog, "确定移除该任务？（若在运行将先尝试停止）", "确认移除", 0);
            if (c == 0) {
               boolean ok = TaskManager.getInstance().removeTask(task.getTaskId());
               log.info("Task {} removed by user via details dialog: {}", task.getTaskId(), ok);
               dialog.dispose();
            }
         });
         cancelBtn.addActionListener(e -> dialog.dispose());
         JPanel left = new JPanel(new FlowLayout(0));
         left.add(stopBtn);
         JPanel right = new JPanel(new FlowLayout(2));
         right.add(pauseResumeBtn);
         right.add(removeBtn);
         right.add(cancelBtn);
         JPanel south = new JPanel(new BorderLayout());
         south.add(left, "West");
         south.add(right, "East");
         content.add(south, "South");
         final TaskManager.Listener tmpListener = new TaskManager.Listener() {
            {
               Objects.requireNonNull(TaskManagerPanel.this);
            }

            @Override
            public void onTaskAdded(Task t) {
            }

            @Override
            public void onTaskRemoved(String taskId) {
               if (task.getTaskId().equals(taskId)) {
                  SwingUtilities.invokeLater(dialog::dispose);
               }
            }

            @Override
            public void onTaskUpdated(Task t) {
               if (t != null && task.getTaskId().equals(t.getTaskId())) {
                  SwingUtilities.invokeLater(refresh);
               }
            }

            @Override
            public void onAllCleared() {
               SwingUtilities.invokeLater(dialog::dispose);
            }

            @Override
            public void onExceptionOccurred(String taskId, Throwable ex) {
               if (task.getTaskId().equals(taskId)) {
                  SwingUtilities.invokeLater(refresh);
               }
            }

            @Override
            public void onWarningOccurred(String taskId, String ex) {
               if (task.getTaskId().equals(taskId)) {
                  SwingUtilities.invokeLater(refresh);
               }
            }
         };
         TaskManager.getInstance().addListener(tmpListener);
         dialog.addWindowListener(new WindowAdapter() {
            {
               Objects.requireNonNull(TaskManagerPanel.this);
            }

            @Override
            public void windowClosed(WindowEvent e) {
               TaskManager.getInstance().removeListener(tmpListener);
            }

            @Override
            public void windowClosing(WindowEvent e) {
               TaskManager.getInstance().removeListener(tmpListener);
            }
         });
         dialog.setContentPane(content);
         dialog.pack();
         dialog.setMinimumSize(new Dimension(Math.max(dialog.getWidth(), 520), dialog.getHeight()));
         dialog.setLocationRelativeTo(owner);
         refresh.run();
         dialog.setVisible(true);
      }
   }

   private static void addDetailRow(JPanel details, GridBagConstraints base, int row, String label, JComponent comp) {
      GridBagConstraints g1 = (GridBagConstraints)base.clone();
      g1.gridx = 0;
      g1.gridy = row;
      g1.weightx = 0.0;
      g1.gridwidth = 1;
      g1.fill = 0;
      JLabel l = new JLabel(label);
      l.setForeground(new Color(5592405));
      details.add(l, g1);
      GridBagConstraints g2 = (GridBagConstraints)base.clone();
      g2.gridx = 1;
      g2.gridy = row;
      g2.weightx = 1.0;
      g2.gridwidth = 1;
      g2.fill = 2;
      details.add(comp, g2);
   }

   public void removeTask(String id) {
      if (id != null) {
         TaskPanel tp = this.panels.remove(id);
         if (tp != null) {
            this.rebuildList();
         }

         this.updateViewState();
      }
   }

   private void rebuildList() {
      this.listPanel.removeAll();

      for (TaskPanel tp : this.panels.values()) {
         tp.setAlignmentX(0.0F);
         Dimension pref = tp.getPreferredSize();
         tp.setMaximumSize(new Dimension(Integer.MAX_VALUE, pref.height));
         this.listPanel.add(tp);
         this.listPanel.add(Box.createRigidArea(new Dimension(0, 8)));
      }

      this.revalidate();
      this.repaint();
   }

   public void updateTask(Task task) {
      if (task != null && task.getTaskId() != null) {
         TaskPanel tp = this.panels.get(task.getTaskId());
         if (tp != null) {
            tp.setFromTask(task);
            if (task.getStatus() == Task.Status.READY) {
               tp.showStartButton(e -> {
                  boolean ok = TaskManager.getInstance().startTask(task.getTaskId());
                  if (ok) {
                     tp.hideStartButton();
                  }
               });
            } else {
               tp.hideStartButton();
            }
         }
      }
   }

   public void clearAll() {
      this.panels.clear();
      this.listPanel.removeAll();
      this.updateViewState();
   }

   public void warnPopup() {
      this.warnPopup("警告", "发生警告，请检查日志或任务详情。");
   }

   public void warnPopup(String message) {
      this.warnPopup("警告", message);
   }

   public void warnPopup(String title, String message) {
      this.showMessageDialog(title, message, 2);
   }

   public void infoPopup(String message) {
      this.infoPopup("提示", message);
   }

   public void infoPopup(String title, String message) {
      this.showMessageDialog(title, message, 1);
   }

   private void showMessageDialog(String title, String message, int messageType) {
      Runnable r = () -> {
         Window owner = SwingUtilities.getWindowAncestor(this);
         JOptionPane.showMessageDialog(owner, message, title, messageType);
      };
      if (SwingUtilities.isEventDispatchThread()) {
         r.run();
      } else {
         SwingUtilities.invokeLater(r);
      }
   }
}
