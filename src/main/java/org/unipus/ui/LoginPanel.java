package org.unipus.ui;

import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.util.Objects;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRootPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class LoginPanel extends JPanel {
   private JTextField usernameField;
   private JPasswordField passwordField;
   private JButton loginButton;
   private JButton cancelButton;
   private JCheckBox rememberMe;
   private JCheckBox showPassword;
   private JLabel statusLabel;
   private char defaultEchoChar;
   private static final String PREF_KEY_REMEMBER = "remember_username";
   private static final String PREF_KEY_USERNAME = "saved_username";
   private final Preferences prefs = Preferences.userNodeForPackage(LoginPanel.class);

   public LoginPanel() {
      this.setupUI();
      this.loadRememberedCredentials();
      this.setupUsability();
   }

   private void setupUI() {
      this.setLayout(new GridBagLayout());
      this.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
      GridBagConstraints gbc = new GridBagConstraints();
      gbc.insets = new Insets(6, 6, 6, 6);
      gbc.gridx = 0;
      gbc.gridy = 0;
      gbc.anchor = 13;
      JLabel usernameLabel = new JLabel("用户名/手机号/邮箱:");
      this.add(usernameLabel, gbc);
      this.usernameField = new JTextField(20);
      this.usernameField.setToolTipText("请输入用户名");
      gbc.gridx = 1;
      gbc.gridy = 0;
      gbc.anchor = 17;
      this.add(this.usernameField, gbc);
      gbc.gridx = 0;
      gbc.gridy = 1;
      gbc.anchor = 13;
      JLabel passwordLabel = new JLabel("密码:");
      this.add(passwordLabel, gbc);
      this.passwordField = new JPasswordField(20);
      this.passwordField.setToolTipText("请输入密码");
      this.defaultEchoChar = this.passwordField.getEchoChar();
      gbc.gridx = 1;
      gbc.gridy = 1;
      gbc.anchor = 17;
      this.add(this.passwordField, gbc);
      this.rememberMe = new JCheckBox("记住我");
      this.rememberMe.setToolTipText("登录后保存用户名，下次自动填写");
      this.showPassword = new JCheckBox("显示密码");
      this.showPassword.setToolTipText("切换是否显示密码");
      this.showPassword.addItemListener(new ItemListener() {
         {
            Objects.requireNonNull(LoginPanel.this);
         }

         @Override
         public void itemStateChanged(ItemEvent e) {
            if (LoginPanel.this.showPassword.isSelected()) {
               LoginPanel.this.passwordField.setEchoChar('\u0000');
            } else {
               LoginPanel.this.passwordField.setEchoChar(LoginPanel.this.defaultEchoChar);
            }
         }
      });
      JPanel options = new JPanel(new FlowLayout(0, 4, 0));
      options.add(this.rememberMe);
      options.add(this.showPassword);
      gbc.gridx = 1;
      gbc.gridy = 2;
      gbc.anchor = 17;
      this.add(options, gbc);
      this.statusLabel = new JLabel(" ");
      this.statusLabel.setForeground(Color.RED);
      gbc.gridx = 0;
      gbc.gridy = 3;
      gbc.gridwidth = 2;
      gbc.anchor = 10;
      this.add(this.statusLabel, gbc);
      gbc.gridwidth = 1;
      this.loginButton = new JButton("登录");
      this.loginButton.setToolTipText("登录 (回车)");
      this.cancelButton = new JButton("取消");
      this.cancelButton.setToolTipText("取消并清空");
      JPanel buttons = new JPanel(new FlowLayout(1, 8, 0));
      buttons.add(this.loginButton);
      buttons.add(this.cancelButton);
      gbc.gridx = 0;
      gbc.gridy = 4;
      gbc.gridwidth = 2;
      this.add(buttons, gbc);
   }

   private void setupUsability() {
      this.usernameField.addActionListener(e -> this.loginButton.doClick());
      this.passwordField.addActionListener(e -> this.loginButton.doClick());
      this.cancelButton.addActionListener(e -> this.clearFields());
      this.usernameField.getAccessibleContext().setAccessibleName("用户名");
      this.passwordField.getAccessibleContext().setAccessibleName("密码");
      this.loginButton.getAccessibleContext().setAccessibleName("登录按钮");
      SwingUtilities.invokeLater(() -> {
         if (this.usernameField.getText() != null && !this.usernameField.getText().isEmpty()) {
            this.passwordField.requestFocusInWindow();
         } else {
            this.usernameField.requestFocusInWindow();
         }
      });
   }

   public void setDefaultButtonOnRootPane(JRootPane root) {
      if (root != null) {
         root.setDefaultButton(this.loginButton);
      }
   }

   public void addLoginListener(ActionListener listener) {
      this.loginButton.addActionListener(listener);
   }

   public void addCancelListener(ActionListener listener) {
      this.cancelButton.addActionListener(listener);
   }

   public String getUsername() {
      return this.usernameField.getText();
   }

   public String getPassword() {
      return new String(this.passwordField.getPassword());
   }

   public JButton getLoginButton() {
      return this.loginButton;
   }

   public JButton getCancelButton() {
      return this.cancelButton;
   }

   public boolean isRememberMeSelected() {
      return this.rememberMe.isSelected();
   }

   public void setStatusMessage(String message) {
      this.statusLabel.setText(message == null ? " " : message);
   }

   public void clearFields() {
      this.usernameField.setText("");
      this.passwordField.setText("");
      this.rememberMe.setSelected(false);
      this.setStatusMessage(null);
   }

   public void setEnabledDuringLogin(boolean enabled) {
      this.usernameField.setEnabled(enabled);
      this.passwordField.setEnabled(enabled);
      this.rememberMe.setEnabled(enabled);
      this.showPassword.setEnabled(enabled);
      this.loginButton.setEnabled(enabled);
      this.cancelButton.setEnabled(enabled);
   }

   private void loadRememberedCredentials() {
      boolean remember = this.prefs.getBoolean("remember_username", false);
      String saved = this.prefs.get("saved_username", "");
      this.rememberMe.setSelected(remember);
      if (remember && saved != null && !saved.isEmpty()) {
         this.usernameField.setText(saved);
      }
   }

   public void persistRememberedCredentialsOnSuccess() {
      if (this.rememberMe.isSelected()) {
         this.prefs.putBoolean("remember_username", true);
         this.prefs.put("saved_username", this.usernameField.getText() == null ? "" : this.usernameField.getText());
      } else {
         this.prefs.putBoolean("remember_username", false);
         this.prefs.remove("saved_username");
      }
   }
}
