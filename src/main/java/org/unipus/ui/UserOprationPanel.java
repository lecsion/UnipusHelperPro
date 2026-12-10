package org.unipus.ui;

import java.util.List;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.unipus.web.response.CourseListResponse;

public class UserOprationPanel extends JPanel {
   public void initChooseCoursePanel(List<CourseListResponse.Course> courses, ChooseCoursePanel.ConfirmListener listener) {
      ChooseCoursePanel chooseCoursePanel = new ChooseCoursePanel(courses, listener);
      SwingUtilities.invokeLater(() -> {
         this.removeAll();
         this.add(chooseCoursePanel);
         this.revalidate();
         this.repaint();
      });
   }
}
