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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Teacher excused-absence review backed by the database. */
public class ExcusedAbsencePanel extends Ui.Page {

    private static final String[] COLS = {"Student", "Date", "Reason", "Marked by", "Status", "Action"};
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private record Data(Core.ExcusedOverview overview, List<Core.Row> rows, List<Core.Item> sections) {}

    private final List<Core.Row> rows = new ArrayList<>();
    private final List<Core.Item> studentItems = new ArrayList<>();
    private int token;

    private final JComboBox<String> monthsCombo = Ui.combo();
    private final JTextField search = Ui.search("Search student", 14);
    private final JButton removeBtn = Ui.outline("Remove excuse");
    private final Ui.DataTable table = new Ui.DataTable(COLS, new Object[0][0]).pills(4).links(5).widths(120, 100, 160, 120, 80, 50);
    private final JLabel footer = Ui.small("Loading…");
    private final JComboBox<String> studentsCombo = Ui.combo();
    private final JTextField dateField = Ui.field("YYYY-MM-DD", 12);
    private final JTextArea reason = reasonArea();
    private final JButton markBtn = Ui.primary("Mark as excused");
    private final JComponent formNote = Ui.note("No enrolled students are available yet. Ask the administrator to assign you a section with enrolled students.", 250);
    private final JComponent listNote = Ui.note("No sections are assigned to you yet, so there are no excused absences to review.", 520);
    private final Stat today = new Stat("Excused today", Ui.Kind.CALENDAR);
    private final Stat week = new Stat("This week", Ui.Kind.CHECK);
    private final Stat month = new Stat("This month", Ui.Kind.DOC);
    private final Stat need = new Stat("Needs an excuse", Ui.Kind.WARN);

    public ExcusedAbsencePanel() {
        block(Ui.header("Workspace / Excused absences", "Excused absences", "Mark, review and edit approved absences for your class."), 0);
        block(Ui.equal(16, today.card, week.card, month.card, need.card), 18);
        block(Ui.cols(16, new double[]{2, 1}, listCard(), formCard()), 16);
        finish();

        for (int i = 0; i < 6; i++) monthsCombo.addItem(LocalDate.now().minusMonths(i).format(MONTH));
        monthsCombo.setPreferredSize(null);
        monthsCombo.setPrototypeDisplayValue("September 2026");
        Ui.fixH(monthsCombo, 34);
        dateField.setText(LocalDate.now().toString());

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        removeBtn.setEnabled(false);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) removeBtn.setEnabled(table.getSelectedRow() >= 0);
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int vr = table.rowAtPoint(e.getPoint()), vc = table.columnAtPoint(e.getPoint());
                if (vr < 0 || vc != 5) return;
                editReason(table.convertRowIndexToModel(vr));
            }
        });

        monthsCombo.addActionListener(e -> reloadAll());
        removeBtn.addActionListener(e -> removeSelected());
        Timer debounce = new Timer(280, e -> reloadAll());
        debounce.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { debounce.restart(); }
            @Override public void removeUpdate(DocumentEvent e) { debounce.restart(); }
            @Override public void changedUpdate(DocumentEvent e) { debounce.restart(); }
        });

        markBtn.addActionListener(e -> markExcused());
        reloadAll();
    }

    private JComponent listCard() {
        JButton exportBtn = Ui.outline("Export records ↓");
        exportBtn.addActionListener(e -> export());
        Ui.Card c = Ui.card("Excused absence review", "Keep attendance records accurate.", exportBtn);
        listNote.setVisible(false);
        JPanel foot = Ui.transparent(new BorderLayout());
        foot.setBorder(new javax.swing.border.EmptyBorder(10, 0, 0, 0));
        foot.add(footer, BorderLayout.WEST);
        c.body.add(Ui.stack(12, Ui.filters(monthsCombo, search, removeBtn), listNote, Ui.tableView(table), foot));
        return c;
    }

    private JComponent formCard() {
        Ui.Card c = Ui.card("Mark excused absence", "Choose an absent student and give a reason.", null);
        JButton clear = Ui.outline("Clear");
        clear.addActionListener(e -> {
            reason.setText("");
            dateField.setText(LocalDate.now().toString());
            if (studentsCombo.getItemCount() > 0) studentsCombo.setSelectedIndex(0);
        });
        formNote.setVisible(false);
        c.body.add(Ui.stack(12,
                Ui.labeled("Student", studentsCombo),
                Ui.labeled("Date", dateField),
                Ui.labeled("Reason", new JScrollPane(reason)),
                formNote,
                Ui.note("The absence will no longer count toward the school limit.", 250),
                markBtn, clear), BorderLayout.NORTH);
        return c;
    }

    private void reloadAll() {
        int t = ++token;
        String kw = search.getText();
        int monthsBack = Math.max(0, monthsCombo.getSelectedIndex());
        footer.setText("Loading…");
        Core.async(() -> new Data(Core.excusedOverview(), Core.excusedRows(kw, monthsBack), Core.mySectionItems()), d -> {
            if (t != token) return;
            Core.ExcusedOverview o = d.overview();
            LocalDate now = LocalDate.now();
            today.set(String.valueOf(o.today()), o.today() == 1 ? "Approved absence" : "Approved absences");
            week.set(String.valueOf(o.week()), Core.shortDate(now.with(DayOfWeek.MONDAY)) + " – " + Core.shortDate(now));
            month.set(String.valueOf(o.month()), now.format(MONTH));
            need.set(String.valueOf(o.needExcuse()), "Absent today, not yet excused");

            boolean noSections = d.sections().isEmpty();
            listNote.setVisible(noSections);
            monthsCombo.setEnabled(!noSections);
            search.setEnabled(!noSections);
            fillStudents(o.studentItems());

            rows.clear();
            rows.addAll(d.rows());
            ((DefaultTableModel) table.getModel()).setDataVector(Core.cells(d.rows()), COLS);
            removeBtn.setEnabled(false);
            String period = LocalDate.now().minusMonths(monthsBack).format(MONTH);
            footer.setText(d.rows().isEmpty()
                    ? (noSections ? "Nothing to show yet." : "No excused absences in " + period + " match the search.")
                    : d.rows().size() + (d.rows().size() == 1 ? " excused day" : " excused days") + " in " + period);
        }, e -> { if (t != token) return; footer.setText("Could not load excused absences."); fail(e); });
    }

    private void fillStudents(List<Core.Item> items) {
        Integer keep = studentsCombo.getSelectedIndex() >= 0 && studentsCombo.getSelectedIndex() < studentItems.size()
                ? studentItems.get(studentsCombo.getSelectedIndex()).id() : null;
        studentItems.clear();
        studentItems.addAll(items);
        studentsCombo.removeAllItems();
        for (Core.Item i : items) studentsCombo.addItem(i.label());
        studentsCombo.setPreferredSize(null);
        studentsCombo.setPrototypeDisplayValue("Sample Student One");
        Ui.fixH(studentsCombo, 34);
        boolean enabled = !items.isEmpty();
        studentsCombo.setEnabled(enabled);
        dateField.setEnabled(enabled);
        reason.setEnabled(enabled);
        markBtn.setEnabled(enabled);
        formNote.setVisible(!enabled);
        if (enabled && keep != null)
            for (int i = 0; i < items.size(); i++)
                if (items.get(i).id().equals(keep)) { studentsCombo.setSelectedIndex(i); break; }
    }

    private void markExcused() {
        int idx = studentsCombo.getSelectedIndex();
        if (idx < 0 || idx >= studentItems.size()) return;
        int studentId = studentItems.get(idx).id();
        LocalDate d;
        try { d = Core.parseDate(dateField.getText()); }
        catch (RuntimeException ex) { fail(ex); return; }
        String r = reason.getText();
        markBtn.setEnabled(false);
        Core.async(() -> { Core.markExcused(studentId, d, r); return Boolean.TRUE; },
                ok -> { markBtn.setEnabled(true); reason.setText(""); reloadAll(); },
                e -> { markBtn.setEnabled(true); fail(e); });
    }

    private void editReason(int modelRow) {
        if (modelRow < 0 || modelRow >= rows.size()) return;
        Object[] key = (Object[]) rows.get(modelRow).key();
        int excusedId = (Integer) key[0];
        String name = String.valueOf(table.getModel().getValueAt(modelRow, 0));
        String date = String.valueOf(table.getModel().getValueAt(modelRow, 1));
        JTextArea edit = reasonArea();
        edit.setText(String.valueOf(key[1]));
        JPanel form = Ui.stack(10, Ui.bold(name, 14f), Ui.small(date),
                Ui.labeled("Reason", new JScrollPane(edit)),
                Ui.note("The reason is visible to the student and in reports.", 280));
        int pick = JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(this), form,
                "Edit excused absence", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (pick != JOptionPane.OK_OPTION) return;
        String r = edit.getText();
        Core.async(() -> { Core.updateExcusedReason(excusedId, r); return Boolean.TRUE; },
                ok -> reloadAll(), this::fail);
    }

    private void removeSelected() {
        int vr = table.getSelectedRow();
        if (vr < 0) return;
        int mr = table.convertRowIndexToModel(vr);
        if (mr >= rows.size()) return;
        Object[] key = (Object[]) rows.get(mr).key();
        int excusedId = (Integer) key[0];
        String name = String.valueOf(table.getModel().getValueAt(mr, 0));
        String date = String.valueOf(table.getModel().getValueAt(mr, 1));
        JPanel form = Ui.stack(8, Ui.bold("Remove this excused absence?", 14f),
                Ui.plain(name + " · " + date),
                Ui.note("The day will count as an unexcused absence again.", 300));
        int pick = JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(this), form,
                "Remove excuse", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (pick != JOptionPane.YES_OPTION) return;
        Core.async(() -> { Core.removeExcused(excusedId); return Boolean.TRUE; },
                ok -> reloadAll(), this::fail);
    }

    private JTextArea reasonArea() {
        JTextArea area = new JTextArea(4, 18);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.putClientProperty("JTextField.placeholderText", "Reason for the absence");
        area.setMargin(new Insets(6, 8, 6, 8));
        return area;
    }

    private void export() {
        int n = table.getRowCount();
        if (n == 0) {
            JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this),
                    "There is nothing to export yet.", "Export records", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("excused-absences.csv"));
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