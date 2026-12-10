package org.unipus.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JSeparator;
import javax.swing.SwingUtilities;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import org.unipus.unipus.Task;

public class TaskPanel extends JPanel {
   private final JLabel nameLabel;
   private final JLabel subtitleLabel;
   private final JLabel statusLabel;
   private final JLabel progressLabel;
   private final JProgressBar progressBar;
   private final JButton manageButton;
   private JButton startButton;

   public TaskPanel(Task task, ActionListener manageAction) {
      this.setLayout(new BorderLayout());
      this.setBorder(new EmptyBorder(8, 12, 8, 12));
      JPanel topRow = new JPanel(new BorderLayout());
      topRow.setOpaque(false);
      this.nameLabel = new JLabel(task != null ? task.getName() : "");
      this.nameLabel.setFont(this.nameLabel.getFont().deriveFont(0, 14.0F));
      topRow.add(this.nameLabel, "West");
      JPanel rightGroup = new JPanel(new FlowLayout(2, 8, 0));
      rightGroup.setOpaque(false);
      this.statusLabel = new JLabel();
      this.statusLabel.setFont(this.statusLabel.getFont().deriveFont(0, 12.0F));
      rightGroup.add(this.statusLabel);
      this.startButton = new JButton("启动");
      this.startButton.setFocusable(false);
      this.startButton.setVisible(false);
      this.startButton.setBorder(new TaskPanel.RoundedBorder(8));
      rightGroup.add(this.startButton);
      this.manageButton = new JButton("管理");
      this.manageButton.setFocusable(false);
      if (manageAction != null) {
         this.manageButton.addActionListener(manageAction);
      }

      this.manageButton.setBorder(new TaskPanel.RoundedBorder(8));
      rightGroup.add(this.manageButton);
      topRow.add(rightGroup, "East");
      this.add(topRow, "North");
      JPanel middle = new JPanel(new BorderLayout(8, 6));
      middle.setOpaque(false);
      this.subtitleLabel = new JLabel();
      this.subtitleLabel.setFont(this.subtitleLabel.getFont().deriveFont(0, 12.0F));
      this.subtitleLabel.setForeground(new Color(6710886));
      middle.add(this.subtitleLabel, "North");
      JPanel progressRow = new JPanel(new BorderLayout(8, 0));
      progressRow.setOpaque(false);
      this.progressLabel = new JLabel();
      this.progressLabel.setFont(this.progressLabel.getFont().deriveFont(0, 12.0F));
      progressRow.add(this.progressLabel, "West");
      this.progressBar = new JProgressBar(0, 100);
      this.progressBar.setStringPainted(false);
      this.progressBar.setPreferredSize(new Dimension(200, 12));
      this.progressBar.setForeground(new Color(15895595));
      this.progressBar.setBackground(new Color(15592941));
      progressRow.add(this.progressBar, "Center");
      middle.add(progressRow, "Center");
      this.add(middle, "Center");
      JSeparator sep = new JSeparator(0);
      sep.setForeground(new Color(13421772));
      sep.setPreferredSize(new Dimension(0, 8));
      this.add(sep, "South");
      if (task != null) {
         this.setFromTask(task);
      }
   }

   public void setFromTask(Task task) {
      if (task != null) {
         this.nameLabel.setText(task.getName());
         String uname = task.getUser() != null && task.getUser().getName() != null
            ? task.getUser().getName()
            : (task.getUser() != null ? task.getUser().getUsername() : "");
         String desc = task.getProcessDescription() != null ? task.getProcessDescription() : "";
         String subtitle = "";
         if (!uname.isEmpty()) {
            subtitle = subtitle + uname;
         }

         if (!desc.isEmpty()) {
            if (!subtitle.isEmpty()) {
               subtitle = subtitle + " — ";
            }

            subtitle = subtitle + desc;
         }

         this.subtitleLabel.setText(subtitle);
         Task.Status s = task.getStatus();
         this.statusLabel.setText(s.name());
         this.statusLabel.setForeground(this.statusColor(s));

         for (MouseListener listener : this.statusLabel.getMouseListeners()) {
            this.statusLabel.removeMouseListener(listener);
         }

         this.statusLabel.setCursor(Cursor.getDefaultCursor());
         if (s == Task.Status.NEED_OPERATION) {
            this.statusLabel.setText("<html><u>需要操作</u></html>");
            this.statusLabel.setCursor(Cursor.getPredefinedCursor(12));
            final UserOprationPanel userOprationPanel = new UserOprationPanel();
            switch (task.getUserOpration()) {
               case CHOOSE_COURSE:
                  userOprationPanel.initChooseCoursePanel(task.getCourseList(), (course, resource) -> {
                     task.setCurrentCourse(course);
                     task.setCurrentCourseResource(resource);
                     task.resumeTask();
                     Window window = SwingUtilities.getWindowAncestor(userOprationPanel);
                     if (window instanceof JDialog) {
                        window.dispose();
                     }
                  });
                  this.statusLabel.addMouseListener(new MouseAdapter() {
                     {
                        Objects.requireNonNull(TaskPanel.this);
                     }

                     @Override
                     public void mouseClicked(MouseEvent e) {
                        JDialog dialog = new JDialog((Frame)SwingUtilities.getWindowAncestor(TaskPanel.this), "选择课程与教程", true);
                        dialog.getContentPane().add(userOprationPanel);
                        dialog.pack();
                        dialog.setResizable(false);
                        dialog.setLocationRelativeTo(TaskPanel.this);
                        dialog.setVisible(true);
                     }
                  });
            }
         }

         this.setProgress(task.getTasksCompleted(), task.getTotalTasks());
      }
   }

   private Color statusColor(Task.Status s) {
      if (s == null) {
         return Color.GRAY;
      } else {
         return switch (s) {
            case RUNNING -> new Color(2009643);
            case NEED_OPERATION -> new Color(15902976);
            case PAUSED -> new Color(8947848);
            case COMPLETED -> new Color(2854130);
            case ERROR -> new Color(14233637);
            default -> Color.GRAY;
         };
      }
   }

   public void setProgress(int completed, int total) {
      if (completed < 0) {
         completed = 0;
      }

      if (total < 0) {
         total = 0;
      }

      this.progressLabel.setText(String.format("进度： %d/%d", completed, total));
      int pct = total <= 0 ? 0 : (int)(completed * 100L / total);
      if (pct < 0) {
         pct = 0;
      }

      if (pct > 100) {
         pct = 100;
      }

      this.progressBar.setValue(pct);
      this.repaint();
   }

   public void setNameText(String name) {
      this.nameLabel.setText(name);
   }

   public JButton getManageButton() {
      return this.manageButton;
   }

   public void showStartButton(ActionListener action) {
      this.startButton.setVisible(true);

      for (ActionListener l : this.startButton.getActionListeners()) {
         this.startButton.removeActionListener(l);
      }

      if (action != null) {
         this.startButton.addActionListener(action);
      }

      this.revalidate();
      this.repaint();
   }

   public void hideStartButton() {
      this.startButton.setVisible(false);

      for (ActionListener l : this.startButton.getActionListeners()) {
         this.startButton.removeActionListener(l);
      }

      this.revalidate();
      this.repaint();
   }

   private static class RoundedBorder extends AbstractBorder {
      private final int radius;

      RoundedBorder(int radius) {
         this.radius = radius;
      }

      @Override
      public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
         Graphics2D g2 = (Graphics2D)g.create();
         g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g2.setColor(Color.GRAY);
         g2.drawRoundRect(x, y, width - 1, height - 1, this.radius, this.radius);
         g2.dispose();
      }

      @Override
      public Insets getBorderInsets(Component c) {
         return new Insets(4, 8, 4, 8);
      }

      @Override
      public Insets getBorderInsets(Component c, Insets insets) {
         insets.left = insets.right = 8;
         insets.top = insets.bottom = 4;
         return insets;
      }
   }
}
