package com.ui;

import com.Core;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Student's live attendance history, month calendar and RFID activity. */
public class MyAttendancePanel extends Ui.Page {

    private static final String[] COLS = {"Date", "Time in", "Time out", "Status", "Remarks"};
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final Ui.DataTable records = new Ui.DataTable(COLS, new Object[0][]).pills(3).widths(100, 90, 90, 90, 150);
    private final JComboBox<String> monthFilter = Ui.combo(monthOptions());
    private final JComboBox<String> statusFilter = Ui.combo("All statuses", "Present", "Late", "Absent", "Excused");
    private final JLabel recordsState = Ui.muted("Loading records…");
    private final JLabel footLbl = Ui.small("Loading records…");
    private final JPanel statsHolder = holder("Loading your summary…");
    private final JPanel calendarHolder = holder("Loading calendar…");
    private final JPanel todayHolder = holder("Loading today's status…");
    private final JPanel periodHolder = holder("Loading summary…");
    private final JPanel tapsHolder = holder("Loading tap log…");

    private int recordsSeq;
    private int shownCount;
    private int totalDays;

    private record Load(Core.StudentOverview overview, List<Object[]> taps, String notice) {}

    public MyAttendancePanel() {
        block(Ui.header("Workspace / My attendance", "My attendance history", "See your daily record and how your attendance is doing."), 0);
        block(statsHolder, 18);
        block(Ui.cols(16, new double[]{2, 1}, Ui.stack(16, calendarCard(), recordCard()),
                Ui.stack(16, todayCard(), periodCard(), tapsCard())), 16);
        finish();

        monthFilter.addActionListener(e -> loadRecords());
        statusFilter.addActionListener(e -> loadRecords());
        loadRecords();
        Core.async(() -> {
            Core.StudentOverview ov = null;
            String notice = null;
            try { ov = Core.studentOverview(); }
            catch (Core.UserError e) { notice = e.getMessage(); }
            return new Load(ov, Core.myTaps(5), notice);
        }, this::apply, err -> failed(Core.describe(err)));
    }

    private static String[] monthOptions() {
        String[] out = new String[5];
        out[0] = "All time";
        for (int i = 1; i < out.length; i++) out[i] = YearMonth.now().minusMonths(i - 1).format(MONTH);
        return out;
    }

    private static JPanel holder(String loading) {
        JPanel p = Ui.transparent(new BorderLayout());
        p.add(Ui.muted(loading), BorderLayout.CENTER);
        return p;
    }

    private static void fill(JPanel holder, JComponent content) {
        holder.removeAll();
        holder.add(content, BorderLayout.CENTER);
        holder.revalidate();
        holder.repaint();
    }

    private static String days(int n) { return n + (n == 1 ? " day" : " days"); }

    private JComponent calendarCard() {
        JPanel legend = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        legend.add(Ui.legend(Ui.p().accent(), "Present"));
        legend.add(Ui.legend(Ui.p().warning(), "Absent"));
        legend.add(Ui.legend(Ui.p().muted(), "Excused"));
        Ui.Card c = Ui.card("Attendance calendar", YearMonth.now().format(MONTH), legend);
        c.body.add(calendarHolder, BorderLayout.CENTER);
        return c;
    }

    private JComponent recordCard() {
        JButton download = Ui.outline("Download record ↓");
        download.addActionListener(e -> export());
        Ui.Card c = Ui.card("Daily attendance record", "Every recorded school day for the selected month.", download);
        JPanel footer = Ui.transparent(new BorderLayout());
        footer.setBorder(new EmptyBorder(10, 0, 0, 0));
        footer.add(footLbl, BorderLayout.WEST);
        c.body.add(Ui.stack(12, Ui.filters(monthFilter, statusFilter), Ui.tableView(records), recordsState, footer));
        return c;
    }

    private JComponent todayCard() {
        Ui.Card c = Ui.card("Today's status", null, null);
        c.body.add(todayHolder, BorderLayout.NORTH);
        return c;
    }

    private JComponent periodCard() {
        Ui.Card c = Ui.card("Attendance summary", null, null);
        c.body.add(periodHolder, BorderLayout.NORTH);
        return c;
    }

    private JComponent tapsCard() {
        Ui.Card c = Ui.card("Recent RFID taps", "Your latest card activity.", null);
        c.body.add(tapsHolder, BorderLayout.NORTH);
        return c;
    }

    private void loadRecords() {
        int seq = ++recordsSeq;
        String status = (String) statusFilter.getSelectedItem();
        int monthsBack = monthFilter.getSelectedIndex() <= 0 ? -1 : monthFilter.getSelectedIndex() - 1;
        recordsState.setVisible(true);
        recordsState.setText("Loading records…");
        footLbl.setText("Loading records…");
        Core.async(() -> Core.myRecords(status, monthsBack), rows -> {
            if (seq != recordsSeq) return;
            ((DefaultTableModel) records.getModel()).setDataVector(Core.cells(rows), COLS);
            records.widths(100, 90, 90, 90, 150);
            shownCount = rows.size();
            recordsState.setVisible(rows.isEmpty());
            recordsState.setText("No attendance records match this filter.");
            updateFooter();
        }, err -> {
            if (seq != recordsSeq) return;
            recordsState.setVisible(true);
            recordsState.setText("Could not load records: " + Core.describe(err));
            footLbl.setText("Records unavailable");
        });
    }

    private void updateFooter() {
        footLbl.setText("Showing " + shownCount + (totalDays > 0 ? " of " + totalDays : "")
                + " recorded " + (shownCount == 1 ? "day" : "days"));
    }

    private void apply(Load load) {
        Core.StudentOverview ov = load.overview();
        int attended = ov == null ? 0 : ov.attended();
        int absent = ov == null ? 0 : ov.absent();
        int excused = ov == null ? 0 : ov.excused();
        totalDays = ov == null ? 0 : ov.totalDays();
        String rate = ov == null ? "0%" : ov.rate();

        JComponent stats = Ui.equal(16,
                Ui.statCard("Attendance rate", rate, attended + " of " + totalDays + " school days", Ui.Kind.DOC),
                Ui.statCard("Present days", String.valueOf(attended), "Present + late", Ui.Kind.CHECK),
                Ui.statCard("Absent days", String.valueOf(absent), "Unexcused absences", Ui.Kind.CLOCK),
                Ui.statCard("Excused days", String.valueOf(excused), days(excused) + " approved", Ui.Kind.CALENDAR));
        fill(statsHolder, load.notice() == null ? stats : Ui.stack(12, Ui.note(load.notice(), 620), stats));

        Map<Integer, Character> states = ov == null || ov.calendarStates() == null || ov.calendarStates().isBlank()
                ? new HashMap<>() : Ui.states(ov.calendarStates());
        fill(calendarHolder, Ui.stack(8,
                Ui.monthCalendar(YearMonth.now(), states, LocalDate.now().getDayOfMonth()),
                Ui.small("Attendance is recorded automatically via RFID.")));

        String status = ov == null ? "Not in yet" : ov.status();
        String timeIn = ov == null ? "—" : ov.timeIn();
        String timeOut = ov == null ? "Not yet" : ov.timeOut();
        boolean hasOut = !"Not yet".equals(timeOut) && !"—".equals(timeOut);
        List<JComponent> today = new ArrayList<>();
        today.add(Ui.flow(0, Ui.pill("●  " + status, Ui.toneFor(status))));
        today.add(Ui.equal(10,
                Ui.stack(3, Ui.small("Time in"), Ui.label(timeIn, Font.BOLD, 22f, Ui.p().text())),
                Ui.stack(3, Ui.small("Time out"), hasOut
                        ? Ui.label(timeOut, Font.BOLD, 22f, Ui.p().text())
                        : Ui.label(timeOut, Font.PLAIN, 18f, Ui.p().muted()))));
        if (ov != null) {
            today.add(Ui.sep());
            today.add(Ui.plain(ov.classLine()));
            today.add(Ui.small(ov.scheduleLine()));
            today.add(Ui.label(ov.cardLine(), Font.PLAIN, 11f, Ui.p().accent()));
        }
        fill(todayHolder, Ui.stack(12, today.toArray(new JComponent[0])));

        double fraction = totalDays == 0 ? 0 : (double) attended / totalDays;
        fill(periodHolder, Ui.stack(10, Ui.progress(fraction, Ui.p().accent()),
                Ui.kv("Present", days(attended)), Ui.kv("Absent", days(absent)), Ui.kv("Excused", days(excused)),
                Ui.link("View excused days →", "Excused days")));

        if (load.taps().isEmpty()) {
            fill(tapsHolder, Ui.muted("No card taps recorded yet."));
        } else {
            JComponent[] tapRows = new JComponent[load.taps().size()];
            for (int i = 0; i < tapRows.length; i++) {
                Object[] tap = load.taps().get(i);
                JPanel row = Ui.transparent(new BorderLayout(12, 0));
                row.add(Ui.small(String.valueOf(tap[0])), BorderLayout.WEST);
                row.add(Ui.pill(String.valueOf(tap[1])), BorderLayout.EAST);
                tapRows[i] = row;
            }
            fill(tapsHolder, Ui.stack(8, tapRows));
        }
        updateFooter();
    }

    private void failed(String message) {
        fill(statsHolder, Ui.note("Could not load your attendance: " + message, 620));
        fill(calendarHolder, Ui.muted("Calendar unavailable."));
        fill(todayHolder, Ui.muted("No status to show."));
        fill(periodHolder, Ui.muted("Summary unavailable."));
        fill(tapsHolder, Ui.muted("Tap log unavailable."));
    }

    private void export() {
        DefaultTableModel m = (DefaultTableModel) records.getModel();
        if (m.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "There are no records to export for this filter yet.",
                    "Download record", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Object[][] data = new Object[m.getRowCount()][m.getColumnCount()];
        for (int r = 0; r < m.getRowCount(); r++)
            for (int c = 0; c < m.getColumnCount(); c++) data[r][c] = m.getValueAt(r, c);
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("my-attendance.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        final File file = chooser.getSelectedFile();
        Core.async(() -> { Core.exportCsv(file, COLS, data); return Boolean.TRUE; },
                ok -> JOptionPane.showMessageDialog(this, "Record saved to " + file.getName(),
                        "Download record", JOptionPane.INFORMATION_MESSAGE),
                err -> JOptionPane.showMessageDialog(this, Core.describe(err),
                        "Export failed", JOptionPane.ERROR_MESSAGE));
    }
}