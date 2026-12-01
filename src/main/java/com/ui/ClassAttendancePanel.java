package com.ui;

import com.Core;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Teacher class attendance backed by the database. */
public class ClassAttendancePanel extends Ui.Page {

    private static final String[] COLS = {"Student", "Time in", "Time out", "Status", "Action"};

    private record Data(Core.Counts counts, List<Core.Row> rows) {}

    private final List<Core.Item> sections = new ArrayList<>();
    private final List<Integer> ids = new ArrayList<>();
    private int token, detailToken;

    private final JComboBox<String> sectionCombo = Ui.combo();
    private final JTextField search = Ui.search("Search student", 12);
    private final JComboBox<String> statusCombo = Ui.combo("All statuses", "Present", "Late", "Absent", "Excused");
    private final Ui.DataTable table = new Ui.DataTable(COLS, new Object[0][0]).pills(3).links(4).widths(170, 90, 90, 90, 110);
    private final JLabel footer = Ui.small("Loading…");
    private final JPanel presentWrap = Ui.transparent(new BorderLayout());
    private final JPanel detailBody = Ui.transparent(new BorderLayout());
    private final JComponent emptyNote = Ui.note("No sections are assigned to you yet. Ask the administrator to set you as a section adviser before taking attendance.", 520);
    private final Stat strength = new Stat("Class strength", Ui.Kind.PEOPLE);
    private final Stat present = new Stat("Present today", Ui.Kind.CHECK);
    private final Stat absent = new Stat("Absent today", Ui.Kind.CLOCK);
    private final Stat excused = new Stat("Excused today", Ui.Kind.CALENDAR);

    public ClassAttendancePanel() {
        block(Ui.header("Workspace / Class attendance", "Class attendance", "Review today's class list and keep records accurate."), 0);
        block(Ui.equal(16, strength.card, present.card, absent.card, excused.card), 18);
        block(Ui.cols(16, new double[]{2, 1}, listCard(), detailCard()), 16);
        finish();

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = table.getSelectedRow();
            if (r < 0) return;
            int m = table.convertRowIndexToModel(r);
            if (m < ids.size()) loadDetail(ids.get(m));
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int vr = table.rowAtPoint(e.getPoint()), vc = table.columnAtPoint(e.getPoint());
                if (vr < 0 || vc != 4) return;
                int mr = table.convertRowIndexToModel(vr);
                if (mr >= ids.size()) return;
                String status = String.valueOf(table.getModel().getValueAt(mr, 3));
                if ("Absent".equals(status))
                    openExcuseDialog(ids.get(mr), String.valueOf(table.getModel().getValueAt(mr, 0)));
            }
        });

        statusCombo.addActionListener(e -> reloadAll());
        Timer debounce = new Timer(280, e -> reloadAll());
        debounce.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { debounce.restart(); }
            @Override public void removeUpdate(DocumentEvent e) { debounce.restart(); }
            @Override public void changedUpdate(DocumentEvent e) { debounce.restart(); }
        });

        Core.async(Core::mySectionItems, items -> {
            sections.addAll(items);
            for (Core.Item i : items) sectionCombo.addItem(i.label());
            sectionCombo.setPreferredSize(null);
            sectionCombo.setPrototypeDisplayValue("11 TechPro C");
            Ui.fixH(sectionCombo, 34);
            if (sections.isEmpty()) showNoSections();
            else {
                sectionCombo.setSelectedIndex(0);
                sectionCombo.addActionListener(ev -> { clearDetail(); reloadAll(); });
                reloadAll();
            }
        }, e -> { footer.setText("Could not load your sections."); fail(e); });
    }

    private JComponent listCard() {
        JButton exportBtn = Ui.outline("Export records ↓");
        exportBtn.addActionListener(e -> export());
        Ui.Card c = Ui.card("Today's class list", "Live attendance for your selected section.", exportBtn);
        JPanel bar = Ui.transparent(new BorderLayout());
        bar.add(Ui.filters(sectionCombo, search, statusCombo), BorderLayout.WEST);
        presentWrap.add(Ui.pill("…", Ui.Tone.NEUTRAL), BorderLayout.EAST);
        bar.add(presentWrap, BorderLayout.EAST);
        emptyNote.setVisible(false);
        JPanel foot = Ui.transparent(new BorderLayout());
        foot.setBorder(new javax.swing.border.EmptyBorder(10, 0, 0, 0));
        foot.add(footer, BorderLayout.WEST);
        c.body.add(Ui.stack(12, bar, emptyNote, Ui.tableView(table), foot));
        return c;
    }

    private JComponent detailCard() {
        Ui.Card c = Ui.card("Attendance details", null, null);
        clearDetail();
        c.body.add(detailBody, BorderLayout.NORTH);
        return c;
    }

    private void clearDetail() {
        detailToken++;
        detailBody.removeAll();
        detailBody.add(Ui.muted("Select a student from the class list."), BorderLayout.NORTH);
        detailBody.revalidate();
        detailBody.repaint();
    }

    private void showNoSections() {
        sectionCombo.setEnabled(false);
        search.setEnabled(false);
        statusCombo.setEnabled(false);
        emptyNote.setVisible(true);
        strength.set("0", "No class assigned");
        present.set("0", "No class assigned");
        absent.set("0", "No class assigned");
        excused.set("0", "No class assigned");
        setPresentPill("No class", Ui.Tone.NEUTRAL);
        footer.setText("Nothing to show yet.");
        detailToken++;
        detailBody.removeAll();
        detailBody.add(Ui.muted("No class assigned."), BorderLayout.NORTH);
        detailBody.revalidate();
        detailBody.repaint();
    }

    private void reloadAll() {
        if (sections.isEmpty()) return;
        int t = ++token;
        int idx = Math.max(0, sectionCombo.getSelectedIndex());
        Integer sid = sections.get(idx).id();
        String kw = search.getText();
        String status = (String) statusCombo.getSelectedItem();
        String label = sections.get(idx).label();
        footer.setText("Loading…");
        Core.async(() -> new Data(Core.classCounts(sid), Core.classRows(sid, kw, status)), d -> {
            if (t != token) return;
            Core.Counts n = d.counts();
            strength.set(String.valueOf(n.enrolled()), label);
            present.set(String.valueOf(n.attended()), n.rate() + " attendance · " + n.late() + " late");
            absent.set(String.valueOf(n.absent()), n.absent() == 0 ? "Everyone accounted for" : "Unexcused · review reasons");
            excused.set(String.valueOf(n.excused()), n.excused() == 1 ? "Approved absence" : "Approved absences");
            setPresentPill(n.attended() + " / " + n.enrolled() + " present", n.absent() > 0 ? Ui.Tone.WARN : Ui.Tone.ACCENT);
            setRows(d.rows());
            footer.setText(d.rows().isEmpty()
                    ? (n.enrolled() == 0 ? "No students are enrolled in this section yet." : "No students match the current filters.")
                    : "Showing " + d.rows().size() + " of " + n.enrolled() + " students");
        }, e -> { if (t != token) return; footer.setText("Could not load the class list."); fail(e); });
    }

    private void setPresentPill(String text, Ui.Tone tone) {
        presentWrap.removeAll();
        presentWrap.add(Ui.pill(text, tone), BorderLayout.EAST);
        presentWrap.revalidate();
        presentWrap.repaint();
    }

    private void setRows(List<Core.Row> rows) {
        ids.clear();
        for (Core.Row r : rows) ids.add((Integer) r.key());
        ((DefaultTableModel) table.getModel()).setDataVector(Core.cells(rows), COLS);
    }

    private void loadDetail(int studentId) {
        int t = ++detailToken;
        String section = sectionCombo.getSelectedItem() == null ? "" : String.valueOf(sectionCombo.getSelectedItem());
        Core.async(() -> Core.classDetail(studentId), d -> {
            if (t != detailToken) return;
            detailBody.removeAll();
            JPanel head = Ui.transparent(new BorderLayout(12, 0));
            head.add(Ui.avatar(d.initials(), 42), BorderLayout.WEST);
            head.add(Ui.stack(2, Ui.bold(d.name(), 15f), Ui.small(section + " · " + d.when())), BorderLayout.CENTER);
            JPanel st = Ui.transparent(new BorderLayout());
            st.add(Ui.pill(d.status(), Ui.toneFor(d.status())), BorderLayout.WEST);
            JButton action;
            if ("Absent".equals(d.status())) {
                action = Ui.primary("Mark excused");
                action.addActionListener(e -> openExcuseDialog(studentId, d.name()));
            } else {
                action = Ui.primary("Manage excused absence →");
                action.addActionListener(e -> AppShell.go("Excused absences"));
            }
            detailBody.add(Ui.stack(12, head, Ui.sep(),
                    Ui.caps("Status"), st,
                    Ui.field("Reason", d.reason()),
                    Ui.field("Marked by", d.markedBy()),
                    Ui.note("Keep the class record accurate. Excused days do not count toward the absence limit.", 250),
                    action), BorderLayout.NORTH);
            detailBody.revalidate();
            detailBody.repaint();
        }, this::fail);
    }

    private void openExcuseDialog(int studentId, String name) {
        JTextField date = Ui.field("YYYY-MM-DD", 12);
        date.setText(LocalDate.now().toString());
        JTextArea reason = reasonArea();
        JPanel form = Ui.stack(10, Ui.bold(name, 14f),
                Ui.labeled("Date", date),
                Ui.labeled("Reason", new JScrollPane(reason)),
                Ui.note("Excused days do not count toward the absence limit.", 280));
        int pick = JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(this), form,
                "Mark excused absence", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (pick != JOptionPane.OK_OPTION) return;
        LocalDate d;
        try { d = Core.parseDate(date.getText()); }
        catch (RuntimeException ex) { fail(ex); return; }
        String r = reason.getText();
        Core.async(() -> { Core.markExcused(studentId, d, r); return Boolean.TRUE; },
                ok -> { reloadAll(); loadDetail(studentId); }, this::fail);
    }

    private JTextArea reasonArea() {
        JTextArea reason = new JTextArea(4, 20);
        reason.setLineWrap(true);
        reason.setWrapStyleWord(true);
        reason.putClientProperty("JTextField.placeholderText", "Reason for the absence");
        reason.setMargin(new Insets(6, 8, 6, 8));
        return reason;
    }

    private void export() {
        int n = table.getRowCount();
        if (n == 0) {
            JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this),
                    "There is nothing to export yet.", "Export records", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("class-attendance.csv"));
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