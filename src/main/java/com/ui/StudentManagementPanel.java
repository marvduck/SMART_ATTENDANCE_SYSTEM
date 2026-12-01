package com.ui;

import com.Core;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

public class StudentManagementPanel extends Ui.Page {

    private final JPanel stats = Ui.transparent(new BorderLayout());
    private final JPanel footerHost = Ui.transparent(new BorderLayout());
    private final Ui.Card profile = Ui.card("Student profile", null, null);
    private final Ui.DataTable table = new Ui.DataTable(
            new String[]{"Student", "Section", "RFID", "Status", "Action"}, new Object[0][]).pills(2, 3).links(4);
    private final JTextField search = Ui.search("Search name or LRN", 16);
    private final JComboBox<String> grade = Ui.combo("All grades", "Grade 11", "Grade 12");
    private final JComboBox<String> cardFilter = Ui.combo("All RFID status", "Linked", "No card", "Lost", "Disabled");
    private final JComboBox<Core.Item> section = itemCombo(List.of(new Core.Item(null, "All sections")));
    private final JLabel resultCount = Ui.small("Loading…");
    private final JLabel tableState = Ui.muted("Loading students…");

    private List<Core.Item> sectionItems = List.of(new Core.Item(null, "All sections"));
    private int[] ids = new int[0];
    private int rowRequest;
    private boolean syncing;

    public StudentManagementPanel() {
        block(Ui.header("Workspace / Students", "Student directory", "Manage student records, login accounts and RFID card links."), 0);
        setStats(
                Ui.statCard("Enrolled students", "…", "Loading…", Ui.Kind.PEOPLE),
                Ui.statCard("RFID cards active", "…", "Loading…", Ui.Kind.CARD),
                Ui.statCard("Cards to assign", "…", "Loading…", Ui.Kind.WARN),
                Ui.statCard("Sections", "…", "Loading…", Ui.Kind.BOOK));
        block(stats, 18);
        block(Ui.cols(16, new double[]{2, 1}, listCard(), profileCard()), 16);
        finish();
        wireFilters();
        reload();
    }

    private JComponent listCard() {
        JButton add = Ui.primary("+  Add student");
        add.addActionListener(e -> addDialog());
        Ui.Card c = Ui.card("Enrolled students", "Search, filter and open a student record.", add);
        JPanel bar = Ui.transparent(new BorderLayout());
        bar.add(Ui.filters(search, grade, section, cardFilter), BorderLayout.WEST);
        bar.add(resultCount, BorderLayout.EAST);
        setFooter("Loading students…");
        c.body.add(Ui.stack(12, bar, tableState, Ui.tableView(table), footerHost));
        return c;
    }

    private JComponent profileCard() {
        resetProfile();
        return profile;
    }

    private void wireFilters() {
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { reloadRows(); }
            @Override public void removeUpdate(DocumentEvent e) { reloadRows(); }
            @Override public void changedUpdate(DocumentEvent e) { reloadRows(); }
        });
        grade.addActionListener(e -> { if (!syncing) reloadRows(); });
        section.addActionListener(e -> { if (!syncing) reloadRows(); });
        cardFilter.addActionListener(e -> { if (!syncing) reloadRows(); });
        table.setAutoCreateRowSorter(true);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int viewRow = table.rowAtPoint(e.getPoint());
                if (viewRow < 0) return;
                int modelRow = table.convertRowIndexToModel(viewRow);
                if (modelRow < 0 || modelRow >= ids.length) return;
                openProfile(ids[modelRow]);
            }
        });
    }

    private void reload() {
        Core.async(Core::studentsOverview, this::applyOverview, this::showError);
        reloadRows();
    }

    private void applyOverview(Core.StudentsOverview o) {
        sectionItems = o.sectionItems();
        Core.Item chosen = (Core.Item) section.getSelectedItem();
        Integer keep = chosen == null ? null : chosen.id();
        syncing = true;
        section.setModel(new DefaultComboBoxModel<>(sectionItems.toArray(new Core.Item[0])));
        for (int i = 0; i < section.getItemCount(); i++)
            if (java.util.Objects.equals(section.getItemAt(i).id(), keep)) { section.setSelectedIndex(i); break; }
        syncing = false;
        String coverage = o.enrolled() == 0 ? "No enrolled students"
                : String.format("%.1f%% of enrolled", 100.0 * o.activeCards() / o.enrolled());
        setStats(
                Ui.statCard("Enrolled students", fmt(o.enrolled()), "Currently enrolled", Ui.Kind.PEOPLE),
                Ui.statCard("RFID cards active", fmt(o.activeCards()), coverage, Ui.Kind.CARD),
                Ui.statCard("Cards to assign", fmt(o.toAssign()), "Students without a card", Ui.Kind.WARN),
                Ui.statCard("Sections", fmt(o.sections()), "This school year", Ui.Kind.BOOK));
    }

    private void reloadRows() {
        String keyword = search.getText().trim();
        int gradeValue = grade.getSelectedIndex() <= 0 ? 0 : 10 + grade.getSelectedIndex();
        Core.Item sec = (Core.Item) section.getSelectedItem();
        Integer sectionId = sec == null ? null : sec.id();
        String card = (String) cardFilter.getSelectedItem();
        int request = ++rowRequest;
        tableState.setText("Loading students…");
        tableState.setVisible(true);
        Core.async(() -> Core.studentRows(keyword, gradeValue, sectionId, card), r -> {
            if (request != rowRequest) return;
            ids = r.ids();
            DefaultTableModel m = (DefaultTableModel) table.getModel();
            m.setRowCount(0);
            for (Object[] row : r.cells()) m.addRow(row);
            int shown = r.cells().length;
            resultCount.setText(fmt(r.total()) + (r.total() == 1 ? " result" : " results"));
            setFooter(shown == 0 ? "No students to show"
                    : "Showing 1–" + fmt(shown) + " of " + fmt(r.total()) + " students"
                    + (r.total() > shown ? " · refine your search to see the rest" : ""));
            tableState.setText("No students match the current search and filters.");
            tableState.setVisible(shown == 0);
            tableState.getParent().revalidate();
        }, this::showError);
    }

    private void openProfile(int studentId) {
        setProfile(Ui.stack(12, Ui.note("Loading student record…", 250)));
        Core.async(() -> Core.studentProfile(studentId), found -> {
            if (found.isEmpty()) {
                setProfile(Ui.stack(12, Ui.note("That student no longer exists.", 250)));
                return;
            }
            renderProfile(found.get());
        }, this::showError);
    }

    private void renderProfile(Core.Profile p) {
        JPanel head = Ui.transparent(new BorderLayout(12, 0));
        head.add(Ui.avatar(p.initials(), 46), BorderLayout.WEST);
        head.add(Ui.stack(2, Ui.bold(p.name(), 16f), Ui.small(p.lrn())), BorderLayout.CENTER);
        JButton edit = Ui.primary("Edit student");
        edit.addActionListener(e -> editDialog(p));
        JButton delete = Ui.outline("Delete student");
        delete.addActionListener(e -> confirmDelete(p));
        JButton card = Ui.outline("Manage RFID card →");
        card.addActionListener(e -> AppShell.go("RFID cards"));
        setProfile(Ui.stack(12, head, Ui.sep(),
                Ui.field("Section", p.section()),
                Ui.field("Adviser", p.adviser()),
                Ui.field("RFID card", p.card()),
                Ui.field("Login account", p.login()),
                Ui.field("Guardian contact", p.guardian()),
                Ui.field("Attendance", p.attendance()),
                edit, delete, card));
    }

    private void resetProfile() {
        setProfile(Ui.stack(12, Ui.note("Select a student in the table to open their record.", 250)));
    }

    private void setProfile(JComponent content) {
        profile.body.removeAll();
        profile.body.add(content, BorderLayout.NORTH);
        profile.body.revalidate();
        profile.body.repaint();
    }

    private void addDialog() {
        JTextField name = Ui.field("Full name", 18);
        JTextField lrn = Ui.field("12-digit LRN", 18);
        JComboBox<String> gradeIn = Ui.combo("Grade 11", "Grade 12");
        JComboBox<Core.Item> sectionIn = itemCombo(sectionChoices());
        JTextField guardian = Ui.field("Guardian name / contact", 18);
        JTextField username = Ui.field("Optional login username", 18);
        JPasswordField password = Ui.password("At least 8 characters");
        JPanel form = Ui.stack(10,
                Ui.labeled("Full name", name),
                Ui.labeled("LRN", lrn),
                Ui.equal(10, Ui.labeled("Grade", gradeIn), Ui.labeled("Section", sectionIn)),
                Ui.labeled("Guardian contact", guardian),
                Ui.labeled("Username (optional)", username),
                Ui.labeled("Password", password));
        if (JOptionPane.showConfirmDialog(window(), form, "Add student",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        int g = 11 + gradeIn.getSelectedIndex();
        Core.Item sec = (Core.Item) sectionIn.getSelectedItem();
        Integer sectionId = sec == null ? null : sec.id();
        String pass = new String(password.getPassword());
        mutate(() -> Core.addStudent(name.getText(), lrn.getText(), g, sectionId,
                guardian.getText(), username.getText(), pass));
    }

    private void editDialog(Core.Profile p) {
        Core.async(() -> Core.studentForEdit(p.studentId()), found -> {
            if (found.isEmpty()) { showError(new Core.UserError("That student no longer exists.")); return; }
            editForm(found.get());
        }, this::showError);
    }

    private void editForm(Core.StudentEdit s) {
        JTextField name = Ui.field("Full name", 18);
        name.setText(s.fullName());
        JTextField lrn = Ui.field("12-digit LRN", 18);
        lrn.setText(s.lrn());
        JComboBox<String> gradeIn = Ui.combo("Grade 11", "Grade 12");
        gradeIn.setSelectedIndex(s.gradeLevel() == 12 ? 1 : 0);
        JComboBox<Core.Item> sectionIn = itemCombo(sectionChoices());
        for (int i = 0; i < sectionIn.getItemCount(); i++)
            if (java.util.Objects.equals(sectionIn.getItemAt(i).id(), s.sectionId())) { sectionIn.setSelectedIndex(i); break; }
        JTextField guardian = Ui.field("Guardian name / contact", 18);
        if (s.guardianContact() != null) guardian.setText(s.guardianContact());
        JComboBox<String> statusIn = Ui.combo("Enrolled", "Dropped", "Transferred", "Graduated");
        statusIn.setSelectedItem(s.status());
        JPanel form = Ui.stack(10,
                Ui.labeled("Full name", name),
                Ui.labeled("LRN", lrn),
                Ui.equal(10, Ui.labeled("Grade", gradeIn), Ui.labeled("Section", sectionIn)),
                Ui.labeled("Guardian contact", guardian),
                Ui.labeled("Status", statusIn));
        if (JOptionPane.showConfirmDialog(window(), form, "Edit student",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        int newGrade = 11 + gradeIn.getSelectedIndex();
        Core.Item sec = (Core.Item) sectionIn.getSelectedItem();
        Integer sectionId = sec == null ? null : sec.id();
        String status = (String) statusIn.getSelectedItem();
        mutate(() -> Core.updateStudent(s.studentId(), name.getText(), lrn.getText(), newGrade,
                sectionId, guardian.getText(), status), () -> { reload(); openProfile(s.studentId()); });
    }

    private void confirmDelete(Core.Profile p) {
        int ok = JOptionPane.showConfirmDialog(window(),
                "Delete " + p.name() + "?\nThis removes the student record, card link and any login account.",
                "Delete student", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        mutate(() -> Core.deleteStudent(p.studentId()), () -> { resetProfile(); reload(); });
    }

    private List<Core.Item> sectionChoices() {
        List<Core.Item> out = new ArrayList<>();
        out.add(new Core.Item(null, "No section"));
        for (Core.Item i : sectionItems) if (i.id() != null) out.add(i);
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