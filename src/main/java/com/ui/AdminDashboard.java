package com.ui;

import com.Core;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class AdminDashboard extends Ui.Page {

    private record Stat(JComponent card, JLabel value, JLabel sub) {}

    private final Stat enrolled = stat("Enrolled students", Ui.Kind.PEOPLE);
    private final Stat present = stat("Present today", Ui.Kind.CHECK);
    private final Stat absent = stat("Absent today", Ui.Kind.CLOCK);
    private final Stat excused = stat("Excused today", Ui.Kind.CALENDAR);

    private final JPanel banner = Ui.transparent(new BorderLayout());
    private final JPanel chartHolder = Ui.transparent(new BorderLayout());
    private final Ui.DataTable live = new Ui.DataTable(
            new String[]{"Student", "Section", "Time", "Event"}, new Object[0][]).pills(3);
    private final JLabel liveEmpty = Ui.muted("No RFID scans recorded yet.");
    private final JLabel liveFooter = Ui.small("Loading latest events…");
    private final JLabel openPill = (JLabel) Ui.pill("…", Ui.Tone.WARN);
    private final JLabel nearLine = Ui.plain("Loading…");
    private final JLabel oobLine = Ui.plain("Loading…");
    private final JLabel invalidLine = Ui.plain("Loading…");

    public AdminDashboard() {
        block(Ui.header("Workspace / Overview", "Attendance overview", "A real-time view of your school, in one place."), 0);
        block(banner, 0);
        block(Ui.equal(16, enrolled.card(), present.card(), absent.card(), excused.card()), 18);
        block(Ui.cols(16, new double[]{2, 1}, Ui.stack(16, weeklyCard(), liveCard()), attentionCard()), 16);
        finish();
        Core.async(Core::adminOverview, this::apply, this::showError);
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

    private void apply(Core.AdminOverview o) {
        Core.Counts c = o.today();
        enrolled.value.setText(String.format("%,d", o.enrolled()));
        enrolled.sub.setText("Across " + o.sections() + (o.sections() == 1 ? " section" : " sections"));
        present.value.setText(String.valueOf(c.attended()));
        present.sub.setText(c.rate() + " attendance rate");
        absent.value.setText(String.valueOf(c.absent()));
        absent.sub.setText(c.shareOfEnrolled(c.absent()) + " of enrolled students");
        excused.value.setText(String.valueOf(c.excused()));
        excused.sub.setText(c.shareOfEnrolled(c.excused()) + " of enrolled students");

        chartHolder.removeAll();
        chartHolder.add(new Ui.BarChart(o.week().labels(), o.week().rates(), 190), BorderLayout.CENTER);
        chartHolder.revalidate();
        chartHolder.repaint();

        DefaultTableModel m = (DefaultTableModel) live.getModel();
        m.setRowCount(0);
        for (Object[] row : o.live()) m.addRow(row);
        liveEmpty.setVisible(o.live().isEmpty());
        liveFooter.setText(o.live().isEmpty() ? "Waiting for the first tap of the day"
                : "Showing " + o.live().size() + " latest events");

        openPill.setText(o.openAlerts() + " open");
        nearLine.setText(o.nearLimit() == 0 ? "No students near the limit"
                : o.nearLimit() + (o.nearLimit() == 1 ? " student needs review" : " students need review"));
        oobLine.setText(o.outOfBounds() == 0 ? "No schedule exceptions today"
                : o.outOfBounds() + (o.outOfBounds() == 1 ? " schedule exception today" : " schedule exceptions today"));
        invalidLine.setText(o.invalidCards() == 0 ? "No invalid card attempts today"
                : o.invalidCards() + (o.invalidCards() == 1 ? " invalid card attempt today" : " invalid card attempts today"));
    }

    private void showError(Throwable t) {
        for (Stat s : new Stat[]{enrolled, present, absent, excused}) s.sub.setText("Unavailable");
        liveFooter.setText("Could not load activity");
        nearLine.setText("Unavailable");
        oobLine.setText("Unavailable");
        invalidLine.setText("Unavailable");
        banner.removeAll();
        Ui.Round r = new Ui.Round(new BorderLayout(), Ui.p().dangerSoft(), Ui.p().danger(), 8);
        r.setBorder(new EmptyBorder(11, 14, 11, 14));
        r.add(Ui.wrap("Could not load the overview: " + Core.describe(t), 760, Ui.p().danger(), 12.5f), BorderLayout.CENTER);
        JPanel pad = Ui.transparent(new BorderLayout());
        pad.setBorder(new EmptyBorder(12, 0, 0, 0));
        pad.add(r, BorderLayout.CENTER);
        banner.add(pad, BorderLayout.CENTER);
        banner.revalidate();
        banner.repaint();
    }

    private JComponent weeklyCard() {
        Ui.Card c = Ui.card("Weekly attendance", "Attendance rate across all sections", Ui.pill("This week", Ui.Tone.NEUTRAL));
        JPanel legend = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        legend.add(Ui.legend(Ui.p().accent(), "Present"));
        legend.add(Ui.legend(Ui.p().muted(), "Absent / excused"));
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH);
        String[] labels = new String[5];
        for (int i = 0; i < 5; i++) labels[i] = monday.plusDays(i).format(f);
        chartHolder.add(new Ui.BarChart(labels, new Double[5], 190), BorderLayout.CENTER);
        c.body.add(Ui.stack(4, legend, chartHolder));
        return c;
    }

    private JComponent liveCard() {
        Ui.Card c = Ui.card("Live RFID activity", "Latest student taps from the RFID readers", Ui.pill("Live", Ui.Tone.ACCENT));
        liveEmpty.setBorder(new EmptyBorder(10, 12, 4, 12));
        liveEmpty.setVisible(false);
        JPanel footer = Ui.transparent(new BorderLayout());
        footer.setBorder(new EmptyBorder(10, 0, 0, 0));
        footer.add(liveFooter, BorderLayout.WEST);
        footer.add(Ui.link("View all activity →", "RFID cards"), BorderLayout.EAST);
        c.body.add(Ui.stack(0, Ui.tableView(live), liveEmpty, footer));
        return c;
    }

    private JComponent attentionCard() {
        Ui.Card c = Ui.card("Needs attention", "Review exceptions before the day ends.", openPill);
        JButton reg = Ui.primary("Register RFID card");
        reg.setIcon(Ui.icon(Ui.Kind.CARD, 16, Ui.p().onAccent()));
        reg.addActionListener(e -> AppShell.go("RFID cards"));
        JButton rep = Ui.outline("Generate report");
        rep.setIcon(Ui.icon(Ui.Kind.DOC, 16, Ui.p().text()));
        rep.addActionListener(e -> AppShell.go("Reports"));
        c.body.add(Ui.stack(12,
                item(Ui.Kind.WARN, "Absence threshold", nearLine, "Approaching the configured absence limit.", "View threshold list →", "Alerts & thresholds"),
                Ui.sep(),
                item(Ui.Kind.WARN, "Out-of-bounds activity", oobLine, "Taps recorded outside assigned schedules.", "Review activity →", "RFID cards"),
                Ui.sep(),
                item(Ui.Kind.CARD, "Unregistered RFID cards", invalidLine, "Cards tapped with no student linked.", "Review card attempts →", "RFID cards"),
                Ui.gap(6), Ui.caps("Quick actions"), reg, rep), BorderLayout.NORTH);
        return c;
    }

    private JComponent item(Ui.Kind kind, String title, JLabel line, String desc, String linkText, String target) {
        JPanel row = Ui.transparent(new BorderLayout(10, 0));
        JPanel icon = Ui.transparent(new BorderLayout());
        icon.add(new JLabel(Ui.icon(kind, 18, Ui.p().warning())), BorderLayout.NORTH);
        row.add(icon, BorderLayout.WEST);
        row.add(Ui.stack(3, Ui.bold(title, 13f), line, Ui.small(desc), Ui.link(linkText, target)), BorderLayout.CENTER);
        return row;
    }
}