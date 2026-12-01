package com.ui;

import com.Core;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TeacherDashboard extends Ui.Page {

    private record Stat(JComponent card, JLabel value, JLabel sub) {}

    private final Stat strength = stat("Class strength", Ui.Kind.PEOPLE);
    private final Stat present = stat("Present today", Ui.Kind.CHECK);
    private final Stat absent = stat("Absent today", Ui.Kind.CLOCK);
    private final Stat excused = stat("Excused today", Ui.Kind.CALENDAR);

    private final JPanel banner = Ui.transparent(new BorderLayout());
    private final JLabel classSub = Ui.muted("Loading today's class…");
    private final Ui.DataTable classTable = new Ui.DataTable(
            new String[]{"Student", "Time in", "Time out", "Status", "Action"}, new Object[0][]).pills(3).links(4);
    private final JLabel classEmpty = Ui.muted("No attendance records for today yet.");
    private final JLabel classFooter = Ui.small("Loading class records…");
    private final JLabel presentPill = (JLabel) Ui.pill("— / — present", Ui.Tone.ACCENT);
    private final JLabel[] dayValues = new JLabel[5];
    private final JPanel[] dayBars = new JPanel[5];
    private final JLabel watchPill = (JLabel) Ui.pill("…", Ui.Tone.WARN);
    private final JPanel watchList = Ui.transparent(new BorderLayout());
    private final JPanel reviewHolder = Ui.transparent(new BorderLayout());

    public TeacherDashboard() {
        classTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int r = classTable.rowAtPoint(e.getPoint()), c = classTable.columnAtPoint(e.getPoint());
                if (r < 0 || c != 4) return;
                String action = String.valueOf(classTable.getValueAt(r, 4));
                AppShell.go("Mark excused".equals(action) || "View reason".equals(action)
                        ? "Excused absences" : "Class attendance");
            }
        });
        block(Ui.header("Workspace / Overview", "Your class at a glance", "Monitor attendance and support students who need it."), 0);
        block(banner, 0);
        block(Ui.equal(16, strength.card(), present.card(), absent.card(), excused.card()), 18);
        block(Ui.cols(16, new double[]{2, 1}, Ui.stack(16, classCard(), weeklyCard()), sideCard()), 16);
        finish();
        Core.async(Core::teacherOverview, this::apply, this::showError);
    }

    private static Stat stat(String label, Ui.Kind kind) {
        Ui.Card c = Ui.card(null, null, null);
        JPanel top = Ui.transparent(new BorderLayout());
        top.add(Ui.muted(label), BorderLayout.WEST);
        top.add(new JLabel(Ui.icon(kind, 16, Ui.p().muted())), BorderLayout.EAST);
        JLabel value = Ui.label("—", Font.BOLD, 30f, Ui.p().text());
        JLabel sub = Ui.small("Loading…");
        c.body.add(Ui.stack(4, top, value, sub), BorderLayout.CENTER);
        return new Stat(c, value, sub);
    }

    private void apply(Core.TeacherOverview o) {
        Core.Counts c = o.today();
        strength.value.setText(String.valueOf(c.enrolled()));
        strength.sub.setText(o.hasClass() ? o.sectionLabel() + o.classTime() : "No class assigned");
        present.value.setText(String.valueOf(c.attended()));
        present.sub.setText(o.hasClass() ? c.rate() + " attendance rate" : "No class assigned");
        absent.value.setText(String.valueOf(c.absent()));
        absent.sub.setText(o.hasClass() ? "Review class attendance" : "No class assigned");
        excused.value.setText(String.valueOf(c.excused()));
        excused.sub.setText(o.hasClass() ? (c.excused() == 1 ? "Approved absence" : "Approved absences") : "No class assigned");

        classSub.setText(o.hasClass() ? Core.longDate(LocalDate.now()) + o.classTime()
                : "No advisory class is assigned to your account yet.");
        if (!o.hasClass()) showNote("No advisory class is assigned to your account yet. Ask the administrator to link a section to you under Teachers & sections.", false);

        presentPill.setText(c.attended() + " / " + c.enrolled() + " present");
        DefaultTableModel m = (DefaultTableModel) classTable.getModel();
        m.setRowCount(0);
        for (Core.Row row : o.classRows()) m.addRow(row.cells());
        classEmpty.setText(o.hasClass() ? "No attendance records for today yet."
                : "Attendance will appear here once a section is assigned.");
        classEmpty.setVisible(o.classRows().isEmpty());
        classFooter.setText(o.hasClass() ? "Showing " + o.classRows().size() + " of " + c.enrolled() + " students"
                : "Waiting for a class assignment");

        for (int i = 0; i < 5; i++) {
            Double rate = o.week().rates()[i];
            JLabel v = dayValues[i];
            if (rate == null) {
                LocalDate day = LocalDate.now().with(java.time.DayOfWeek.MONDAY).plusDays(i);
                String empty = !o.hasClass() ? "—" : day.isAfter(LocalDate.now()) ? "Upcoming"
                        : day.isEqual(LocalDate.now()) ? "No data" : "No records";
                v.setText(empty);
                v.setFont(Ui.font(Font.PLAIN, 17f));
                v.setForeground(Ui.p().muted());
            } else {
                v.setText(String.format(Locale.ROOT, "%.1f%%", rate));
                v.setFont(Ui.font(Font.BOLD, 22f));
                v.setForeground(Ui.p().text());
            }
            dayBars[i].removeAll();
            dayBars[i].add(rate == null ? Ui.gap(4) : Ui.progress(rate / 100.0, Ui.p().accent()), BorderLayout.CENTER);
            dayBars[i].revalidate();
            dayBars[i].repaint();
        }

        watchPill.setText(o.watchTotal() + (o.watchTotal() == 1 ? " student" : " students"));
        List<JComponent> rows = new ArrayList<>();
        if (o.watch().isEmpty()) {
            rows.add(Ui.small(o.hasClass() ? "No students near the absence limit." : "No advisory class assigned."));
        } else {
            for (int i = 0; i < o.watch().size(); i++) {
                if (i > 0) rows.add(Ui.sep());
                Object[] w = o.watch().get(i);
                rows.add(watchRow(String.valueOf(w[0]), String.valueOf(w[1])));
            }
        }
        watchList.removeAll();
        watchList.add(Ui.stack(10, rows.toArray(new JComponent[0])), BorderLayout.CENTER);
        watchList.revalidate();
        watchList.repaint();

        reviewHolder.removeAll();
        if (o.excusedReview() == null) {
            reviewHolder.add(Ui.small("No excused absences recorded in the last 14 days."), BorderLayout.CENTER);
        } else {
            Object[] r = o.excusedReview();
            reviewHolder.add(Ui.box(Ui.stack(3, Ui.bold(String.valueOf(r[0]), 13f), Ui.muted(String.valueOf(r[1])),
                    Ui.label(String.valueOf(r[2]), Font.PLAIN, 11f, Ui.p().accent()))), BorderLayout.CENTER);
        }
        reviewHolder.revalidate();
        reviewHolder.repaint();
    }

    private void showError(Throwable t) {
        for (Stat s : new Stat[]{strength, present, absent, excused}) s.sub.setText("Unavailable");
        classSub.setText("Could not load today's class.");
        classFooter.setText("Could not load class records");
        showNote("Could not load your class overview: " + Core.describe(t), true);
    }

    private void showNote(String text, boolean danger) {
        banner.removeAll();
        Ui.Round r = new Ui.Round(new BorderLayout(),
                danger ? Ui.p().dangerSoft() : Ui.p().warningSoft(),
                danger ? Ui.p().danger() : Ui.p().warning(), 8);
        r.setBorder(new EmptyBorder(11, 14, 11, 14));
        r.add(Ui.wrap(text, 760, danger ? Ui.p().danger() : Ui.p().warning(), 12.5f), BorderLayout.CENTER);
        JPanel pad = Ui.transparent(new BorderLayout());
        pad.setBorder(new EmptyBorder(12, 0, 0, 0));
        pad.add(r, BorderLayout.CENTER);
        banner.add(pad, BorderLayout.CENTER);
        banner.revalidate();
        banner.repaint();
    }

    private JComponent classCard() {
        JButton export = Ui.outline("Export records ↓");
        export.addActionListener(e -> exportRows());
        Ui.Card c = Ui.card("Class attendance", null, export);
        JPanel bar = Ui.transparent(new BorderLayout());
        bar.add(Ui.link("Open full class attendance →", "Class attendance"), BorderLayout.WEST);
        bar.add(presentPill, BorderLayout.EAST);
        classEmpty.setBorder(new EmptyBorder(10, 12, 4, 12));
        classEmpty.setVisible(false);
        JPanel footer = Ui.transparent(new BorderLayout());
        footer.setBorder(new EmptyBorder(10, 0, 0, 0));
        footer.add(classFooter, BorderLayout.WEST);
        c.body.add(Ui.stack(12, classSub, bar, Ui.tableView(classTable), classEmpty, footer));
        return c;
    }

    private void exportRows() {
        DefaultTableModel m = (DefaultTableModel) classTable.getModel();
        if (m.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "There are no class records to export yet.", "Nothing to export", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("class-attendance.csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        Object[][] rows = new Object[m.getRowCount()][4];
        for (int r = 0; r < rows.length; r++)
            for (int col = 0; col < 4; col++) rows[r][col] = m.getValueAt(r, col);
        Core.async(() -> {
            Core.exportCsv(file, new String[]{"Student", "Time in", "Time out", "Status"}, rows);
            return file;
        }, f -> JOptionPane.showMessageDialog(this, "Saved " + f.getName(), "Export complete", JOptionPane.INFORMATION_MESSAGE),
                err -> JOptionPane.showMessageDialog(this, Core.describe(err), "Export failed", JOptionPane.ERROR_MESSAGE));
    }

    private JComponent weeklyCard() {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        String range = monday.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)) + " – "
                + monday.plusDays(4).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
        Ui.Card c = Ui.card("Weekly class summary", range, null);
        String[] days = {"Mon", "Tue", "Wed", "Thu", "Fri"};
        JComponent[] cols = new JComponent[5];
        for (int i = 0; i < 5; i++) {
            dayValues[i] = Ui.label("…", Font.PLAIN, 17f, Ui.p().muted());
            dayBars[i] = Ui.transparent(new BorderLayout());
            dayBars[i].add(Ui.gap(4), BorderLayout.CENTER);
            cols[i] = Ui.stack(6, Ui.small(days[i]), dayValues[i], dayBars[i]);
        }
        c.body.add(Ui.equal(22, cols));
        return c;
    }

    private JComponent sideCard() {
        Ui.Card c = Ui.card("Threshold watch", "Students approaching the absence limit.", watchPill);
        watchList.add(Ui.small("Loading…"), BorderLayout.CENTER);
        reviewHolder.add(Ui.small("Loading…"), BorderLayout.CENTER);
        JButton manage = Ui.primary("Manage excused absences →");
        manage.addActionListener(e -> AppShell.go("Excused absences"));
        c.body.add(Ui.stack(10, watchList,
                Ui.small("Limits follow school settings."), Ui.sep(),
                Ui.bold("Excused absence review", 15f), Ui.muted("Keep attendance records accurate."),
                reviewHolder, manage), BorderLayout.NORTH);
        return c;
    }

    private JComponent watchRow(String name, String detail) {
        JPanel r = Ui.transparent(new BorderLayout(8, 0));
        r.add(Ui.stack(2, Ui.bold(name, 13f), Ui.label(detail, Font.PLAIN, 12f, Ui.p().warning())), BorderLayout.CENTER);
        JPanel right = Ui.transparent(new GridBagLayout());
        right.add(Ui.link("Review →", "Threshold watch"));
        r.add(right, BorderLayout.EAST);
        return r;
    }
}