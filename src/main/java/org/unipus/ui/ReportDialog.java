package org.unipus.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.unipus.log.Reporter;

public class ReportDialog extends JDialog {
   private JTextField filePathField;
   private JButton browseButton;
   private JButton generateButton;
   private JButton cancelButton;
   private JEditorPane descriptionArea;
   private JProgressBar progressBar;
   private JLabel statusLabel;
   private static final Logger logger = LogManager.getLogger(ReportDialog.class);

   public ReportDialog(JFrame parent) {
      super(parent, "生成报告", true);
      this.initComponents();
      this.layoutComponents();
      this.initListeners();
      this.setSize(600, 450);
      this.setLocationRelativeTo(parent);
      this.setResizable(false);
   }

   private void initComponents() {
      this.descriptionArea = new JEditorPane();
      this.descriptionArea.setContentType("text/html");
      this.descriptionArea
         .setText(
            "<html><body style='font-size: 12px; margin: 0; padding: 0;'>\n<p style='margin-top: 0;'>生成一份报告，用于开发者调试以及问题排查。将生成一个zip压缩包。<br>\n程序内部对手机号和姓名以及其他敏感信息进行了替换处理，但仍建议您在发送报告前自行检查内容，确保不包含任何隐私信息。</p>\n<p>请尽量使用邮箱的方式向开发者发送报告，以免将个人信息公布于众。</p>\n<p>向开发者报告时，请在Github Issues中创建一个新的Issue，并将报告文件作为附件通过邮箱发送到 <b>1362105606@qq.com</b>.<br>\n感谢您为开源社区做出的贡献！</p>\n</body></html>"
         );
      this.descriptionArea.setEditable(false);
      this.descriptionArea.setFocusable(false);
      this.descriptionArea.setHighlighter(null);
      this.descriptionArea.setBackground(UIManager.getColor("Panel.background"));
      this.descriptionArea.setBorder(new EmptyBorder(5, 5, 5, 5));
      this.descriptionArea.setCaretPosition(0);
      this.filePathField = new JTextField();
      this.filePathField.setText(this.getDefaultFilePath());
      this.browseButton = new JButton("浏览...");
      this.progressBar = new JProgressBar();
      this.progressBar.setStringPainted(true);
      this.progressBar.setVisible(false);
      this.statusLabel = new JLabel(" ");
      this.statusLabel.setForeground(Color.GRAY);
      this.generateButton = new JButton("生成报告");
      this.generateButton.setPreferredSize(new Dimension(100, 30));
      this.cancelButton = new JButton("取消");
      this.cancelButton.setPreferredSize(new Dimension(100, 30));
   }

   private void layoutComponents() {
      this.setLayout(new BorderLayout(10, 10));
      JScrollPane descScrollPane = new JScrollPane(this.descriptionArea);
      descScrollPane.setPreferredSize(new Dimension(580, 150));
      descScrollPane.setBorder(BorderFactory.createTitledBorder("报告说明"));
      SwingUtilities.invokeLater(() -> {
         descScrollPane.getVerticalScrollBar().setValue(0);
         descScrollPane.getHorizontalScrollBar().setValue(0);
      });
      JPanel optionsPanel = new JPanel();
      optionsPanel.setLayout(new BoxLayout(optionsPanel, 1));
      optionsPanel.setBorder(BorderFactory.createTitledBorder("导出选项"));
      JPanel filePathPanel = new JPanel(new BorderLayout(5, 0));
      filePathPanel.setBorder(new EmptyBorder(5, 10, 5, 10));
      JLabel pathLabel = new JLabel("保存位置：");
      filePathPanel.add(pathLabel, "West");
      filePathPanel.add(this.filePathField, "Center");
      filePathPanel.add(this.browseButton, "East");
      JPanel checkBoxPanel = new JPanel(new FlowLayout(0, 15, 5));
      checkBoxPanel.setBorder(new EmptyBorder(5, 10, 5, 10));
      JPanel statusPanel = new JPanel(new BorderLayout(5, 5));
      statusPanel.setBorder(new EmptyBorder(5, 10, 5, 10));
      statusPanel.add(this.statusLabel, "North");
      statusPanel.add(this.progressBar, "Center");
      optionsPanel.add(filePathPanel);
      optionsPanel.add(checkBoxPanel);
      optionsPanel.add(statusPanel);
      JPanel buttonPanel = new JPanel(new FlowLayout(2, 10, 10));
      buttonPanel.add(this.generateButton);
      buttonPanel.add(this.cancelButton);
      JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
      mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
      mainPanel.add(descScrollPane, "North");
      mainPanel.add(optionsPanel, "Center");
      this.add(mainPanel, "Center");
      this.add(buttonPanel, "South");
   }

   private void initListeners() {
      this.browseButton.addActionListener(e -> {
         JFileChooser fileChooser = new JFileChooser();
         fileChooser.setSelectedFile(new File(this.getDefaultFilePath()));
         if (fileChooser.showSaveDialog(this) == 0) {
            this.filePathField.setText(fileChooser.getSelectedFile().getAbsolutePath());
         }
      });
      this.generateButton.addActionListener(e -> {
         try {
            Reporter.generateAndSaveReports(this.filePathField.getText());
            logger.info("Report generated at {}", this.filePathField.getText());
            JOptionPane.showMessageDialog(this, "报告已成功生成并保存到:\n" + this.filePathField.getText(), "成功", 1);
            this.dispose();
         } catch (IOException var3) {
            logger.error("Failed to save log file : ", (Throwable)var3);
            JOptionPane.showMessageDialog(this, "保存文件时出错: " + var3.getMessage(), "错误", 0);
         }
      });
      this.cancelButton.addActionListener(e -> this.dispose());
   }

   private String getDefaultFilePath() {
      String userHome = System.getProperty("user.dir");
      String fileName = "unipus_report_" + System.currentTimeMillis() + ".zip";
      return new File(userHome, fileName).getAbsolutePath();
   }

   public static void showReportDialog(JFrame frame) {
      SwingUtilities.invokeLater(() -> {
         ReportDialog dialog = new ReportDialog(frame);
         dialog.setVisible(true);
      });
   }
}
