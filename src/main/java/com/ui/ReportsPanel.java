package com.ui;

import com.Core;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Locale;

public class ReportsPanel extends Ui.Page {

    private static final String[] COLS = {"Section", "Enrolled", "Attended", "Absent", "Excused", "Rate"};

    private final JComboBox<Core.Item> sectionCombo = Ui.fixH(new JComboBox<>(), 34);
    private final JTextField dateField = Ui.field("YYYY-MM-DD", 12);
    private final Ui.DataTable table = new Ui.DataTable(COLS, new Object[0][]);
    private final JLabel countLabel = Ui.small("Loading…");
    private final JLabel avgVal = statValue();
    private final JLabel absentVal = statValue();
    private final JLabel excusedVal = statValue();
    private final JLabel overVal = statValue();
    private final JPanel chartHost = Ui.transparent(new BorderLayout());

    private Object[][] currentRows = new Object[0][];
    private int rowSeq;

    public ReportsPanel() {
        dateField.setText(LocalDate.now().toString());
        table.setAutoCreateRowSorter(true);
        TableRowSorter<?> sorter = (TableRowSorter<?>) table.getRowSorter();
        Comparator<Object> ints = Comparator.comparingInt(o -> Integer.parseInt(String.valueOf(o)));
        for (int c = 1; c <= 4; c++) sorter.setComparator(c, ints);
        sorter.setComparator(5, Comparator.comparingDouble(o ->
                Double.parseDouble(String.valueOf(o).replace("%", ""))));
        sectionCombo.addActionListener(e -> loadRows());
        dateField.addActionListener(e -> loadRows());

        block(Ui.header("Workspace / Reports", "Reports", "Daily and weekly summaries you can export."), 0);
        block(Ui.equal(16,
                stat("Average attendance", avgVal, "This week", Ui.Kind.CHECK),
                stat("Total absences", absentVal, "Today", Ui.Kind.CLOCK),
                stat("Excused absences", excusedVal, "Today", Ui.Kind.CALENDAR),
                stat("Over the limit", overVal, "Students to review", Ui.Kind.WARN)), 18);
        block(Ui.cols(16, new double[]{2, 1}, summaryCard(), trendCard()), 16);
        finish();
        loadOverview();
    }

    private JComponent summaryCard() {
        JButton export = Ui.primary("Export report ↓");
        JMenuItem csvItem = new JMenuItem("CSV");
        csvItem.addActionListener(e -> exportReport(false));
        JMenuItem excelItem = new JMenuItem("Excel");
        excelItem.addActionListener(e -> exportReport(true));
        JPopupMenu formats = new JPopupMenu();
        formats.add(csvItem);
        formats.add(excelItem);
        export.addActionListener(e -> formats.show(export, 0, export.getHeight()));
        Ui.Card c = Ui.card("Daily summary", "Attendance per section for the selected day.", export);
        JButton apply = Ui.outline("Apply");
        apply.addActionListener(e -> loadRows());
        JLabel csv = Ui.link("CSV →", null);
        csv.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { exportReport(false); }
        });
        JLabel excel = Ui.link("Excel →", null);
        excel.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { exportReport(true); }
        });
        JPanel footer = Ui.transparent(new BorderLayout());
        footer.setBorder(new javax.swing.border.EmptyBorder(10, 0, 0, 0));
        footer.add(countLabel, BorderLayout.WEST);
        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(csv);
        right.add(Box.createHorizontalStrut(12));
        right.add(excel);
        footer.add(right, BorderLayout.EAST);
        c.body.add(Ui.stack(12, Ui.filters(sectionCombo, dateField, apply),
                Ui.tableView(table), footer), BorderLayout.CENTER);
        return c;
    }

    private JComponent trendCard() {
        Ui.Card c = Ui.card("Weekly trend", "Attendance rate, Monday to Friday.", Ui.pill("This week", Ui.Tone.NEUTRAL));
        chartHost.add(Ui.small("Loading weekly trend…"), BorderLayout.CENTER);
        c.body.add(chartHost, BorderLayout.CENTER);
        return c;
    }

    private void loadOverview() {
        Core.async(Core::reportsOverview, ov -> {
            avgVal.setText(String.format(Locale.ROOT, "%.1f%%", ov.weekAverage()));
            absentVal.setText(String.valueOf(ov.absentToday()));
            excusedVal.setText(String.valueOf(ov.excusedToday()));
            overVal.setText(String.valueOf(ov.overLimit()));
            DefaultComboBoxModel<Core.Item> model = new DefaultComboBoxModel<>();
            for (Core.Item item : ov.sectionItems()) model.addElement(item);
            sectionCombo.setModel(model);
            sectionCombo.setPreferredSize(null);
            sectionCombo.setPrototypeDisplayValue(new Core.Item(null, "11 TechPro C"));
            Ui.fixH(sectionCombo, 34);
            chartHost.removeAll();
            chartHost.add(new Ui.BarChart(ov.week().labels(), ov.week().rates(), 230), BorderLayout.CENTER);
            chartHost.revalidate();
            chartHost.repaint();
            loadRows();
        }, e -> {
            countLabel.setText("Could not load reports");
            error("Could not load reports", e);
        });
    }

    private void loadRows() {
        LocalDate date;
        try { date = Core.parseDate(dateField.getText()); }
        catch (RuntimeException e) { error("Invalid report date", e); return; }
        Core.Item chosen = (Core.Item) sectionCombo.getSelectedItem();
        Integer sectionId = chosen == null ? null : chosen.id();
        final int my = ++rowSeq;
        Core.async(() -> Core.reportRows(sectionId, date), list -> {
            if (my != rowSeq) return;
            currentRows = list.toArray(new Object[0][]);
            ((DefaultTableModel) table.getModel()).setDataVector(currentRows, COLS);
            countLabel.setText(currentRows.length + (currentRows.length == 1 ? " section" : " sections")
                    + " · " + Core.longDate(date));
        }, e -> {
            if (my != rowSeq) return;
            countLabel.setText("Could not load the summary");
            error("Could not load the summary", e);
        });
    }

    private void exportReport(boolean excel) {
        if (currentRows.length == 0) {
            JOptionPane.showMessageDialog(window(), "Nothing to export. Run a report first.",
                    "Export report", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String[] header = COLS.clone();
        Object[][] data = currentRows.clone();
        String extension = excel ? "xlsx" : "csv";
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Export attendance report");
        fc.setFileFilter(new FileNameExtensionFilter(excel ? "Excel workbooks" : "CSV files", extension));
        fc.setSelectedFile(new File("attendance-report-" + dateField.getText().trim() + "." + extension));
        if (fc.showSaveDialog(window()) != JFileChooser.APPROVE_OPTION) return;
        File selected = fc.getSelectedFile();
        File file = selected.getName().toLowerCase(Locale.ROOT).endsWith("." + extension)
                ? selected : new File(selected.getParentFile(), selected.getName() + "." + extension);
        if (file.exists() && JOptionPane.showConfirmDialog(window(),
                "Replace the existing file\n" + file.getAbsolutePath() + "?", "Export report",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        Core.async(() -> {
            if (excel) Core.exportXlsx(file, "Daily attendance " + dateField.getText().trim(), header, data);
            else Core.exportCsv(file, header, data);
            return file;
        }, done -> JOptionPane.showMessageDialog(window(), "Report exported to\n" + done.getAbsolutePath(),
                "Export report", JOptionPane.INFORMATION_MESSAGE),
                e -> error("Could not export report", e));
    }

    private void error(String title, Throwable e) {
        JOptionPane.showMessageDialog(window(), Core.describe(e), title, JOptionPane.ERROR_MESSAGE);
    }

    private Window window() { return SwingUtilities.getWindowAncestor(this); }

    private static JLabel statValue() { return Ui.label("…", Font.BOLD, 30f, Ui.p().text()); }

    private static JComponent stat(String label, JLabel value, String sub, Ui.Kind kind) {
        Ui.Card c = Ui.card(null, null, null);
        JPanel top = Ui.transparent(new BorderLayout());
        top.add(Ui.muted(label), BorderLayout.WEST);
        top.add(new JLabel(Ui.icon(kind, 16, Ui.p().muted())), BorderLayout.EAST);
        c.body.add(Ui.stack(4, top, value, Ui.small(sub)), BorderLayout.CENTER);
        return c;
    }
}