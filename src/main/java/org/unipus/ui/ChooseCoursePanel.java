package org.unipus.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.List;
import java.util.Objects;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import org.unipus.web.response.CourseListResponse;

public class ChooseCoursePanel extends JPanel {
   private final JList<CourseListResponse.Course> courseList;
   private final DefaultListModel<CourseListResponse.Course> courseListModel;
   private final JList<CourseListResponse.CourseResource> resourceList;
   private final DefaultListModel<CourseListResponse.CourseResource> resourceListModel;
   private final JButton confirmButton;
   private final JSplitPane splitPane;
   private CourseListResponse.Course selectedCourse;
   private CourseListResponse.CourseResource selectedResource;

   public ChooseCoursePanel(List<CourseListResponse.Course> courses, ChooseCoursePanel.ConfirmListener listener) {
      this.setLayout(new BorderLayout());
      this.courseListModel = new DefaultListModel<>();

      for (CourseListResponse.Course c : courses) {
         this.courseListModel.addElement(c);
      }

      this.courseList = new JList<>(this.courseListModel);
      this.courseList.setSelectionMode(0);
      this.courseList.setCellRenderer(new DefaultListCellRenderer() {
         {
            Objects.requireNonNull(ChooseCoursePanel.this);
         }

         @Override
         public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof CourseListResponse.Course) {
               this.setText(((CourseListResponse.Course)value).getName());
            }

            return this;
         }
      });
      this.resourceListModel = new DefaultListModel<>();
      this.resourceList = new JList<>(this.resourceListModel);
      this.resourceList.setSelectionMode(0);
      this.resourceList.setCellRenderer(new DefaultListCellRenderer() {
         {
            Objects.requireNonNull(ChooseCoursePanel.this);
         }

         @Override
         public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof CourseListResponse.CourseResource) {
               this.setText(((CourseListResponse.CourseResource)value).getName());
            }

            return this;
         }
      });
      this.splitPane = new JSplitPane(1, new JScrollPane(this.courseList), new JScrollPane(this.resourceList));
      this.splitPane.setDividerLocation(200);
      this.splitPane.setResizeWeight(0.6);
      this.courseList.addListSelectionListener(e -> {
         if (!e.getValueIsAdjusting()) {
            this.selectedCourse = this.courseList.getSelectedValue();
            this.resourceListModel.clear();
            if (this.selectedCourse != null && this.selectedCourse.getCourseResourceList() != null) {
               for (CourseListResponse.CourseResource r : this.selectedCourse.getCourseResourceList()) {
                  this.resourceListModel.addElement(r);
               }

               SwingUtilities.invokeLater(() -> {
                  this.splitPane.setDividerLocation(75);
                  this.splitPane.setResizeWeight(0.15);
               });
            }
         }
      });
      this.resourceList.addListSelectionListener(e -> {
         if (!e.getValueIsAdjusting()) {
            this.selectedResource = this.resourceList.getSelectedValue();
         }
      });
      this.confirmButton = new JButton("确认选择");
      this.confirmButton.addActionListener(e -> {
         if (this.selectedCourse != null && this.selectedResource != null) {
            listener.onConfirm(this.selectedCourse, this.selectedResource);
         } else {
            JOptionPane.showMessageDialog(this, "请选择课程和教程！", "提示", 2);
         }
      });
      this.add(this.splitPane, "Center");
      this.add(this.confirmButton, "South");
   }

   public interface ConfirmListener {
      void onConfirm(CourseListResponse.Course var1, CourseListResponse.CourseResource var2);
   }
}
