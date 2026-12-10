package org.unipus.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.PatternSyntaxException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.RowFilter.Entry;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.LogEvent;
import org.unipus.log.LogCapture;

public class LogPanel extends JPanel {
   private static final String[] COLS = new String[]{"时间", "级别", "线程", "记录器", "消息"};
   private final JTable table;
   private final LogPanel.LogTableModel tableModel;
   private final TableRowSorter<LogPanel.LogTableModel> sorter;
   private final JTextField searchField;
   private final JComboBox<String> lineLimitBox;
   private final JCheckBox autoScrollBox;
   private final JCheckBox autoResizeBox;
   private final JToggleButton fatalChip;
   private final JToggleButton errorChip;
   private final JToggleButton warnChip;
   private final JToggleButton infoChip;
   private final JToggleButton debugChip;
   private final JToggleButton traceChip;
   private int fatalCount = 0;
   private int errorCount = 0;
   private int warnCount = 0;
   private int infoCount = 0;
   private int debugCount = 0;
   private int traceCount = 0;
   private final Set<Level> selectedLevels = new HashSet<>();
   private int maxEntries = 1000;
   private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm:ss.SSS");
   private final LogCapture.LogListener listener = this::onLogEvent;

   public LogPanel() {
      this(true);
   }

   public LogPanel(boolean listenForRealtime) {
      this.setLayout(new BorderLayout());
      this.tableModel = new LogPanel.LogTableModel();
      this.table = new JTable(this.tableModel);
      this.table.setRowHeight(22);
      this.table.setShowGrid(false);
      this.table.setIntercellSpacing(new Dimension(0, 0));
      this.table.setAutoCreateRowSorter(true);
      this.table.setFillsViewportHeight(true);
      this.table.setDefaultRenderer(Object.class, new LogPanel.LogCellRenderer(this.tableModel));
      this.sorter = new TableRowSorter<>(this.tableModel);

      for (int i = 0; i < this.tableModel.getColumnCount(); i++) {
         this.sorter.setSortable(i, false);
      }

      this.table.setRowSorter(this.sorter);
      JPanel toolbar = new JPanel(new FlowLayout(0));
      toolbar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(230, 230, 230)));
      JButton exportBtn = new JButton("导出");
      exportBtn.setToolTipText("导出当前可见日志到文件");
      exportBtn.addActionListener(e -> this.exportLogs());
      JButton clearBtn = new JButton("清除");
      clearBtn.setToolTipText("清除日志列表与计数");
      clearBtn.addActionListener(e -> this.clearLogs());
      this.searchField = new JTextField(18);
      this.searchField.setToolTipText("关键字过滤，匹配消息 / 记录器 / 线程");
      this.searchField.getDocument().addDocumentListener(new DocumentListener() {
         {
            Objects.requireNonNull(LogPanel.this);
         }

         @Override
         public void insertUpdate(DocumentEvent e) {
            LogPanel.this.applyFiltersAndMaybeResize();
         }

         @Override
         public void removeUpdate(DocumentEvent e) {
            LogPanel.this.applyFiltersAndMaybeResize();
         }

         @Override
         public void changedUpdate(DocumentEvent e) {
            LogPanel.this.applyFiltersAndMaybeResize();
         }
      });
      this.lineLimitBox = new JComboBox<>(new String[]{"200", "500", "1000", "5000", "无限制"});
      this.lineLimitBox.setSelectedItem("1000");
      this.lineLimitBox.setToolTipText("显示行数上限（更高开销）");
      this.lineLimitBox.addActionListener(e -> {
         this.updateLineLimit();
         this.applyFiltersAndMaybeResize();
      });
      this.autoScrollBox = new JCheckBox("自动滚动", true);
      this.autoResizeBox = new JCheckBox("自动调整列宽", true);
      this.autoResizeBox.addActionListener(e -> {
         if (this.autoResizeBox.isSelected()) {
            this.autoResizeColumns();
         }
      });
      toolbar.add(new JLabel("显示行数"));
      toolbar.add(this.lineLimitBox);
      toolbar.add(Box.createHorizontalStrut(8));
      toolbar.add(new JLabel("过滤"));
      toolbar.add(this.searchField);
      toolbar.add(Box.createHorizontalStrut(12));
      toolbar.add(this.autoScrollBox);
      toolbar.add(Box.createHorizontalStrut(12));
      toolbar.add(this.autoResizeBox);
      toolbar.add(Box.createHorizontalStrut(12));
      toolbar.add(exportBtn);
      toolbar.add(clearBtn);
      JPanel statsBar = new JPanel(new FlowLayout(2, 8, 6));
      statsBar.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
      this.fatalChip = this.makeLevelChip("fatals", new Color(190, 0, 0), Level.FATAL);
      this.errorChip = this.makeLevelChip("errors", new Color(220, 53, 69), Level.ERROR);
      this.warnChip = this.makeLevelChip("warns", new Color(255, 140, 0), Level.WARN);
      this.infoChip = this.makeLevelChip("infos", new Color(100, 100, 100), Level.INFO);
      this.debugChip = this.makeLevelChip("debugs", new Color(0, 102, 204), Level.DEBUG);
      this.traceChip = this.makeLevelChip("traces", new Color(180, 180, 180), Level.TRACE);
      statsBar.add(this.fatalChip);
      statsBar.add(this.errorChip);
      statsBar.add(this.warnChip);
      statsBar.add(this.infoChip);
      statsBar.add(this.debugChip);
      statsBar.add(this.traceChip);
      this.add(toolbar, "North");
      this.add(new JScrollPane(this.table), "Center");
      this.add(statsBar, "South");
      this.selectedLevels.clear();
      this.selectedLevels.addAll(Arrays.asList(Level.FATAL, Level.ERROR, Level.WARN, Level.INFO, Level.DEBUG));
      this.fatalChip.setSelected(true);
      this.updateChipStyle(this.fatalChip, new Color(190, 0, 0));
      this.errorChip.setSelected(true);
      this.updateChipStyle(this.errorChip, new Color(220, 53, 69));
      this.warnChip.setSelected(true);
      this.updateChipStyle(this.warnChip, new Color(255, 140, 0));
      this.infoChip.setSelected(true);
      this.updateChipStyle(this.infoChip, new Color(100, 100, 100));
      this.debugChip.setSelected(true);
      this.updateChipStyle(this.debugChip, new Color(0, 102, 204));
      this.traceChip.setSelected(false);
      this.updateChipStyle(this.traceChip, new Color(180, 180, 180));
      this.updateStatsLabels();
      this.applyFiltersAndMaybeResize();
      if (this.autoResizeBox.isSelected()) {
         SwingUtilities.invokeLater(this::autoResizeColumns);
      }

      this.table.addMouseListener(new MouseAdapter() {
         {
            Objects.requireNonNull(LogPanel.this);
         }

         @Override
         public void mouseClicked(MouseEvent e) {
            if (e.getClickCount() == 2) {
               int row = LogPanel.this.table.getSelectedRow();
               if (row >= 0) {
                  int modelRow = LogPanel.this.table.convertRowIndexToModel(row);
                  LogPanel.LogRow r = LogPanel.this.tableModel.getRow(modelRow);
                  if (r != null) {
                     LogPanel.this.showDetailDialog(r);
                  }
               }
            }
         }
      });
   }

   public void cleanup() {
      LogCapture.removeListener(this.listener);
   }

   private JToggleButton makeLevelChip(String label, Color baseColor, Level level) {
      JToggleButton b = new JToggleButton("0 " + label);
      b.setFocusPainted(false);
      b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(220, 220, 220)), new EmptyBorder(4, 8, 4, 8)));
      b.setOpaque(true);
      b.setBackground(new Color(245, 245, 245));
      b.setForeground(baseColor);
      b.setCursor(Cursor.getPredefinedCursor(12));
      b.setToolTipText("点击以(反)选中该级别进行过滤。选中多个=多级别过滤；全部不选=不过滤");
      b.addActionListener(e -> {
         if (b.isSelected()) {
            this.selectedLevels.add(level);
         } else {
            this.selectedLevels.remove(level);
         }

         this.updateChipStyle(b, baseColor);
         this.applyFiltersAndMaybeResize();
      });
      return b;
   }

   private void updateChipStyle(JToggleButton b, Color baseColor) {
      if (b.isSelected()) {
         b.setBackground(baseColor.darker());
         b.setForeground(Color.WHITE);
         b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(baseColor.darker()), new EmptyBorder(4, 8, 4, 8)));
      } else {
         b.setBackground(new Color(245, 245, 245));
         b.setForeground(baseColor);
         b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(220, 220, 220)), new EmptyBorder(4, 8, 4, 8)));
      }
   }

   private void updateLineLimit() {
      String sel = (String)this.lineLimitBox.getSelectedItem();
      if (sel != null) {
         if ("无限制".equals(sel)) {
            this.maxEntries = -1;
         } else {
            try {
               this.maxEntries = Integer.parseInt(sel);
            } catch (Exception var3) {
            }
         }

         this.tableModel.setMaxEntries(this.maxEntries);
      }
   }

   private void applyFiltersAndMaybeResize() {
      this.applyFilters();
      if (this.autoResizeBox.isSelected()) {
         this.autoResizeColumns();
      }
   }

   private void applyFilters() {
      final String text = this.searchField.getText();
      final Set<Level> levels = new HashSet<>(this.selectedLevels);

      try {
         this.sorter
            .setRowFilter(
               new RowFilter<LogPanel.LogTableModel, Integer>() {
                  {
                     Objects.requireNonNull(LogPanel.this);
                  }

                  @Override
                  public boolean include(Entry<? extends LogPanel.LogTableModel, ? extends Integer> entry) {
                     LogPanel.LogRow r = LogPanel.this.tableModel.getRow(entry.getIdentifier());
                     if (r == null) {
                        return false;
                     } else if (levels.isEmpty()) {
                        return false;
                     } else if (r.level == null || !levels.contains(r.level)) {
                        return false;
                     } else if (text != null && !text.isEmpty()) {
                        String q = text.toLowerCase();
                        return r.message != null && r.message.toLowerCase().contains(q)
                           || r.logger != null && r.logger.toLowerCase().contains(q)
                           || r.thread != null && r.thread.toLowerCase().contains(q);
                     } else {
                        return true;
                     }
                  }
               }
            );
      } catch (PatternSyntaxException var4) {
      }
   }

   private LogPanel.LogRow createLogRow(LogEvent event) {
      return event == null
         ? null
         : new LogPanel.LogRow(
            TIME_FMT.format(new Date(event.getTimeMillis())), event.getLevel(), event.getThreadName(), event.getLoggerName(), buildMessage(event)
         );
   }

   private void addLogRow(LogPanel.LogRow row) {
      if (row != null) {
         this.tableModel.addRow(row);
         if (row.level == Level.FATAL) {
            this.fatalCount++;
         } else if (row.level == Level.ERROR) {
            this.errorCount++;
         } else if (row.level == Level.WARN) {
            this.warnCount++;
         } else if (row.level == Level.INFO) {
            this.infoCount++;
         } else if (row.level == Level.DEBUG) {
            this.debugCount++;
         } else if (row.level == Level.TRACE) {
            this.traceCount++;
         }

         this.updateStatsLabels();
      }
   }

   private void onLogEvent(LogEvent event) {
      if (event != null) {
         SwingUtilities.invokeLater(() -> {
            this.addLogRow(this.createLogRow(event));
            if (this.autoScrollBox.isSelected()) {
               this.scrollToBottom();
            }

            if (this.autoResizeBox.isSelected()) {
               this.autoResizeColumns();
            }
         });
      }
   }

   private static String buildMessage(LogEvent event) {
      String msg = event.getMessage() != null ? event.getMessage().getFormattedMessage() : "";
      if (event.getThrown() != null) {
         StringWriter sw = new StringWriter();
         PrintWriter pw = new PrintWriter(sw);
         event.getThrown().printStackTrace(pw);
         pw.flush();
         msg = msg + "\n" + sw;
      }

      return msg;
   }

   private void updateStatsLabels() {
      this.fatalChip.setText(this.fatalCount + " fatals");
      this.errorChip.setText(this.errorCount + " errors");
      this.warnChip.setText(this.warnCount + " warns");
      this.infoChip.setText(this.infoCount + " infos");
      this.debugChip.setText(this.debugCount + " debugs");
      this.traceChip.setText(this.traceCount + " traces");
      this.updateChipStyle(this.fatalChip, new Color(190, 0, 0));
      this.updateChipStyle(this.errorChip, new Color(220, 53, 69));
      this.updateChipStyle(this.warnChip, new Color(255, 140, 0));
      this.updateChipStyle(this.infoChip, new Color(100, 100, 100));
      this.updateChipStyle(this.debugChip, new Color(0, 102, 204));
      this.updateChipStyle(this.traceChip, new Color(180, 180, 180));
   }

   private void scrollToBottom() {
      int last = this.table.getRowCount() - 1;
      if (last >= 0) {
         this.table.scrollRectToVisible(this.table.getCellRect(last, 0, true));
      }
   }

   private void exportLogs() {
      JFileChooser fc = new JFileChooser();
      fc.setSelectedFile(new File("logs-export.txt"));
      int r = fc.showSaveDialog(this);
      if (r == 0) {
         File f = fc.getSelectedFile();

         try (FileWriter fw = new FileWriter(f)) {
            for (int i = 0; i < this.tableModel.getRowCount(); i++) {
               LogPanel.LogRow row = this.tableModel.getRow(i);
               if (row != null) {
                  fw.write(String.format("%s [%s] %-5s %s - %s%n", row.time, row.thread, row.level, row.logger, row.message.replace('\n', ' ')));
               }
            }

            fw.flush();
            JOptionPane.showMessageDialog(this, "已导出到: " + f.getAbsolutePath());
         } catch (Exception var9) {
            JOptionPane.showMessageDialog(this, "导出失败: " + var9.getMessage(), "错误", 0);
         }
      }
   }

   private void clearLogs() {
      this.tableModel.clear();
      this.fatalCount = this.errorCount = this.warnCount = this.infoCount = this.debugCount = this.traceCount = 0;
      this.updateStatsLabels();
      if (this.autoResizeBox.isSelected()) {
         this.autoResizeColumns();
      }
   }

   @Override
   public void addNotify() {
      super.addNotify();
      LogCapture.addListener(this.listener);
   }

   @Override
   public void removeNotify() {
      LogCapture.removeListener(this.listener);
      super.removeNotify();
   }

   private void autoResizeColumns() {
      if (this.table.getColumnModel().getColumnCount() >= 5) {
         int padding = 4;
         int[] widths = new int[4];
         TableCellRenderer headerRenderer = this.table.getTableHeader() != null ? this.table.getTableHeader().getDefaultRenderer() : null;
         int rowCount = this.table.getRowCount();
         int sample = Math.min(rowCount, 500);

         for (int col = 0; col < 4; col++) {
            TableColumn column = this.table.getColumnModel().getColumn(col);
            int width = 0;
            Object headerValue = column.getHeaderValue();
            if (headerRenderer != null) {
               Component headerComp = headerRenderer.getTableCellRendererComponent(this.table, headerValue, false, false, 0, col);
               width = Math.max(width, headerComp.getPreferredSize().width);
            } else if (headerValue != null) {
               width = Math.max(width, headerValue.toString().length() * this.table.getFontMetrics(this.table.getFont()).charWidth('字'));
            }

            if (sample > 0) {
               int step = Math.max(1, rowCount / sample);
               int r = 0;

               for (int counted = 0; r < rowCount && counted < sample; counted++) {
                  TableCellRenderer cellRenderer = this.table.getCellRenderer(r, col);
                  Component comp = this.table.prepareRenderer(cellRenderer, r, col);
                  width = Math.max(width, comp.getPreferredSize().width);
                  r += step;
               }
            }

            width += 4;
            column.setMinWidth(width);
            column.setPreferredWidth(width);
            column.setMaxWidth(width + 16);
            widths[col] = width;
         }

         int viewportWidth = 0;
         Container parent = this.table.getParent();
         if (parent instanceof JViewport) {
            Dimension ext = ((JViewport)parent).getExtentSize();
            viewportWidth = ext != null ? ext.width : parent.getWidth();
         }

         if (viewportWidth <= 0) {
            viewportWidth = Math.max(this.table.getVisibleRect().width, this.table.getWidth());
         }

         int sumOthers = widths[0] + widths[1] + widths[2] + widths[3];
         TableColumn msgCol = this.table.getColumnModel().getColumn(4);
         int minMsg = viewportWidth > 0 ? (int)Math.round(viewportWidth * 0.5) : 300;
         boolean needScroll = viewportWidth > 0 && sumOthers + minMsg > viewportWidth;
         if (needScroll) {
            this.table.setAutoResizeMode(0);
            msgCol.setMinWidth(minMsg);
            msgCol.setPreferredWidth(minMsg);
            msgCol.setMaxWidth(Integer.MAX_VALUE);
         } else {
            this.table.setAutoResizeMode(2);
            int targetMsg = Math.max(minMsg, viewportWidth - sumOthers);
            msgCol.setMinWidth(80);
            msgCol.setPreferredWidth(targetMsg);
            msgCol.setMaxWidth(Integer.MAX_VALUE);
         }

         this.table.doLayout();
         this.table.revalidate();
         this.table.repaint();
      }
   }

   private void showDetailDialog(LogPanel.LogRow row) {
      JTextArea textArea = new JTextArea(20, 80);
      textArea.setEditable(false);
      textArea.setFont(new Font("Monospaced", 0, 12));
      textArea.setText(row.message);
      JScrollPane sp = new JScrollPane(textArea);
      sp.setPreferredSize(new Dimension(800, 400));
      JOptionPane.showMessageDialog(this, sp, String.format("%s [%s] %s", row.level, row.thread, row.logger), -1);
   }

   private static class LogCellRenderer extends DefaultTableCellRenderer {
      private final LogPanel.LogTableModel model;
      private final Color fatal = new Color(241, 181, 181);
      private final Color error = new Color(255, 216, 216);
      private final Color warn = new Color(255, 251, 220);
      private final Color info = Color.WHITE;
      private final Color debug = new Color(222, 237, 250);
      private final Color trace = new Color(240, 240, 240);
      private final Font mono = new Font("Monospaced", 0, 12);

      public LogCellRenderer(LogPanel.LogTableModel model) {
         this.model = model;
      }

      @Override
      public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
         Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
         int modelRow = table.convertRowIndexToModel(row);
         LogPanel.LogRow r = this.model.getRow(modelRow);
         if (!isSelected) {
            Color bg;
            if (r != null && r.level != null) {
               String var11 = r.level.name();

               bg = switch (var11) {
                  case "FATAL" -> this.fatal;
                  case "ERROR" -> this.error;
                  case "WARN" -> this.warn;
                  case "INFO" -> this.info;
                  case "DEBUG" -> this.debug;
                  case "TRACE" -> this.trace;
                  default -> this.trace;
               };
            } else {
               bg = this.trace;
            }

            c.setBackground(bg);
         }

         if (column == 4) {
            this.setFont(this.mono);
         } else {
            this.setFont(table.getFont());
         }

         return c;
      }
   }

   private static class LogRow {
      final String time;
      final Level level;
      final String thread;
      final String logger;
      final String message;

      private LogRow(String time, Level level, String thread, String logger, String message) {
         this.time = time;
         this.level = level;
         this.thread = thread;
         this.logger = logger;
         this.message = message;
      }
   }

   private static class LogTableModel extends AbstractTableModel {
      private final List<LogPanel.LogRow> rows = new ArrayList<>();
      private int maxEntries = 1000;

      public void setMaxEntries(int max) {
         this.maxEntries = max;
         if (this.maxEntries > 0 && this.rows.size() > this.maxEntries) {
            int remove = this.rows.size() - this.maxEntries;

            for (int i = 0; i < remove; i++) {
               this.rows.remove(0);
            }

            this.fireTableDataChanged();
         }
      }

      public void addRow(LogPanel.LogRow row) {
         this.rows.add(row);
         if (this.maxEntries > 0 && this.rows.size() > this.maxEntries) {
            int remove = this.rows.size() - this.maxEntries;

            for (int i = 0; i < remove; i++) {
               this.rows.remove(0);
            }

            this.fireTableDataChanged();
         } else {
            int idx = this.rows.size() - 1;
            this.fireTableRowsInserted(idx, idx);
         }
      }

      public LogPanel.LogRow getRow(int index) {
         return index >= 0 && index < this.rows.size() ? this.rows.get(index) : null;
      }

      public void clear() {
         this.rows.clear();
         this.fireTableDataChanged();
      }

      @Override
      public int getRowCount() {
         return this.rows.size();
      }

      @Override
      public int getColumnCount() {
         return LogPanel.COLS.length;
      }

      @Override
      public String getColumnName(int column) {
         return LogPanel.COLS[column];
      }

      @Override
      public Object getValueAt(int rowIndex, int columnIndex) {
         LogPanel.LogRow row = this.rows.get(rowIndex);
         return switch (columnIndex) {
            case 0 -> row.time;
            case 1 -> row.level;
            case 2 -> row.thread;
            case 3 -> row.logger;
            case 4 -> row.message;
            default -> "";
         };
      }

      @Override
      public Class<?> getColumnClass(int columnIndex) {
         return columnIndex == 1 ? Level.class : String.class;
      }
   }
}
