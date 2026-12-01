package com.ui;

import com.Core;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Teacher threshold watch backed by the database. */
public class ThresholdPanel extends Ui.Page {

    private static final String[] COLS = {"Student", "Section", "Unexcused", "Level", "Action"};

    private record Data(Core.ThresholdOverview overview, List<Core.Row> rows, boolean hasSections) {}

    private final List<Integer> ids = new ArrayList<>();
    private int token, detailToken, threshold;

    private final JComboBox<String> levelCombo = Ui.combo("All levels", "Watch", "Review", "School limit");
    private final Ui.DataTable table = new Ui.DataTable(COLS, new Object[0][0]).pills(3).links(4).widths(160, 110, 80, 100, 80);
    private final JLabel footer = Ui.small("Loading…");
    private final JComponent emptyNote = Ui.note("No sections are assigned to you yet. Ask the administrator to set you as a section adviser to build your watchlist.", 520);
    private final JPanel followBody = Ui.transparent(new BorderLayout());
    private final LevelBox watchBox = new LevelBox("Watch", "Student appears on your list.");
    private final LevelBox reviewBox = new LevelBox("Review", "Follow up with the student.");
    private final LevelBox limitBox = new LevelBox("School limit", "Adviser and admin are alerted.");
    private final JLabel offsetLine = Ui.small("Loading school limits…");
    private final Stat onWatch = new Stat("Students on watch", Ui.Kind.PEOPLE);
    private final Stat atReview = new Stat("At review level", Ui.Kind.WARN);
    private final Stat atLimit = new Stat("At school limit", Ui.Kind.CLOCK);
    private final Stat excusedDays = new Stat("Excused days", Ui.Kind.CALENDAR);

    public ThresholdPanel() {
        block(Ui.header("Workspace / Threshold watch", "Threshold watch", "Spot students who are approaching or over the absence limit."), 0);
        block(Ui.equal(16, onWatch.card, atReview.card, atLimit.card, excusedDays.card), 18);
        block(Ui.cols(16, new double[]{2, 1}, Ui.stack(16, watchCard(), settingsCard()), followUpCard()), 16);
        finish();

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = table.getSelectedRow();
            if (r < 0) return;
            int m = table.convertRowIndexToModel(r);
            if (m < ids.size()) loadFollowUp(ids.get(m));
        });
        levelCombo.addActionListener(e -> reloadAll());

        clearFollowUp();
        reloadAll();
    }

    private JComponent watchCard() {
        JButton exportBtn = Ui.outline("Export list ↓");
        exportBtn.addActionListener(e -> export());
        Ui.Card c = Ui.card("Absence watchlist", "Unexcused absences in your assigned section.", exportBtn);
        emptyNote.setVisible(false);
        JPanel foot = Ui.transparent(new BorderLayout());
        foot.setBorder(new javax.swing.border.EmptyBorder(10, 0, 0, 0));
        foot.add(footer, BorderLayout.WEST);
        c.body.add(Ui.stack(12, Ui.filters(levelCombo), emptyNote, Ui.tableView(table), foot));
        return c;
    }

    private JComponent settingsCard() {
        Ui.Card c = Ui.card("School threshold settings", "Read-only · the administrator sets the school-wide limits.", null);
        c.body.add(Ui.stack(12, Ui.equal(12, watchBox.comp, reviewBox.comp, limitBox.comp), offsetLine));
        return c;
    }

    private JComponent followUpCard() {
        Ui.Card c = Ui.card("Student follow-up", null, null);
        c.body.add(followBody, BorderLayout.NORTH);
        return c;
    }

    private void clearFollowUp() {
        detailToken++;
        followBody.removeAll();
        followBody.add(Ui.muted("Select a student from the watchlist."), BorderLayout.NORTH);
        followBody.revalidate();
        followBody.repaint();
    }

    private void reloadAll() {
        int t = ++token;
        String level = (String) levelCombo.getSelectedItem();
        footer.setText("Loading…");
        Core.async(() -> new Data(Core.thresholdOverview(), Core.thresholdRows(level), !Core.mySectionItems().isEmpty()), d -> {
            if (t != token) return;
            Core.ThresholdOverview o = d.overview();
            threshold = o.threshold();
            int watchFrom = Math.max(1, o.threshold() - o.offset());
            int watchOnly = Math.max(0, o.onWatch() - o.atReview() - o.atLimit());
            String none = "No class assigned";
            onWatch.set(String.valueOf(o.onWatch()), d.hasSections() ? "From " + watchFrom + " unexcused absences" : none);
            atReview.set(String.valueOf(o.atReview()), d.hasSections() ? (o.threshold() - 1) + " unexcused absences" : none);
            atLimit.set(String.valueOf(o.atLimit()), d.hasSections() ? o.threshold() + "+ unexcused absences" : none);
            excusedDays.set(String.valueOf(o.excusedDays()), "Not counted toward the limit");

            watchBox.set(watchFrom + (watchFrom == 1 ? " day" : " days"), watchOnly + (watchOnly == 1 ? " student" : " students"));
            reviewBox.set((o.threshold() - 1) + " days", o.atReview() + (o.atReview() == 1 ? " student" : " students"));
            limitBox.set(o.threshold() + " days", o.atLimit() + (o.atLimit() == 1 ? " student" : " students"));
            offsetLine.setText("School limit " + o.threshold() + " absences · warning offset " + o.offset()
                    + (o.offset() == 1 ? " day" : " days") + " before the limit.");

            emptyNote.setVisible(!d.hasSections());
            levelCombo.setEnabled(d.hasSections());
            ids.clear();
            for (Core.Row r : d.rows()) ids.add((Integer) r.key());
            ((DefaultTableModel) table.getModel()).setDataVector(Core.cells(d.rows()), COLS);
            footer.setText(!d.hasSections() ? "Nothing to show yet."
                    : d.rows().isEmpty() ? "No students match this level. Everyone is below " + watchFrom + " absences."
                    : d.rows().size() + (d.rows().size() == 1 ? " student" : " students") + " flagged · limit " + o.threshold() + " absences");
            if (table.getSelectedRow() < 0) clearFollowUp();
        }, e -> { if (t != token) return; footer.setText("Could not load the watchlist."); fail(e); });
    }

    private void loadFollowUp(int studentId) {
        int t = ++detailToken;
        Core.async(() -> Core.followUp(studentId), found -> {
            if (t != detailToken) return;
            followBody.removeAll();
            if (found.isEmpty()) {
                followBody.add(Ui.note("That student is no longer available.", 250), BorderLayout.NORTH);
            } else {
                Core.FollowUp f = found.get();
                JPanel head = Ui.transparent(new BorderLayout(12, 0));
                head.add(Ui.avatar(f.initials(), 42), BorderLayout.WEST);
                head.add(Ui.stack(2, Ui.bold(f.name(), 15f), Ui.small(f.section())), BorderLayout.CENTER);
                JPanel pillRow = Ui.transparent(new BorderLayout());
                pillRow.add(Ui.pill(f.absences() + " unexcused absences",
                        f.absences() >= threshold ? Ui.Tone.DANGER : Ui.Tone.WARN), BorderLayout.WEST);
                List<JComponent> recent = new ArrayList<>();
                recent.add(Ui.caps("Recent absences · last 3 months"));
                if (f.dates().isEmpty()) recent.add(Ui.muted("No unexcused absences in the last 3 months."));
                else {
                    for (String date : f.dates()) recent.add(Ui.kv(date, "Absent"));
                    if (f.dates().size() == 5) recent.add(Ui.small("Showing the 5 most recent dates."));
                }
                JButton open = Ui.primary("Open class attendance →");
                open.addActionListener(e -> AppShell.go("Class attendance"));
                JButton excuses = Ui.outline("Review excused absences →");
                excuses.addActionListener(e -> AppShell.go("Excused absences"));
                followBody.add(Ui.stack(12, head, pillRow, Ui.sep(),
                        Ui.stack(6, recent.toArray(new JComponent[0])),
                        Ui.box(Ui.stack(2, Ui.caps("Parent / guardian contact"), Ui.bold(f.guardian(), 12.5f))),
                        open, excuses), BorderLayout.NORTH);
            }
            followBody.revalidate();
            followBody.repaint();
        }, this::fail);
    }

    private void export() {
        int n = table.getRowCount();
        if (n == 0) {
            JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this),
                    "There is nothing to export yet.", "Export list", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("threshold-watchlist.csv"));
        if (fc.showSaveDialog(SwingUtilities.getWindowAncestor(this)) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".csv")) f = new File(f.getParentFile(), f.getName() + ".csv");
        DefaultTableModel m = (DefaultTableModel) table.getModel();
        Object[][] cells = new Object[n][];
        for (int i = 0; i < n; i++) {
            int mr = table.convertRowIndexToModel(i);
            cells[i] = new Object[COLS.length];
            for (int cIdx = 0; cIdx < COLS.length; cIdx++) cells[i][cIdx] = m.getValueAt(mr, cIdx);
        }
        File target = f;
        Core.async(() -> { Core.exportCsv(target, COLS, cells); return target; },
                saved -> JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this),
                        "Exported " + cells.length + " rows to " + saved.getName(), "Export complete", JOptionPane.INFORMATION_MESSAGE),
                this::fail);
    }

    private void fail(Throwable e) {
        JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this), Core.describe(e),
                "Something went wrong", JOptionPane.ERROR_MESSAGE);
    }

    /** Read-only threshold level box with live day count and student count. */
    private static final class LevelBox {
        final JComponent comp;
        final JLabel days, count;
        LevelBox(String name, String desc) {
            days = Ui.label("…", Font.BOLD, 20f, Ui.p().text());
            count = Ui.small("Loading…");
            comp = Ui.box(Ui.stack(3, days, Ui.bold(name, 12.5f), Ui.wrap(desc, 120, Ui.p().muted(), 11f), count));
        }
        void set(String d, String c) { days.setText(d); count.setText(c); }
    }

    /** Stat card with live value and subtitle labels. */
    private static final class Stat {
        final JComponent card;
        final JLabel value, sub;
        Stat(String label, Ui.Kind kind) {
            Ui.Card c = Ui.card(null, null, null);
            JPanel top = Ui.transparent(new BorderLayout());
            top.add(Ui.muted(label), BorderLayout.WEST);
            top.add(new JLabel(Ui.icon(kind, 16, Ui.p().muted())), BorderLayout.EAST);
            value = Ui.label("…", Font.BOLD, 30f, Ui.p().text());
            sub = Ui.small("Loading…");
            c.body.add(Ui.stack(4, top, value, sub), BorderLayout.CENTER);
            card = c;
        }
        void set(String v, String s) { value.setText(v); sub.setText(s); }
    }
}