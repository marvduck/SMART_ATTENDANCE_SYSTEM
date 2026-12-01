package com.ui;

import com.Core;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;

public class SchedulePanel extends Ui.Page {

    private final JPanel stats = Ui.transparent(new BorderLayout());
    private final JPanel footerHost = Ui.transparent(new BorderLayout());
    private final Ui.Card detail = Ui.card("Schedule details", "Select a class to review or remove it.", null);
    private final Ui.DataTable table = new Ui.DataTable(
            new String[]{"Section", "Subject", "Day", "Time", "Teacher", "Action"}, new Object[0][])
            .links(5).widths(110, 130, 80, 130, 120, 60);
    private final JComboBox<Core.Item> sectionFilter = itemCombo(List.of(new Core.Item(null, "All sections")));
    private final JComboBox<String> dayFilter = Ui.combo("All days", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday");
    private final JLabel resultCount = Ui.small("Loading…");
    private final JLabel tableState = Ui.muted("Loading schedules…");

    private List<Core.Item> sectionItems = List.of();
    private List<Core.Item> teacherItems = List.of();
    private List<Core.Row> rows = List.of();
    private Integer selectedScheduleId;
    private int rowRequest;
    private boolean syncing;

    public SchedulePanel() {
        block(Ui.header("Workspace / Class schedules", "Class schedules", "These schedules are used to verify RFID scans."), 0);
        setStats(
                Ui.statCard("Schedules", "…", "Loading…", Ui.Kind.CALENDAR),
                Ui.statCard("Sections covered", "…", "Loading…", Ui.Kind.CHECK),
                Ui.statCard("Teachers assigned", "…", "Loading…", Ui.Kind.PEOPLE),
                Ui.statCard("Early tap window", "…", "Before class start", Ui.Kind.CLOCK));
        block(stats, 18);
        block(Ui.cols(16, new double[]{2, 1}, listCard(), detailCard()), 16);
        finish();
        wireFilters();
        reload();
    }

    private JComponent listCard() {
        JButton add = Ui.primary("+  Add schedule");
        add.addActionListener(e -> addDialog());
        Ui.Card c = Ui.card("Schedules", "Taps outside these times are flagged as out of bounds.", add);
        JPanel bar = Ui.transparent(new BorderLayout());
        bar.add(Ui.filters(sectionFilter, dayFilter), BorderLayout.WEST);
        bar.add(resultCount, BorderLayout.EAST);
        setFooter("Loading schedules…");
        c.body.add(Ui.stack(12, bar, tableState, Ui.tableView(table), footerHost));
        return c;
    }

    private JComponent detailCard() {
        resetDetail();
        return detail;
    }

    private void wireFilters() {
        sectionFilter.addActionListener(e -> { if (!syncing) reloadRows(); });
        dayFilter.addActionListener(e -> { if (!syncing) reloadRows(); });
        table.setAutoCreateRowSorter(true);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int viewRow = table.rowAtPoint(e.getPoint());
                if (viewRow < 0) return;
                int modelRow = table.convertRowIndexToModel(viewRow);
                if (modelRow < 0 || modelRow >= rows.size()) return;
                Core.Row row = rows.get(modelRow);
                selectedScheduleId = (Integer) row.key();
                renderDetail(row);
                if (table.columnAtPoint(e.getPoint()) == 5) confirmDelete(row);
            }
        });
    }

    private void reload() {
        Core.async(Core::schedulesOverview, this::applyOverview, this::showError);
        reloadRows();
    }

    private void applyOverview(Core.Schedules o) {
        sectionItems = o.sectionItems();
        teacherItems = o.teacherItems();
        Core.Item chosen = (Core.Item) sectionFilter.getSelectedItem();
        Integer keep = chosen == null ? null : chosen.id();
        List<Core.Item> items = new ArrayList<>();
        items.add(new Core.Item(null, "All sections"));
        items.addAll(sectionItems);
        syncing = true;
        sectionFilter.setModel(new DefaultComboBoxModel<>(items.toArray(new Core.Item[0])));
        for (int i = 0; i < sectionFilter.getItemCount(); i++)
            if (java.util.Objects.equals(sectionFilter.getItemAt(i).id(), keep)) { sectionFilter.setSelectedIndex(i); break; }
        syncing = false;
        setStats(
                Ui.statCard("Schedules", fmt(o.count()), "Across all sections", Ui.Kind.CALENDAR),
                Ui.statCard("Sections covered", fmt(o.sectionsCovered()),
                        o.sectionsCovered() == sectionItems.size() && !sectionItems.isEmpty()
                                ? "Every section has classes" : "Sections with at least one class", Ui.Kind.CHECK),
                Ui.statCard("Teachers assigned", fmt(o.teachers()), "Teaching at least one class", Ui.Kind.PEOPLE),
                Ui.statCard("Early tap window", o.earlyWindow(), "Before class start", Ui.Kind.CLOCK));
    }

    private void reloadRows() {
        Core.Item sec = (Core.Item) sectionFilter.getSelectedItem();
        Integer sectionId = sec == null ? null : sec.id();
        DayOfWeek day = dayFilter.getSelectedIndex() <= 0 ? null : DayOfWeek.of(dayFilter.getSelectedIndex());
        int request = ++rowRequest;
        tableState.setText("Loading schedules…");
        tableState.setVisible(true);
        Core.async(() -> Core.scheduleRows(sectionId, day), found -> {
            if (request != rowRequest) return;
            rows = found;
            DefaultTableModel m = (DefaultTableModel) table.getModel();
            m.setRowCount(0);
            for (Core.Row r : rows) m.addRow(r.cells());
            resultCount.setText(rows.size() + (rows.size() == 1 ? " result" : " results"));
            setFooter(rows.isEmpty() ? "No schedules to show"
                    : "Showing " + rows.size() + (rows.size() == 1 ? " schedule" : " schedules"));
            tableState.setText("No schedules match the current filters. Add a class to get started.");
            tableState.setVisible(rows.isEmpty());
            tableState.getParent().revalidate();
            if (selectedScheduleId != null) {
                Core.Row match = null;
                for (Core.Row r : rows) if (selectedScheduleId.equals(r.key())) { match = r; break; }
                if (match != null) renderDetail(match); else resetDetail();
            }
        }, this::showError);
    }

    private void renderDetail(Core.Row row) {
        Object[] c = row.cells();
        JButton delete = Ui.outline("Delete schedule");
        delete.addActionListener(e -> confirmDelete(row));
        setDetail(Ui.stack(12,
                Ui.field("Section", String.valueOf(c[0])),
                Ui.field("Subject", String.valueOf(c[1])),
                Ui.field("Day", String.valueOf(c[2])),
                Ui.field("Time", String.valueOf(c[3])),
                Ui.field("Teacher", String.valueOf(c[4])),
                Ui.note("A section cannot have two classes that overlap on the same day.", 250),
                delete));
    }

    private void resetDetail() {
        selectedScheduleId = null;
        setDetail(Ui.stack(12, Ui.note("Select a schedule in the table to review it, or add a new class.", 250)));
    }

    private void setDetail(JComponent content) {
        detail.body.removeAll();
        detail.body.add(content, BorderLayout.NORTH);
        detail.body.revalidate();
        detail.body.repaint();
    }

    private void addDialog() {
        JComboBox<Core.Item> sectionIn = itemCombo(sectionItems);
        JComboBox<Core.Item> teacherIn = itemCombo(teacherChoices());
        JTextField subject = Ui.field("e.g. CompPro", 16);
        JComboBox<String> dayIn = Ui.combo("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday");
        JTextField start = Ui.field("08:00", 6);
        start.setText("08:00");
        JTextField end = Ui.field("10:00", 6);
        end.setText("10:00");
        JPanel form = Ui.stack(10,
                Ui.labeled("Section", sectionIn),
                Ui.labeled("Teacher", teacherIn),
                Ui.labeled("Subject", subject),
                Ui.labeled("Day", dayIn),
                Ui.equal(10, Ui.labeled("Start (HH:mm)", start), Ui.labeled("End (HH:mm)", end)),
                Ui.note("A section cannot have two classes that overlap on the same day.", 260));
        if (sectionItems.isEmpty()) {
            JOptionPane.showMessageDialog(window(), "Create a section first on the Teachers & sections screen.",
                    "No sections yet", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (JOptionPane.showConfirmDialog(window(), form, "Add schedule",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        Core.Item sec = (Core.Item) sectionIn.getSelectedItem();
        Core.Item tea = (Core.Item) teacherIn.getSelectedItem();
        Integer sectionId = sec == null ? null : sec.id();
        Integer teacherId = tea == null ? null : tea.id();
        DayOfWeek day = DayOfWeek.of(dayIn.getSelectedIndex() + 1);
        mutate(() -> Core.addSchedule(sectionId, teacherId, subject.getText(), day, start.getText(), end.getText()));
    }

    private void confirmDelete(Core.Row row) {
        Object[] c = row.cells();
        int ok = JOptionPane.showConfirmDialog(window(),
                "Delete " + c[1] + " (" + c[0] + ", " + c[2] + " " + c[3] + ")?",
                "Delete schedule", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        int scheduleId = (Integer) row.key();
        mutate(() -> Core.deleteSchedule(scheduleId), () -> { resetDetail(); reload(); });
    }

    private List<Core.Item> teacherChoices() {
        List<Core.Item> out = new ArrayList<>();
        out.add(new Core.Item(null, "No teacher"));
        out.addAll(teacherItems);
        return out;
    }

    private void mutate(Runnable write) { mutate(write, this::reload); }

    private void mutate(Runnable write, Runnable after) {
        Core.async(() -> { write.run(); return Boolean.TRUE; }, ok -> after.run(), this::showError);
    }

    private void showError(Throwable e) {
        JOptionPane.showMessageDialog(window(), Core.describe(e), "Something went wrong", JOptionPane.ERROR_MESSAGE);
    }

    private Window window() { return SwingUtilities.getWindowAncestor(this); }

    private void setStats(JComponent... cards) {
        stats.removeAll();
        stats.add(Ui.equal(16, cards), BorderLayout.CENTER);
        stats.revalidate();
        stats.repaint();
    }

    private void setFooter(String text) {
        footerHost.removeAll();
        footerHost.add(Ui.footer(text, null), BorderLayout.CENTER);
        footerHost.revalidate();
        footerHost.repaint();
    }

    private static JComboBox<Core.Item> itemCombo(List<Core.Item> items) {
        return Ui.fixH(new JComboBox<>(items.toArray(new Core.Item[0])), 34);
    }

    private static String fmt(int n) { return String.format("%,d", n); }
}