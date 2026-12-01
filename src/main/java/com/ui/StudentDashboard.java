package com.ui;

import com.Core;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StudentDashboard extends Ui.Page {

    private record Stat(JComponent card, JLabel value, JLabel sub) {}
    private record Load(Core.StudentOverview overview, List<Object[]> taps) {}

    private final Stat rate = stat("Attendance rate", Ui.Kind.DOC);
    private final Stat presentDays = stat("Present days", Ui.Kind.CHECK);
    private final Stat absentDays = stat("Absent days", Ui.Kind.CLOCK);
    private final Stat excusedDays = stat("Excused days", Ui.Kind.CALENDAR);

    private final JPanel banner = Ui.transparent(new BorderLayout());
    private final JPanel calHolder = Ui.transparent(new BorderLayout());
    private final Ui.DataTable recent = new Ui.DataTable(
            new String[]{"Date", "Time in", "Time out", "Status"}, new Object[0][]).pills(3);
    private final JLabel recentEmpty = Ui.muted("No attendance records yet.");
    private final JPanel tapsHolder = Ui.transparent(new BorderLayout());
    private final JPanel statusHolder = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JLabel timeIn = Ui.label("—", Font.BOLD, 22f, Ui.p().text());
    private final JLabel timeOut = Ui.label("Not yet", Font.PLAIN, 18f, Ui.p().muted());
    private final JLabel classLine = Ui.plain("—");
    private final JLabel schedLine = Ui.small("Loading today's schedule…");
    private final JLabel cardLine = Ui.label("Loading card status…", Font.PLAIN, 11f, Ui.p().muted());
    private final JLabel absenceLine = Ui.label("Loading absence summary…", Font.BOLD, 12.5f, Ui.p().warning());
    private final JLabel excusedPill = (JLabel) Ui.pill("…", Ui.Tone.NEUTRAL);
    private final JLabel excusedDate = Ui.bold("—", 13f);
    private final JLabel excusedReason = Ui.muted("Loading…");
    private final JLabel approvedLine = Ui.label("Approved by your teacher", Font.PLAIN, 11f, Ui.p().accent());

    public StudentDashboard() {
        block(Ui.header("Workspace / Overview", "My attendance", "Every school day counts. Here's how you're doing."), 0);
        block(banner, 0);
        block(Ui.equal(16, rate.card(), presentDays.card(), absentDays.card(), excusedDays.card()), 18);
        block(Ui.cols(16, new double[]{2, 1}, Ui.stack(16, calendarCard(), recentCard()), Ui.stack(16, todayCard(), summaryCard())), 16);
        finish();
        Core.async(() -> new Load(Core.studentOverview(), Core.myTaps(3)), this::apply, this::showError);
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

    private void apply(Load load) {
        Core.StudentOverview o = load.overview();
        rate.value.setText(o.rate());
        rate.sub.setText(o.attended() + " of " + o.totalDays() + " school days");
        presentDays.value.setText(String.valueOf(o.attended()));
        presentDays.sub.setText("Out of " + o.totalDays() + " recorded days");
        absentDays.value.setText(String.valueOf(o.absent()));
        absentDays.sub.setText(o.absent() == 1 ? "Unexcused absence" : "Unexcused absences");
        excusedDays.value.setText(String.valueOf(o.excused()));
        excusedDays.sub.setText(o.excused() == 1 ? "Approved absence" : "Approved absences");

        calHolder.removeAll();
        Map<Integer, Character> states = o.calendarStates().isBlank() ? Map.of() : Ui.states(o.calendarStates());
        calHolder.add(Ui.monthCalendar(YearMonth.now(), states, LocalDate.now().getDayOfMonth()), BorderLayout.CENTER);
        calHolder.revalidate();
        calHolder.repaint();

        DefaultTableModel m = (DefaultTableModel) recent.getModel();
        m.setRowCount(0);
        for (Object[] row : o.recent()) m.addRow(row);
        recentEmpty.setVisible(o.recent().isEmpty());

        tapsHolder.removeAll();
        List<JComponent> taps = new ArrayList<>();
        if (load.taps().isEmpty()) {
            taps.add(Ui.small("No RFID taps recorded yet."));
        } else {
            for (Object[] tap : load.taps()) {
                JPanel r = Ui.transparent(new BorderLayout(10, 0));
                r.add(Ui.small(String.valueOf(tap[0])), BorderLayout.WEST);
                r.add(Ui.pill(String.valueOf(tap[1])), BorderLayout.EAST);
                taps.add(r);
            }
        }
        tapsHolder.add(Ui.stack(6, taps.toArray(new JComponent[0])), BorderLayout.CENTER);
        tapsHolder.revalidate();
        tapsHolder.repaint();

        statusHolder.removeAll();
        statusHolder.add(Ui.pill("●  " + o.status(), Ui.toneFor(o.status())));
        statusHolder.revalidate();
        statusHolder.repaint();
        timeIn.setText(o.timeIn());
        timeOut.setText(o.timeOut());
        boolean left = !"Not yet".equals(o.timeOut());
        timeOut.setFont(Ui.font(left ? Font.BOLD : Font.PLAIN, left ? 22f : 18f));
        timeOut.setForeground(left ? Ui.p().text() : Ui.p().muted());
        classLine.setText(o.classLine());
        schedLine.setText(o.scheduleLine());
        cardLine.setText(o.cardLine());
        cardLine.setForeground(o.cardLine().startsWith("No") ? Ui.p().warning() : Ui.p().accent());

        absenceLine.setText(o.absent() + (o.absent() == 1 ? " unexcused day" : " unexcused days") + " this grading period");
        excusedPill.setText(o.excusedCount() + (o.excusedCount() == 1 ? " day" : " days"));
        excusedDate.setText(o.excusedDate() == null ? "No excused days yet" : o.excusedDate());
        excusedReason.setText(o.excusedReason() == null ? "Approved excused absences will appear here." : o.excusedReason());
        approvedLine.setVisible(o.excusedCount() > 0);
    }

    private void showError(Throwable t) {
        if ("No attendance summary yet.".equals(Core.describe(t))) {
            applyEmpty();
            return;
        }
        for (Stat s : new Stat[]{rate, presentDays, absentDays, excusedDays}) s.sub.setText("Unavailable");
        recentEmpty.setText("Could not load attendance records.");
        recentEmpty.setVisible(true);
        banner.removeAll();
        Ui.Round r = new Ui.Round(new BorderLayout(), Ui.p().dangerSoft(), Ui.p().danger(), 8);
        r.setBorder(new EmptyBorder(11, 14, 11, 14));
        r.add(Ui.wrap("Could not load your attendance: " + Core.describe(t), 760, Ui.p().danger(), 12.5f), BorderLayout.CENTER);
        JPanel pad = Ui.transparent(new BorderLayout());
        pad.setBorder(new EmptyBorder(12, 0, 0, 0));
        pad.add(r, BorderLayout.CENTER);
        banner.add(pad, BorderLayout.CENTER);
        banner.revalidate();
        banner.repaint();
    }

    /** A brand-new student without any attendance rows still gets a usable page. */
    private void applyEmpty() {
        rate.value.setText("0%");
        rate.sub.setText("No school days recorded yet");
        for (Stat s : new Stat[]{presentDays, absentDays, excusedDays}) {
            s.value.setText("0");
            s.sub.setText("No records yet");
        }
        recentEmpty.setVisible(true);
        tapsHolder.removeAll();
        tapsHolder.add(Ui.small("No RFID taps recorded yet."), BorderLayout.CENTER);
        statusHolder.removeAll();
        statusHolder.add(Ui.pill("●  Not in yet", Ui.Tone.NEUTRAL));
        timeIn.setText("—");
        timeOut.setText("Not yet");
        Core.Session me = Core.session();
        String sub = me == null ? "—" : me.subtitle();
        classLine.setText(sub.startsWith("Student · ") ? sub.substring("Student · ".length())
                : "Student".equals(sub) ? "No section assigned" : sub);
        schedLine.setText("Your schedule will appear here.");
        cardLine.setText("Card status appears after registration.");
        cardLine.setForeground(Ui.p().muted());
        absenceLine.setText("0 unexcused days this grading period");
        excusedPill.setText("0 days");
        excusedDate.setText("No excused days yet");
        excusedReason.setText("Approved excused absences will appear here.");
        approvedLine.setVisible(false);
        showNote("No attendance has been recorded for your account yet. Your summary will appear after your first school day.", false);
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

    private JComponent calendarCard() {
        JPanel trailing = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        trailing.add(Ui.legend(Ui.p().accent(), "Present"));
        trailing.add(Ui.legend(Ui.p().warning(), "Absent"));
        trailing.add(Ui.legend(Ui.p().muted(), "Excused"));
        String month = YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        Ui.Card c = Ui.card("Attendance calendar", month, trailing);
        calHolder.add(Ui.monthCalendar(YearMonth.now(), Map.of(), LocalDate.now().getDayOfMonth()), BorderLayout.CENTER);
        JLabel rfid = Ui.small("Attendance is recorded automatically via RFID.");
        c.body.add(Ui.stack(8, calHolder, Ui.footer("Today: " + Ui.today(), rfid)));
        return c;
    }

    private JComponent recentCard() {
        Ui.Card c = Ui.card("Recent attendance", null, Ui.link("View full record →", "My attendance"));
        recentEmpty.setBorder(new EmptyBorder(10, 12, 4, 12));
        recentEmpty.setVisible(false);
        tapsHolder.add(Ui.small("Loading taps…"), BorderLayout.CENTER);
        c.body.add(Ui.stack(10, Ui.tableView(recent), recentEmpty, Ui.sep(), Ui.caps("Latest RFID taps"), tapsHolder));
        return c;
    }

    private JComponent todayCard() {
        Ui.Card c = Ui.card("Today's status", null, null);
        statusHolder.add(Ui.pill("●  Loading…", Ui.Tone.NEUTRAL));
        JComponent times = Ui.equal(10,
                Ui.stack(3, Ui.small("Time in"), timeIn),
                Ui.stack(3, Ui.small("Time out"), timeOut));
        c.body.add(Ui.stack(12, statusHolder, times, Ui.sep(),
                classLine, schedLine, cardLine), BorderLayout.NORTH);
        return c;
    }

    private JComponent summaryCard() {
        Ui.Card c = Ui.card("Your absence summary", null, null);
        JPanel excusedHead = Ui.transparent(new BorderLayout());
        excusedHead.add(Ui.bold("Excused days", 15f), BorderLayout.WEST);
        excusedHead.add(excusedPill, BorderLayout.EAST);
        c.body.add(Ui.stack(8, absenceLine,
                Ui.small("Stay on track with regular attendance."), Ui.sep(),
                excusedHead, excusedDate, excusedReason, approvedLine, Ui.gap(4),
                Ui.note("Need a correction? Contact your class adviser.", 250)), BorderLayout.NORTH);
        return c;
    }
}