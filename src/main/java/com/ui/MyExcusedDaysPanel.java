package com.ui;

import com.Core;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** Student's live excused-day record, summary and per-day details. */
public class MyExcusedDaysPanel extends Ui.Page {

    private static final String[] COLS = {"Date", "Reason", "Marked by", "Status", "Action"};

    private final Ui.DataTable table = new Ui.DataTable(COLS, new Object[0][]).pills(3).links(4).widths(110, 210, 130, 90, 60);
    private final JLabel stateLbl = Ui.muted("Loading excused days…");
    private final JLabel footLbl = Ui.small("Loading excused days…");
    private final JPanel statsHolder = holder("Loading your summary…");
    private final JPanel detailHolder = holder("Loading record details…");

    private List<Core.Row> rows = List.of();

    public MyExcusedDaysPanel() {
        block(Ui.header("Workspace / Excused days", "My excused days", "Approved absences recorded by your teacher."), 0);
        block(statsHolder, 18);
        block(Ui.cols(16, new double[]{2, 1}, Ui.stack(16, recordCard(), howCard()), detailCard()), 16);
        finish();

        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int r = table.rowAtPoint(e.getPoint());
                if (r >= 0 && r < rows.size()) {
                    table.select(r);
                    showDetail(rows.get(r));
                }
            }
        });
        Core.async(Core::myExcused, this::apply, err -> failed(Core.describe(err)));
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

    private static String brief(String s, int max) {
        if (s == null || s.isBlank()) return "—";
        return s.length() <= max ? s : s.substring(0, max - 1).trim() + "…";
    }

    private JComponent recordCard() {
        Ui.Card c = Ui.card("Excused absence record", "Only approved excuses are listed here. Select a row for details.", null);
        JPanel footer = Ui.transparent(new BorderLayout());
        footer.setBorder(new EmptyBorder(10, 0, 0, 0));
        footer.add(footLbl, BorderLayout.WEST);
        c.body.add(Ui.stack(12, Ui.tableView(table), stateLbl, footer));
        return c;
    }

    private JComponent howCard() {
        Ui.Card c = Ui.card("How excused days are recorded", null, null);
        c.body.add(Ui.stack(12,
                step("1", "Tell your class adviser", "Give your reason to your adviser as soon as you can."),
                step("2", "Your teacher reviews it", "The adviser approves the excuse and records the date."),
                step("3", "Check the record here", "Approved days appear on this screen and do not count as unexcused.")),
                BorderLayout.NORTH);
        return c;
    }

    private JComponent step(String n, String title, String desc) {
        JPanel row = Ui.transparent(new BorderLayout(12, 0));
        row.add(Ui.avatar(n, 28), BorderLayout.WEST);
        row.add(Ui.stack(2, Ui.bold(title, 13f), Ui.muted(desc)), BorderLayout.CENTER);
        return row;
    }

    private JComponent detailCard() {
        Ui.Card c = Ui.card("Record details", null, null);
        JButton history = Ui.outline("View attendance history →");
        history.addActionListener(e -> AppShell.go("My attendance"));
        c.body.add(Ui.stack(12, detailHolder, history), BorderLayout.NORTH);
        return c;
    }

    private void apply(Core.MyExcused me) {
        rows = me.rows();
        fill(statsHolder, Ui.equal(16,
                Ui.statCard("Excused days", String.valueOf(me.count()), "Approved absences on file", Ui.Kind.CALENDAR),
                Ui.statCard("Approved requests", String.valueOf(me.count()), "Recorded by your teacher", Ui.Kind.CHECK),
                Ui.statCard("Latest excused date", me.latest(), brief(me.latestReason(), 38), Ui.Kind.DOC),
                Ui.statCard("Unexcused days", String.valueOf(me.unexcused()), "Not excused", Ui.Kind.WARN)));

        ((DefaultTableModel) table.getModel()).setDataVector(Core.cells(rows), COLS);
        table.widths(110, 210, 130, 90, 60);
        stateLbl.setVisible(rows.isEmpty());
        stateLbl.setText("No excused days recorded yet. Approved absences will appear here.");
        footLbl.setText("Showing " + rows.size() + (rows.size() == 1 ? " excused day" : " excused days"));

        if (rows.isEmpty()) {
            fill(detailHolder, Ui.stack(10, Ui.muted("No excused day selected."),
                    Ui.note("When your adviser approves an absence, it will appear here.", 250)));
        } else {
            table.select(0);
            showDetail(rows.get(0));
        }
    }

    private void showDetail(Core.Row row) {
        Object[] key = (Object[]) row.key();
        LocalDate date = (LocalDate) key[0];
        String reason = String.valueOf(key[1]);
        String by = String.valueOf(key[2]);
        fill(detailHolder, Ui.stack(12,
                Ui.bold(Core.longDate(date), 16f),
                Ui.small(date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH)),
                Ui.sep(),
                Ui.stack(2, Ui.caps("Reason"), Ui.wrap(reason, 240, Ui.p().text(), 13f)),
                Ui.field("Recorded by", by),
                Ui.caps("Status"), Ui.flow(0, Ui.pill("Approved", Ui.Tone.ACCENT)),
                Ui.note("Not counted as unexcused. This day does not count toward the school absence limit.", 250),
                Ui.note("Need to update the reason? Contact your class adviser.", 250)));
    }

    private void failed(String message) {
        fill(statsHolder, Ui.note("Could not load your excused days: " + message, 620));
        stateLbl.setVisible(true);
        stateLbl.setText("Could not load excused days: " + message);
        footLbl.setText("Record unavailable");
        fill(detailHolder, Ui.muted("Details unavailable."));
    }
}