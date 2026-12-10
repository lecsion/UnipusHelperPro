package org.unipus.ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.LayoutManager;
import java.awt.Window;
import java.awt.Dialog.ModalityType;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.RowFilter.Entry;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.unipus.web.RequestManager;

public class NetworkActivityPanel extends JPanel implements RequestManager.RequestListener {
   private final NetworkActivityPanel.RequestTableModel tableModel;
   private final JTable requestTable;
   private final TableRowSorter<NetworkActivityPanel.RequestTableModel> sorter;
   private final JSplitPane mainSplitPane;
   private final JTabbedPane detailTabs;
   private final JTextField searchField;
   private final JComboBox<String> methodFilter;
   private final JComboBox<String> statusFilter;
   private JTextArea requestHeadersArea;
   private JTextArea responseHeadersArea;
   private JTextArea cookiesArea;
   private RSyntaxTextArea requestPayloadArea;
   private RSyntaxTextArea responseBodyArea;
   private final JLabel statusLabel;
   private final JLabel countLabel;
   private RequestManager.RequestRecord selectedRecord;
   private static final int GENERAL_ROW_HEIGHT = 28;

   public NetworkActivityPanel() {
      this.setLayout(new BorderLayout());
      this.tableModel = new NetworkActivityPanel.RequestTableModel();
      this.requestTable = new JTable(this.tableModel);
      this.sorter = new TableRowSorter<>(this.tableModel);
      this.requestTable.setRowSorter(this.sorter);

      for (int i = 0; i < this.tableModel.getColumnCount(); i++) {
         this.sorter.setSortable(i, false);
      }

      this.sorter.setSortKeys(null);
      this.detailTabs = new JTabbedPane();
      this.searchField = new JTextField(20);
      this.methodFilter = new JComboBox<>(new String[]{"All", "GET", "POST", "PUT", "DELETE", "PATCH"});
      this.statusFilter = new JComboBox<>(new String[]{"All", "2xx", "3xx", "4xx", "5xx", "Error"});
      this.statusLabel = new JLabel("Ready");
      this.countLabel = new JLabel("0 requests");
      this.mainSplitPane = new JSplitPane(0);
      this.initializeComponents();
      this.setupEventHandlers();
      RequestManager.getInstance().addListener(this);
      this.loadExistingRecords();
      SwingUtilities.invokeLater(this::autoResizeColumns);
   }

   private void initializeComponents() {
      JPanel toolbar = this.createToolbar();
      this.add(toolbar, "North");
      this.setupRequestTable();
      JScrollPane tableScrollPane = new JScrollPane(this.requestTable);
      tableScrollPane.setPreferredSize(new Dimension(800, 300));
      tableScrollPane.setHorizontalScrollBarPolicy(30);
      tableScrollPane.setVerticalScrollBarPolicy(20);
      this.setupDetailPanel();
      this.mainSplitPane.setTopComponent(tableScrollPane);
      this.mainSplitPane.setBottomComponent(this.detailTabs);
      this.mainSplitPane.setResizeWeight(0.6);
      this.add(this.mainSplitPane, "Center");
      JPanel statusBar = this.createStatusBar();
      this.add(statusBar, "South");
   }

   private JPanel createToolbar() {
      JPanel toolbar = new JPanel(new FlowLayout(0));
      toolbar.setBorder(BorderFactory.createEtchedBorder());
      JButton clearButton = new JButton("Clear");
      clearButton.setToolTipText("Clear all requests");
      clearButton.addActionListener(e -> {
         RequestManager.getInstance().clear();
         this.selectedRecord = null;
         this.updateDetailPanel();
      });
      JButton exportButton = new JButton("Export");
      exportButton.setToolTipText("Export requests to file");
      exportButton.addActionListener(e -> this.exportRequests());
      JButton peekLimitButton = new JButton("捕获上限: " + formatBytes(RequestManager.getResponsePeekLimitBytes()));
      peekLimitButton.setToolTipText("设置网络记录的响应体捕获上限（用于记录，不影响业务读取）。支持 B/KB/MB/GB，例如 512KB, 10MB。");
      peekLimitButton.addActionListener(e -> this.openPeekLimitDialog(peekLimitButton));
      this.searchField.setToolTipText("Filter by URL, method, or status");
      this.methodFilter.setToolTipText("Filter by HTTP method");
      this.statusFilter.setToolTipText("Filter by status code");
      toolbar.add(clearButton);
      toolbar.add(exportButton);
      toolbar.add(peekLimitButton);
      toolbar.add(Box.createHorizontalStrut(20));
      toolbar.add(new JLabel("Search:"));
      toolbar.add(this.searchField);
      toolbar.add(Box.createHorizontalStrut(10));
      toolbar.add(new JLabel("Method:"));
      toolbar.add(this.methodFilter);
      toolbar.add(Box.createHorizontalStrut(10));
      toolbar.add(new JLabel("Status:"));
      toolbar.add(this.statusFilter);
      return toolbar;
   }

   private void openPeekLimitDialog(JButton sourceButton) {
      long current = RequestManager.getResponsePeekLimitBytes();
      String currentText = formatBytes(current);
      String input = JOptionPane.showInputDialog(this, "设置响应体捕获上限（用于记录，不影响业务读取）。\n支持单位: B, KB, MB, GB。留空取消。", currentText);
      if (input != null) {
         input = input.trim();
         if (!input.isEmpty()) {
            try {
               long bytes = parseSizeToBytes(input);
               if (bytes <= 0L) {
                  throw new IllegalArgumentException("必须大于 0");
               }

               long warnThreshold = 20971520L;
               if (bytes > warnThreshold) {
                  int r = JOptionPane.showConfirmDialog(this, "你设置了较大的捕获上限: " + formatBytes(bytes) + "\n可能占用较多内存，确定继续吗？", "确认大上限", 0, 2);
                  if (r != 0) {
                     return;
                  }
               }

               RequestManager.setResponsePeekLimitBytes(bytes);
               sourceButton.setText("捕获上限: " + formatBytes(bytes));
               this.statusLabel.setText("Peek limit: " + formatBytes(bytes));
            } catch (Exception var11) {
               JOptionPane.showMessageDialog(this, "输入无效: " + var11.getMessage() + "\n示例: 512KB, 10MB, 1GB", "无效输入", 0);
            }
         }
      }
   }

   private static long parseSizeToBytes(String input) {
      String s = input.trim().toUpperCase(Locale.ROOT);
      if (s.isEmpty()) {
         throw new IllegalArgumentException("为空");
      } else {
         long multiplier;
         if (s.endsWith("GB")) {
            multiplier = 1073741824L;
            s = s.substring(0, s.length() - 2);
         } else if (s.endsWith("MB")) {
            multiplier = 1048576L;
            s = s.substring(0, s.length() - 2);
         } else if (s.endsWith("KB")) {
            multiplier = 1024L;
            s = s.substring(0, s.length() - 2);
         } else if (s.endsWith("B")) {
            multiplier = 1L;
            s = s.substring(0, s.length() - 1);
         } else {
            multiplier = 1048576L;
         }

         s = s.trim();
         double val = Double.parseDouble(s);
         if (val <= 0.0) {
            throw new IllegalArgumentException("必须大于 0");
         } else {
            double bytes = val * multiplier;
            if (bytes > 9.223372E18F) {
               throw new IllegalArgumentException("过大");
            } else {
               return (long)bytes;
            }
         }
      }
   }

   private void setupRequestTable() {
      this.requestTable.setSelectionMode(0);
      this.requestTable.setRowHeight(22);
      this.requestTable.setShowGrid(false);
      this.requestTable.setIntercellSpacing(new Dimension(0, 0));
      this.requestTable.setAutoResizeMode(0);
      int[] columnWidths = new int[]{80, 60, 250, 60, 80, 80, 80, 150};

      for (int i = 0; i < columnWidths.length && i < this.requestTable.getColumnCount(); i++) {
         this.requestTable.getColumnModel().getColumn(i).setPreferredWidth(columnWidths[i]);
      }

      this.requestTable.setDefaultRenderer(Object.class, new NetworkActivityPanel.RequestTableCellRenderer());
      this.requestTable.getTableHeader().setBackground(new Color(240, 240, 240));
      this.requestTable.getTableHeader().setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Color.LIGHT_GRAY));
   }

   private void setupDetailPanel() {
      JPanel generalTabPanel = this.createGeneralTab();
      JPanel requestHeadersTab = this.createHeadersTab(true);
      JPanel responseHeadersTab = this.createHeadersTab(false);
      JPanel cookiesTab = this.createCookiesTab();
      JPanel reqPayloadTab = this.createBodyTab(true);
      JPanel respBodyTab = this.createBodyTab(false);
      JScrollPane generalScroll = new JScrollPane(generalTabPanel);
      generalScroll.setBorder(BorderFactory.createEmptyBorder());
      generalScroll.setHorizontalScrollBarPolicy(30);
      generalScroll.setVerticalScrollBarPolicy(20);
      this.detailTabs.addTab("General", generalScroll);
      this.detailTabs.addTab("Request Headers", requestHeadersTab);
      this.detailTabs.addTab("Response Headers", responseHeadersTab);
      this.detailTabs.addTab("Cookies", cookiesTab);
      this.detailTabs.addTab("Request Payload", reqPayloadTab);
      this.detailTabs.addTab("Response Body", respBodyTab);
      this.updateDetailPanel();
   }

   private JPanel createGeneralTab() {
      JPanel panel = new JPanel();
      panel.setLayout(new BoxLayout(panel, 1));
      panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
      return panel;
   }

   private JPanel createHeadersTab(boolean isRequest) {
      JPanel panel = new JPanel(new BorderLayout());
      JTextArea textArea = new JTextArea();
      textArea.setEditable(false);
      textArea.setFont(new Font("Monospaced", 0, 12));
      JScrollPane sp = new JScrollPane(textArea);
      sp.setHorizontalScrollBarPolicy(30);
      sp.setVerticalScrollBarPolicy(20);
      panel.add(sp, "Center");
      if (isRequest) {
         this.requestHeadersArea = textArea;
      } else {
         this.responseHeadersArea = textArea;
      }

      return panel;
   }

   private JPanel createBodyTab(boolean isRequestPayload) {
      JPanel panel = new NetworkActivityPanel.CappedPreferredSizePanel(new BorderLayout(), 1000);
      RSyntaxTextArea textArea = new RSyntaxTextArea();
      textArea.setEditable(false);
      textArea.setSyntaxEditingStyle("text/json");
      textArea.setCodeFoldingEnabled(true);
      textArea.setAntiAliasingEnabled(true);
      textArea.setFont(new Font("Monospaced", 0, 12));
      textArea.setLineWrap(false);
      textArea.setWrapStyleWord(false);
      textArea.setColumns(1);
      textArea.setRows(18);
      NetworkActivityPanel.WidthCappedScrollPane sp = new NetworkActivityPanel.WidthCappedScrollPane(textArea);
      sp.setFoldIndicatorEnabled(true);
      sp.setHorizontalScrollBarPolicy(30);
      sp.setVerticalScrollBarPolicy(20);
      panel.add(sp, "Center");
      if (isRequestPayload) {
         this.requestPayloadArea = textArea;
      } else {
         this.responseBodyArea = textArea;
      }

      return panel;
   }

   private JPanel createCookiesTab() {
      JPanel panel = new JPanel(new BorderLayout());
      JTextArea textArea = new JTextArea();
      textArea.setEditable(false);
      textArea.setFont(new Font("Monospaced", 0, 12));
      JScrollPane sp = new JScrollPane(textArea);
      sp.setHorizontalScrollBarPolicy(30);
      sp.setVerticalScrollBarPolicy(20);
      panel.add(sp, "Center");
      this.cookiesArea = textArea;
      return panel;
   }

   private JPanel createStatusBar() {
      JPanel statusBar = new JPanel(new BorderLayout());
      statusBar.setBorder(BorderFactory.createEtchedBorder());
      statusBar.add(this.statusLabel, "West");
      statusBar.add(this.countLabel, "East");
      return statusBar;
   }

   private void setupEventHandlers() {
      this.requestTable.getSelectionModel().addListSelectionListener(e -> {
         if (!e.getValueIsAdjusting()) {
            int selectedRow = this.requestTable.getSelectedRow();
            if (selectedRow >= 0) {
               int modelRow = this.requestTable.convertRowIndexToModel(selectedRow);
               this.selectedRecord = this.tableModel.getRequestAt(modelRow);
               this.updateDetailPanel();
            }
         }
      });
      this.searchField.getDocument().addDocumentListener(new DocumentListener() {
         {
            Objects.requireNonNull(NetworkActivityPanel.this);
         }

         @Override
         public void insertUpdate(DocumentEvent e) {
            NetworkActivityPanel.this.applyFilters();
            NetworkActivityPanel.this.autoResizeColumns();
         }

         @Override
         public void removeUpdate(DocumentEvent e) {
            NetworkActivityPanel.this.applyFilters();
            NetworkActivityPanel.this.autoResizeColumns();
         }

         @Override
         public void changedUpdate(DocumentEvent e) {
            NetworkActivityPanel.this.applyFilters();
            NetworkActivityPanel.this.autoResizeColumns();
         }
      });
      this.methodFilter.addActionListener(e -> {
         this.applyFilters();
         this.autoResizeColumns();
      });
      this.statusFilter.addActionListener(e -> {
         this.applyFilters();
         this.autoResizeColumns();
      });
      this.requestTable.addMouseListener(new MouseAdapter() {
         {
            Objects.requireNonNull(NetworkActivityPanel.this);
         }

         @Override
         public void mouseClicked(MouseEvent e) {
            if (e.getClickCount() == 2 && NetworkActivityPanel.this.selectedRecord != null) {
               NetworkActivityPanel.this.showRequestDetailDialog();
            }
         }
      });
   }

   private void applyFilters() {
      final String searchText = this.searchField.getText().toLowerCase();
      final String methodText = (String)this.methodFilter.getSelectedItem();
      final String statusText = (String)this.statusFilter.getSelectedItem();

      try {
         this.sorter.setRowFilter(new RowFilter<NetworkActivityPanel.RequestTableModel, Integer>() {
            {
               Objects.requireNonNull(NetworkActivityPanel.this);
            }

            @Override
            public boolean include(Entry<? extends NetworkActivityPanel.RequestTableModel, ? extends Integer> entry) {
               RequestManager.RequestRecord record = NetworkActivityPanel.this.tableModel.getRequestAt(entry.getIdentifier());
               if (!searchText.isEmpty()) {
                  String url = record.requestUrl.toLowerCase();
                  String method = record.requestMethod.toLowerCase();
                  String status = record.statusCode != null ? record.statusCode.toString() : "";
                  if (!url.contains(searchText) && !method.contains(searchText) && !status.contains(searchText)) {
                     return false;
                  }
               }

               if ("All".equals(methodText) || record.requestMethod != null && methodText.equals(record.requestMethod)) {
                  if (!"All".equals(statusText)) {
                     Integer status = record.statusCode;
                     if (status == null && !"Error".equals(statusText)) {
                        return false;
                     }

                     if (status != null) {
                        if ("2xx".equals(statusText) && (status < 200 || status >= 300)) {
                           return false;
                        }

                        if ("3xx".equals(statusText) && (status < 300 || status >= 400)) {
                           return false;
                        }

                        if ("4xx".equals(statusText) && (status < 400 || status >= 500)) {
                           return false;
                        }

                        if ("5xx".equals(statusText) && (status < 500 || status >= 600)) {
                           return false;
                        }

                        if ("Error".equals(statusText) && status >= 200 && status < 400) {
                           return false;
                        }
                     }
                  }

                  return true;
               } else {
                  return false;
               }
            }
         });
      } catch (PatternSyntaxException var5) {
      }

      this.updateStatusBar();
   }

   private void autoResizeColumns() {
      if (this.requestTable.getColumnModel().getColumnCount() >= 8) {
         int padding = 6;
         TableCellRenderer headerRenderer = this.requestTable.getTableHeader() != null ? this.requestTable.getTableHeader().getDefaultRenderer() : null;
         int viewRowCount = this.requestTable.getRowCount();
         int sample = Math.min(viewRowCount, 500);
         int colCount = this.requestTable.getColumnModel().getColumnCount();
         int[] widths = new int[colCount];

         for (int col = 0; col < colCount; col++) {
            TableColumn column = this.requestTable.getColumnModel().getColumn(col);
            int width = 0;
            Object headerValue = column.getHeaderValue();
            if (headerRenderer != null) {
               Component headerComp = headerRenderer.getTableCellRendererComponent(this.requestTable, headerValue, false, false, 0, col);
               width = Math.max(width, headerComp.getPreferredSize().width);
            } else if (headerValue != null) {
               width = Math.max(width, headerValue.toString().length() * this.requestTable.getFontMetrics(this.requestTable.getFont()).charWidth('字'));
            }

            if (sample > 0) {
               int step = Math.max(1, viewRowCount / sample);
               int r = 0;

               for (int counted = 0; r < viewRowCount && counted < sample; counted++) {
                  TableCellRenderer cellRenderer = this.requestTable.getCellRenderer(r, col);
                  Component comp = this.requestTable.prepareRenderer(cellRenderer, r, col);
                  width = Math.max(width, comp.getPreferredSize().width);
                  r += step;
               }
            }

            width += 6;
            widths[col] = width;
         }

         int urlCol = 2;
         JViewport vp = (JViewport)this.requestTable.getParent();
         int viewportWidth = vp != null ? vp.getWidth() : 800;
         int minUrlWidth = Math.max(200, viewportWidth / 2);
         if (urlCol < colCount) {
            widths[urlCol] = Math.max(widths[urlCol], minUrlWidth);
         }

         for (int col = 0; col < colCount; col++) {
            TableColumn columnx = this.requestTable.getColumnModel().getColumn(col);
            columnx.setPreferredWidth(widths[col]);
            if (col != urlCol) {
               int max = Math.max(widths[col], 60);
               columnx.setMinWidth(Math.min(max, 400));
            }
         }

         this.requestTable.revalidate();
         this.requestTable.repaint();
      }
   }

   private void updateDetailPanel() {
      if (this.selectedRecord == null) {
         this.clearAllTabs();
      } else {
         this.updateGeneralTab();
         this.updateHeadersTabs();
         this.updateCookiesTab();
         this.updateBodyTabs();
      }
   }

   private void clearAllTabs() {
      if (this.requestHeadersArea != null) {
         this.requestHeadersArea.setText("");
      }

      if (this.responseHeadersArea != null) {
         this.responseHeadersArea.setText("");
      }

      if (this.cookiesArea != null) {
         this.cookiesArea.setText("");
      }

      if (this.requestPayloadArea != null) {
         this.requestPayloadArea.setText("");
      }

      if (this.responseBodyArea != null) {
         this.responseBodyArea.setText("");
      }
   }

   private void updateGeneralTab() {
      JPanel generalTab;
      Component comp = this.detailTabs.getComponentAt(0);
      if (comp instanceof JScrollPane) {
         JViewport vp = ((JScrollPane)comp).getViewport();
         Component view = vp != null ? vp.getView() : null;
         if (!(view instanceof JPanel)) {
            return;
         }
         generalTab = (JPanel)view;
      } else {
         if (!(comp instanceof JPanel)) {
            return;
         }
         generalTab = (JPanel)comp;
      }

      generalTab.removeAll();
      if (this.selectedRecord != null) {
         generalTab.add(this.createInfoRow("Request URL:", this.selectedRecord.requestUrl));
         generalTab.add(this.createInfoRow("Request Method:", this.selectedRecord.requestMethod));
         generalTab.add(
            this.createInfoRow(
               "Status Code:", this.selectedRecord.statusCode != null ? this.selectedRecord.statusCode + " " + this.selectedRecord.statusText : "Failed"
            )
         );
         generalTab.add(this.createInfoRow("Remote Address:", this.selectedRecord.remoteAddress));
         generalTab.add(this.createInfoRow("Protocol:", this.selectedRecord.protocol));
         generalTab.add(this.createInfoRow("Referrer Policy:", this.selectedRecord.referrerPolicy));
         generalTab.add(this.createInfoRow("Duration:", this.selectedRecord.durationMs + " ms"));
         generalTab.add(this.createInfoRow("Request Size:", formatBytes(this.selectedRecord.requestSize)));
         generalTab.add(this.createInfoRow("Response Size:", formatBytes(this.selectedRecord.responseSize)));
         generalTab.add(this.createInfoRow("Task ID:", this.selectedRecord.taskId));
         if (this.selectedRecord.error != null) {
            generalTab.add(this.createInfoRow("Error:", this.selectedRecord.error));
         }
      }

      generalTab.revalidate();
      generalTab.repaint();
   }

   private void updateHeadersTabs() {
      if (this.requestHeadersArea != null) {
         if (this.selectedRecord != null && this.selectedRecord.requestHeaders != null) {
            StringBuilder sb = new StringBuilder();
            this.selectedRecord.requestHeaders.forEach((name, values) -> {
               for (String value : values) {
                  sb.append(name).append(": ").append(value).append("\n");
               }
            });
            this.requestHeadersArea.setText(sb.toString());
         } else {
            this.requestHeadersArea.setText("");
         }
      }

      if (this.responseHeadersArea != null) {
         if (this.selectedRecord != null && this.selectedRecord.responseHeaders != null) {
            StringBuilder sb = new StringBuilder();
            this.selectedRecord.responseHeaders.forEach((name, values) -> {
               for (String value : values) {
                  sb.append(name).append(": ").append(value).append("\n");
               }
            });
            this.responseHeadersArea.setText(sb.toString());
         } else {
            this.responseHeadersArea.setText("");
         }
      }
   }

   private void updateCookiesTab() {
      if (this.cookiesArea != null) {
         if (this.selectedRecord != null) {
            StringBuilder sb = new StringBuilder();
            if (this.selectedRecord.allCookies != null && !this.selectedRecord.allCookies.isEmpty()) {
               sb.append("All Cookies in Jar (at time of request):\n");
               Map<String, List<RequestManager.CookieInfo>> cookiesByDomain = this.selectedRecord
                  .allCookies
                  .stream()
                  .collect(Collectors.groupingBy(c -> c.domain != null ? c.domain : "N/A"));
               cookiesByDomain.forEach(
                  (domain, cookies) -> {
                     sb.append("Domain: ").append(domain).append("\n");
                     Map<String, List<RequestManager.CookieInfo>> cookiesByPath = cookies.stream()
                        .collect(Collectors.groupingBy(c -> c.path != null ? c.path : "/"));
                     cookiesByPath.forEach((path, pathCookies) -> {
                        sb.append("  Path: ").append(path).append("\n");

                        for (RequestManager.CookieInfo cookiex : pathCookies) {
                           sb.append("    ").append(cookiex.name).append("=").append(cookiex.value).append("\n");
                        }
                     });
                  }
               );
               sb.append("\n");
            }

            if (this.selectedRecord.requestCookies != null && !this.selectedRecord.requestCookies.isEmpty()) {
               sb.append("Request Cookies (Sent in 'Cookie' header):\n");

               for (RequestManager.CookieInfo cookie : this.selectedRecord.requestCookies) {
                  sb.append("  ").append(cookie.name).append("=").append(cookie.value).append("\n");
               }

               sb.append("\n");
            }

            if (this.selectedRecord.responseCookies != null && !this.selectedRecord.responseCookies.isEmpty()) {
               sb.append("Response Cookies (Set-Cookie):\n");

               for (RequestManager.CookieInfo cookie : this.selectedRecord.responseCookies) {
                  sb.append("  ").append(cookie.name).append("=").append(cookie.value);
                  if (cookie.domain != null) {
                     sb.append("; Domain=").append(cookie.domain);
                  }

                  if (cookie.path != null) {
                     sb.append("; Path=").append(cookie.path);
                  }

                  if (cookie.secure) {
                     sb.append("; Secure");
                  }

                  if (cookie.httpOnly) {
                     sb.append("; HttpOnly");
                  }

                  sb.append("\n");
               }
            }

            this.cookiesArea.setText(sb.toString());
         } else {
            this.cookiesArea.setText("");
         }
      }
   }

   private void updateBodyTabs() {
      if (this.requestPayloadArea != null) {
         if (this.selectedRecord != null && this.selectedRecord.requestPayload != null && !this.selectedRecord.requestPayload.isEmpty()) {
            this.requestPayloadArea.setText(this.prettyJson(this.selectedRecord.requestPayload));
            this.requestPayloadArea.setCaretPosition(0);
         } else {
            this.requestPayloadArea.setText("");
         }
      }

      if (this.responseBodyArea != null) {
         if (this.selectedRecord != null && this.selectedRecord.responseBody != null && !this.selectedRecord.responseBody.isEmpty()) {
            this.responseBodyArea.setText(this.prettyJson(this.selectedRecord.responseBody));
            this.responseBodyArea.setCaretPosition(0);
         } else {
            this.responseBodyArea.setText("");
         }
      }
   }

   private String prettyJson(String raw) {
      try {
         JsonElement el = JsonParser.parseString(raw);
         Gson gson = new GsonBuilder().setPrettyPrinting().create();
         return gson.toJson(el);
      } catch (Exception var4) {
         return raw;
      }
   }

   private JPanel createInfoRow(String label, String value) {
      JPanel row = new JPanel(new BorderLayout(8, 2));
      JLabel lblLabel = new JLabel(label);
      lblLabel.setFont(lblLabel.getFont().deriveFont(1));
      lblLabel.setPreferredSize(new Dimension(120, 28));
      lblLabel.setMinimumSize(new Dimension(120, 28));
      lblLabel.setMaximumSize(new Dimension(120, 28));
      row.add(lblLabel, "West");
      JTextArea valueArea = new JTextArea(value != null ? value : "");
      valueArea.setEditable(false);
      valueArea.setFont(new Font("Monospaced", 0, 12));
      valueArea.setRows(1);
      valueArea.setLineWrap(false);
      valueArea.setWrapStyleWord(false);
      JScrollPane sp = new JScrollPane(valueArea);
      sp.setBorder(BorderFactory.createEmptyBorder());
      sp.setHorizontalScrollBarPolicy(30);
      sp.setVerticalScrollBarPolicy(21);
      sp.setPreferredSize(new Dimension(0, 28));
      sp.setMinimumSize(new Dimension(0, 28));
      sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
      row.add(sp, "Center");
      Dimension rowPref = row.getPreferredSize();
      if (rowPref == null) {
         rowPref = new Dimension(0, 28);
      }

      row.setPreferredSize(new Dimension(rowPref.width, 28));
      row.setMinimumSize(new Dimension(0, 28));
      row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
      row.setAlignmentX(0.0F);
      return row;
   }

   private void updateStatusBar() {
      int totalRequests = this.tableModel.getRowCount();
      int visibleRequests = this.requestTable.getRowCount();
      this.statusLabel.setText("Ready");
      this.countLabel.setText(visibleRequests + "/" + totalRequests + " requests");
   }

   private void loadExistingRecords() {
      for (RequestManager.RequestRecord record : RequestManager.getInstance().getRecords()) {
         this.tableModel.addRequest(record);
      }

      this.updateStatusBar();
      this.autoResizeColumns();
   }

   private void exportRequests() {
      JFileChooser fileChooser = new JFileChooser();
      fileChooser.setSelectedFile(new File("network_requests.jsonl"));
      if (fileChooser.showSaveDialog(this) == 0) {
         try {
            RequestManager.getInstance().saveToFile(fileChooser.getSelectedFile());
            JOptionPane.showMessageDialog(this, "Requests exported successfully!");
         } catch (Exception var3) {
            JOptionPane.showMessageDialog(this, "Error exporting requests: " + var3.getMessage(), "Export Error", 0);
         }
      }
   }

   private void showRequestDetailDialog() {
      if (this.selectedRecord != null) {
         Window owner = SwingUtilities.getWindowAncestor(this);
         JDialog dialog = new JDialog(owner, "Request Details", ModalityType.APPLICATION_MODAL);
         dialog.setSize(800, 600);
         dialog.setLocationRelativeTo(this);
         JTabbedPane tabs = new JTabbedPane();
         JPanel generalPanel = new JPanel();
         generalPanel.setLayout(new BoxLayout(generalPanel, 1));
         generalPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
         generalPanel.add(this.createInfoRow("Request URL:", this.selectedRecord.requestUrl));
         generalPanel.add(this.createInfoRow("Request Method:", this.selectedRecord.requestMethod));
         generalPanel.add(
            this.createInfoRow(
               "Status Code:", this.selectedRecord.statusCode != null ? this.selectedRecord.statusCode + " " + this.selectedRecord.statusText : "Failed"
            )
         );
         generalPanel.add(this.createInfoRow("Remote Address:", this.selectedRecord.remoteAddress));
         generalPanel.add(this.createInfoRow("Protocol:", this.selectedRecord.protocol));
         generalPanel.add(this.createInfoRow("Referrer Policy:", this.selectedRecord.referrerPolicy));
         generalPanel.add(this.createInfoRow("Duration:", this.selectedRecord.durationMs + " ms"));
         generalPanel.add(this.createInfoRow("Request Size:", formatBytes(this.selectedRecord.requestSize)));
         generalPanel.add(this.createInfoRow("Response Size:", formatBytes(this.selectedRecord.responseSize)));
         generalPanel.add(this.createInfoRow("Task ID:", this.selectedRecord.taskId));
         if (this.selectedRecord.error != null) {
            generalPanel.add(this.createInfoRow("Error:", this.selectedRecord.error));
         }

         JScrollPane generalSP = new JScrollPane(generalPanel);
         generalSP.setHorizontalScrollBarPolicy(30);
         generalSP.setVerticalScrollBarPolicy(20);
         tabs.addTab("General", generalSP);
         JTextArea reqHeaders = new JTextArea();
         reqHeaders.setEditable(false);
         reqHeaders.setFont(new Font("Monospaced", 0, 12));
         if (this.selectedRecord.requestHeaders != null) {
            StringBuilder sb = new StringBuilder();
            this.selectedRecord.requestHeaders.forEach((name, values) -> {
               for (String value : values) {
                  sb.append(name).append(": ").append(value).append("\n");
               }
            });
            reqHeaders.setText(sb.toString());
            reqHeaders.setCaretPosition(0);
         }

         JScrollPane reqHeadersSP = new JScrollPane(reqHeaders);
         reqHeadersSP.setHorizontalScrollBarPolicy(30);
         reqHeadersSP.setVerticalScrollBarPolicy(20);
         tabs.addTab("Request Headers", reqHeadersSP);
         JTextArea respHeaders = new JTextArea();
         respHeaders.setEditable(false);
         respHeaders.setFont(new Font("Monospaced", 0, 12));
         if (this.selectedRecord.responseHeaders != null) {
            StringBuilder sb = new StringBuilder();
            this.selectedRecord.responseHeaders.forEach((name, values) -> {
               for (String value : values) {
                  sb.append(name).append(": ").append(value).append("\n");
               }
            });
            respHeaders.setText(sb.toString());
            respHeaders.setCaretPosition(0);
         }

         JScrollPane respHeadersSP = new JScrollPane(respHeaders);
         respHeadersSP.setHorizontalScrollBarPolicy(30);
         respHeadersSP.setVerticalScrollBarPolicy(20);
         tabs.addTab("Response Headers", respHeadersSP);
         JTextArea cookiesAreaLocal = new JTextArea();
         cookiesAreaLocal.setEditable(false);
         cookiesAreaLocal.setFont(new Font("Monospaced", 0, 12));
         StringBuilder sb = new StringBuilder();
         if (this.selectedRecord.allCookies != null && !this.selectedRecord.allCookies.isEmpty()) {
            sb.append("All Cookies in Jar (at time of request):\n");
            Map<String, List<RequestManager.CookieInfo>> cookiesByDomain = this.selectedRecord
               .allCookies
               .stream()
               .collect(Collectors.groupingBy(c -> c.domain != null ? c.domain : "N/A"));
            cookiesByDomain.forEach((domain, cookies) -> {
               sb.append("Domain: ").append(domain).append("\n");
               Map<String, List<RequestManager.CookieInfo>> cookiesByPath = cookies.stream().collect(Collectors.groupingBy(c -> c.path != null ? c.path : "/"));
               cookiesByPath.forEach((path, pathCookies) -> {
                  sb.append("  Path: ").append(path).append("\n");

                  for (RequestManager.CookieInfo cookie : pathCookies) {
                     sb.append("    ").append(cookie.name).append("=").append(cookie.value).append("\n");
                  }
               });
            });
            sb.append("\n");
         }

         if (this.selectedRecord.requestCookies != null && !this.selectedRecord.requestCookies.isEmpty()) {
            sb.append("Request Cookies (Sent in 'Cookie' header):\n");

            for (RequestManager.CookieInfo cookie : this.selectedRecord.requestCookies) {
               sb.append("  ").append(cookie.name).append("=").append(cookie.value).append("\n");
            }

            sb.append("\n");
         }

         if (this.selectedRecord.responseCookies != null && !this.selectedRecord.responseCookies.isEmpty()) {
            sb.append("Response Cookies (Set-Cookie):\n");

            for (RequestManager.CookieInfo cookie : this.selectedRecord.responseCookies) {
               sb.append("  ").append(cookie.name).append("=").append(cookie.value);
               if (cookie.domain != null) {
                  sb.append("; Domain=").append(cookie.domain);
               }

               if (cookie.path != null) {
                  sb.append("; Path=").append(cookie.path);
               }

               if (cookie.secure) {
                  sb.append("; Secure");
               }

               if (cookie.httpOnly) {
                  sb.append("; HttpOnly");
               }

               sb.append("\n");
            }
         }

         cookiesAreaLocal.setText(sb.toString());
         cookiesAreaLocal.setCaretPosition(0);
         JScrollPane cookiesSP = new JScrollPane(cookiesAreaLocal);
         cookiesSP.setHorizontalScrollBarPolicy(30);
         cookiesSP.setVerticalScrollBarPolicy(20);
         tabs.addTab("Cookies", cookiesSP);
         RSyntaxTextArea reqBody = new RSyntaxTextArea();
         reqBody.setEditable(false);
         reqBody.setSyntaxEditingStyle("text/json");
         reqBody.setCodeFoldingEnabled(true);
         reqBody.setAntiAliasingEnabled(true);
         reqBody.setFont(new Font("Monospaced", 0, 12));
         reqBody.setLineWrap(false);
         reqBody.setWrapStyleWord(false);
         if (this.selectedRecord.requestPayload != null && !this.selectedRecord.requestPayload.isEmpty()) {
            reqBody.setText(this.prettyJson(this.selectedRecord.requestPayload));
            reqBody.setCaretPosition(0);
         }

         NetworkActivityPanel.WidthCappedScrollPane reqBodySP = new NetworkActivityPanel.WidthCappedScrollPane(reqBody);
         reqBodySP.setHorizontalScrollBarPolicy(30);
         reqBodySP.setVerticalScrollBarPolicy(20);
         tabs.addTab("Request Payload", reqBodySP);
         RSyntaxTextArea respBody = new RSyntaxTextArea();
         respBody.setEditable(false);
         respBody.setSyntaxEditingStyle("text/json");
         respBody.setCodeFoldingEnabled(true);
         respBody.setAntiAliasingEnabled(true);
         respBody.setFont(new Font("Monospaced", 0, 12));
         respBody.setLineWrap(false);
         respBody.setWrapStyleWord(false);
         if (this.selectedRecord.responseBody != null && !this.selectedRecord.responseBody.isEmpty()) {
            respBody.setText(this.prettyJson(this.selectedRecord.responseBody));
            respBody.setCaretPosition(0);
         }

         NetworkActivityPanel.WidthCappedScrollPane respBodySP = new NetworkActivityPanel.WidthCappedScrollPane(respBody);
         respBodySP.setHorizontalScrollBarPolicy(30);
         respBodySP.setVerticalScrollBarPolicy(20);
         tabs.addTab("Response Body", respBodySP);
         dialog.add(tabs);
         dialog.setVisible(true);
      }
   }

   private static String formatBytes(long bytes) {
      if (bytes < 1024L) {
         return bytes + " B";
      } else {
         return bytes < 1048576L ? String.format("%.1f KB", bytes / 1024.0) : String.format("%.1f MB", bytes / 1048576.0);
      }
   }

   @Override
   public void onRequestAdded(RequestManager.RequestRecord record) {
      SwingUtilities.invokeLater(() -> {
         this.tableModel.addRequest(record);
         this.updateStatusBar();
         int lastRow = this.requestTable.getRowCount() - 1;
         if (lastRow >= 0) {
            this.requestTable.scrollRectToVisible(this.requestTable.getCellRect(lastRow, 0, true));
         }

         this.autoResizeColumns();
      });
   }

   @Override
   public void onRecordsCleared() {
      SwingUtilities.invokeLater(() -> {
         this.tableModel.clear();
         this.selectedRecord = null;
         this.updateDetailPanel();
         this.updateStatusBar();
         this.autoResizeColumns();
      });
   }

   private static class CappedPreferredSizePanel extends JPanel {
      private final int maxWidth;

      CappedPreferredSizePanel(LayoutManager layout, int maxWidth) {
         super(layout);
         this.maxWidth = maxWidth;
      }

      @Override
      public Dimension getPreferredSize() {
         Dimension d = super.getPreferredSize();
         if (d == null) {
            return new Dimension(this.maxWidth, 0);
         } else {
            return d.width > this.maxWidth ? new Dimension(this.maxWidth, d.height) : d;
         }
      }
   }

   private static class RequestTableCellRenderer extends DefaultTableCellRenderer {
      @Override
      public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
         super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
         if (!isSelected) {
            if (column == 0 && value != null) {
               String status = value.toString();
               if (status.equals("Failed")) {
                  this.setForeground(Color.RED);
               } else {
                  try {
                     int statusCode = Integer.parseInt(status);
                     if (statusCode >= 200 && statusCode < 300) {
                        this.setForeground(new Color(0, 150, 0));
                     } else if (statusCode >= 300 && statusCode < 400) {
                        this.setForeground(new Color(255, 140, 0));
                     } else if (statusCode >= 400) {
                        this.setForeground(Color.RED);
                     }
                  } catch (NumberFormatException var9) {
                     this.setForeground(Color.BLACK);
                  }
               }
            } else {
               this.setForeground(Color.BLACK);
            }

            if (row % 2 == 0) {
               this.setBackground(Color.WHITE);
            } else {
               this.setBackground(new Color(248, 248, 248));
            }
         }

         return this;
      }
   }

   private static class RequestTableModel extends AbstractTableModel {
      private final List<RequestManager.RequestRecord> requests = new ArrayList<>();
      private final String[] columnNames = new String[]{"Status", "Method", "URL", "Protocol", "Size", "Time", "Task ID", "Remote Address"};

      @Override
      public int getRowCount() {
         return this.requests.size();
      }

      @Override
      public int getColumnCount() {
         return this.columnNames.length;
      }

      @Override
      public String getColumnName(int column) {
         return this.columnNames[column];
      }

      @Override
      public Object getValueAt(int rowIndex, int columnIndex) {
         RequestManager.RequestRecord record = this.requests.get(rowIndex);
         switch (columnIndex) {
            case 0:
               return record.statusCode != null ? record.statusCode.toString() : "Failed";
            case 1:
               return record.requestMethod;
            case 2:
               return record.requestUrl;
            case 3:
               return record.protocol;
            case 4:
               return NetworkActivityPanel.formatBytes(record.responseSize);
            case 5:
               return record.durationMs + "ms";
            case 6:
               return record.taskId;
            case 7:
               return record.remoteAddress;
            default:
               return "";
         }
      }

      public void addRequest(RequestManager.RequestRecord record) {
         this.requests.add(record);
         this.fireTableRowsInserted(this.requests.size() - 1, this.requests.size() - 1);
      }

      public void clear() {
         int size = this.requests.size();
         this.requests.clear();
         if (size > 0) {
            this.fireTableRowsDeleted(0, size - 1);
         }
      }

      public RequestManager.RequestRecord getRequestAt(int index) {
         return this.requests.get(index);
      }
   }

   private static class WidthCappedScrollPane extends RTextScrollPane {
      public WidthCappedScrollPane(RSyntaxTextArea textArea) {
         super((RTextArea)textArea);
      }

      private int computeWidthCap() {
         if (SwingUtilities.getAncestorOfClass(JTabbedPane.class, this) instanceof JTabbedPane tabs) {
            int w = tabs.getWidth();
            if (w > 0) {
               return Math.max(400, w - 4);
            }
         }

         if (SwingUtilities.getAncestorOfClass(JViewport.class, this) instanceof JViewport vp) {
            int w = vp.getWidth();
            if (w > 0) {
               return Math.max(400, w - 2);
            }
         }

         Container p = this.getParent();
         return p != null && p.getWidth() > 0 ? Math.max(400, p.getWidth() - 2) : 700;
      }

      @Override
      public Dimension getPreferredSize() {
         Dimension d = super.getPreferredSize();
         int cap = this.computeWidthCap();
         return d.width > cap ? new Dimension(cap, d.height) : d;
      }

      @Override
      public Dimension getMinimumSize() {
         Dimension d = super.getMinimumSize();
         int cap = this.computeWidthCap();
         return d.width > cap ? new Dimension(cap, d.height) : d;
      }

      @Override
      public Dimension getMaximumSize() {
         Dimension d = super.getMaximumSize();
         int cap = this.computeWidthCap();
         return d.width > cap ? new Dimension(cap, d.height) : d;
      }
   }
}
