package com.ui;

import com.Core;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

public class TeacherSectionPanel extends Ui.Page {

    private final JPanel stats = Ui.transparent(new BorderLayout());
    private final Ui.Card sectionDetail = Ui.card("Section details", "Select a section to manage its adviser.", null);
    private final Ui.DataTable teacherTable = new Ui.DataTable(
            new String[]{"Teacher", "Employee no.", "Email", "Advisory", "Action"}, new Object[0][]).links(4);
    private final Ui.DataTable sectionTable = new Ui.DataTable(
            new String[]{"Section", "Grade", "School year", "Adviser", "Students", "Action"}, new Object[0][]).links(5);
    private final JTextField teacherSearch = Ui.search("Search name, employee no. or email", 22);
    private final JTextField sectionSearch = Ui.search("Search section", 22);
    private final JLabel teacherCount = Ui.small("Loading…");
    private final JLabel sectionCount = Ui.small("Loading…");
    private final JLabel teacherState = Ui.muted("Loading teachers…");
    private final JLabel sectionState = Ui.muted("Loading sections…");

    private List<Core.Item> teacherItems = List.of();
    private List<Core.Row> teacherRows = List.of();
    private List<Core.Row> sectionRows = List.of();
    private Integer selectedSectionId;
    private int request;

    public TeacherSectionPanel() {
        block(Ui.header("Workspace / Teachers & sections", "Teachers & sections", "Manage teachers, sections and advisers."), 0);
        setStats(
                Ui.statCard("Teachers", "…", "Loading…", Ui.Kind.PEOPLE),
                Ui.statCard("Sections", "…", "Loading…", Ui.Kind.BOOK),
                Ui.statCard("Advisers assigned", "…", "Loading…", Ui.Kind.CHECK),
                Ui.statCard("Without adviser", "…", "Loading…", Ui.Kind.WARN));
        block(stats, 18);
        block(Ui.cols(16, new double[]{2, 1}, Ui.stack(16, teachersCard(), sectionsCard()), sectionDetailCard()), 16);
        finish();
        wireFilters();
        reload();
    }

    private JComponent teachersCard() {
        JButton add = Ui.primary("+  Add teacher");
        add.addActionListener(e -> addTeacherDialog());
        Ui.Card c = Ui.card("Teachers", "Teacher profiles and their login accounts.", add);
        JPanel bar = Ui.transparent(new BorderLayout());
        bar.add(Ui.filters(teacherSearch), BorderLayout.WEST);
        bar.add(teacherCount, BorderLayout.EAST);
        c.body.add(Ui.stack(12, bar, teacherState, Ui.tableView(teacherTable)));
        return c;
    }

    private JComponent sectionsCard() {
        JButton add = Ui.primary("+  Add section");
        add.addActionListener(e -> addSectionDialog());
        Ui.Card c = Ui.card("Sections", "Class sections and who advises them.", add);
        JPanel bar = Ui.transparent(new BorderLayout());
        bar.add(Ui.filters(sectionSearch), BorderLayout.WEST);
        bar.add(sectionCount, BorderLayout.EAST);
        c.body.add(Ui.stack(12, bar, sectionState, Ui.tableView(sectionTable)));
        return c;
    }

    private JComponent sectionDetailCard() {
        resetSectionDetail();
        return sectionDetail;
    }

    private void wireFilters() {
        DocumentListener live = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { reload(); }
            @Override public void removeUpdate(DocumentEvent e) { reload(); }
            @Override public void changedUpdate(DocumentEvent e) { reload(); }
        };
        teacherSearch.getDocument().addDocumentListener(live);
        sectionSearch.getDocument().addDocumentListener(live);
        teacherTable.setAutoCreateRowSorter(true);
        sectionTable.setAutoCreateRowSorter(true);
        teacherTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int viewRow = teacherTable.rowAtPoint(e.getPoint());
                if (viewRow < 0) return;
                int modelRow = teacherTable.convertRowIndexToModel(viewRow);
                if (modelRow >= 0 && modelRow < teacherRows.size()) editTeacherDialog(teacherRows.get(modelRow));
            }
        });
        sectionTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int viewRow = sectionTable.rowAtPoint(e.getPoint());
                if (viewRow < 0) return;
                int modelRow = sectionTable.convertRowIndexToModel(viewRow);
                if (modelRow >= 0 && modelRow < sectionRows.size()) {
                    Core.Row row = sectionRows.get(modelRow);
                    selectedSectionId = (Integer) row.key();
                    renderSectionDetail(row);
                }
            }
        });
    }

    private void reload() {
        String teacherKeyword = teacherSearch.getText().trim();
        String sectionKeyword = sectionSearch.getText().trim();
        int seq = ++request;
        Core.async(() -> Core.teachersAndSections(teacherKeyword, sectionKeyword), d -> {
            if (seq != request) return;
            apply(d);
        }, this::showError);
    }

    private void apply(Core.TeachersSections d) {
        teacherItems = d.teacherItems();
        teacherRows = d.teacherRows();
        sectionRows = d.sectionRows();
        setStats(
                Ui.statCard("Teachers", fmt(d.teachers()), "Registered profiles", Ui.Kind.PEOPLE),
                Ui.statCard("Sections", fmt(d.sections()), "This school year", Ui.Kind.BOOK),
                Ui.statCard("Advisers assigned", fmt(d.advisers()), "Teachers advising a section", Ui.Kind.CHECK),
                Ui.statCard("Without adviser", fmt(d.withoutAdviser()),
                        d.withoutAdviser() == 0 ? "Every section is covered" : "Assign before classes start", Ui.Kind.WARN));

        DefaultTableModel tm = (DefaultTableModel) teacherTable.getModel();
        tm.setRowCount(0);
        for (Core.Row r : teacherRows) {
            Object[] cells = r.cells();
            tm.addRow(new Object[]{cells[0], cells[1], cells[2], cells[3], "Edit"});
        }
        teacherCount.setText(teacherRows.size() + " shown · " + fmt(d.teachers()) + " total");
        teacherState.setText(teacherRows.isEmpty() ? "No teachers match your search." : "");
        teacherState.setVisible(teacherRows.isEmpty());

        DefaultTableModel sm = (DefaultTableModel) sectionTable.getModel();
        sm.setRowCount(0);
        for (Core.Row r : sectionRows) sm.addRow(r.cells());
        sectionCount.setText(sectionRows.size() + " shown · " + fmt(d.sections()) + " total");
        sectionState.setText(sectionRows.isEmpty() ? "No sections match your search." : "");
        sectionState.setVisible(sectionRows.isEmpty());

        if (selectedSectionId != null) {
            Core.Row match = null;
            for (Core.Row r : sectionRows) if (selectedSectionId.equals(r.key())) { match = r; break; }
            if (match != null) renderSectionDetail(match); else resetSectionDetail();
        }
        teacherState.getParent().revalidate();
        sectionState.getParent().revalidate();
    }

    private void renderSectionDetail(Core.Row row) {
        Object[] c = row.cells();
        JButton adviser = Ui.primary("Set adviser");
        int sectionId = (Integer) row.key();
        String currentAdviser = String.valueOf(c[3]);
        adviser.addActionListener(e -> adviserDialog(sectionId, currentAdviser));
        setSectionDetail(Ui.stack(12,
                Ui.field("Section", c[1] + " " + c[0]),
                Ui.field("School year", String.valueOf(c[2])),
                Ui.field("Adviser", currentAdviser),
                Ui.field("Students", String.valueOf(c[4])),
                Ui.note("Removing an adviser keeps the section and its students.", 250),
                adviser));
    }

    private void resetSectionDetail() {
        selectedSectionId = null;
        setSectionDetail(Ui.stack(12, Ui.note("Select a section in the table to see its details and change its adviser.", 250)));
    }

    private void setSectionDetail(JComponent content) {
        sectionDetail.body.removeAll();
        sectionDetail.body.add(content, BorderLayout.NORTH);
        sectionDetail.body.revalidate();
        sectionDetail.body.repaint();
    }

    private void addTeacherDialog() {
        JTextField name = Ui.field("Full name", 18);
        JTextField employeeNo = Ui.field("e.g. T-0142", 18);
        JTextField email = Ui.field("name@school.edu (optional)", 18);
        JTextField contact = Ui.field("Contact number (optional)", 18);
        JTextField username = Ui.field("Login username", 18);
        JPasswordField password = Ui.password("At least 8 characters");
        JPanel form = Ui.stack(10,
                Ui.labeled("Full name", name),
                Ui.labeled("Employee no.", employeeNo),
                Ui.labeled("Email", email),
                Ui.labeled("Contact", contact),
                Ui.labeled("Username", username),
                Ui.labeled("Password", password));
        if (JOptionPane.showConfirmDialog(window(), form, "Add teacher",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        String pass = new String(password.getPassword());
        mutate(() -> Core.addTeacher(name.getText(), employeeNo.getText(), email.getText(),
                contact.getText(), username.getText(), pass));
    }

    private void editTeacherDialog(Core.Row row) {
        int teacherId = (Integer) row.key();
        Core.async(() -> Core.teacherForEdit(teacherId), found -> {
            if (found.isEmpty()) { showError(new Core.UserError("That teacher no longer exists.")); return; }
            editTeacherForm(found.get());
        }, this::showError);
    }

    private void editTeacherForm(Core.TeacherEdit t) {
        JTextField name = Ui.field("Full name", 18);
        name.setText(t.fullName());
        JTextField employeeNo = Ui.field("e.g. T-0142", 18);
        employeeNo.setText(t.employeeNo());
        JTextField email = Ui.field("name@school.edu (optional)", 18);
        if (t.email() != null) email.setText(t.email());
        JTextField contact = Ui.field("Contact number", 18);
        if (t.contactNo() != null) contact.setText(t.contactNo());
        JPanel form = Ui.stack(10,
                Ui.labeled("Full name", name),
                Ui.labeled("Employee no.", employeeNo),
                Ui.labeled("Email", email),
                Ui.labeled("Contact", contact));
        Object[] options = {"Save changes", "Delete teacher", "Cancel"};
        int choice = JOptionPane.showOptionDialog(window(), form, "Edit teacher",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        if (choice == 0) {
            mutate(() -> Core.updateTeacher(t.teacherId(), name.getText(), employeeNo.getText(),
                    email.getText(), contact.getText()));
        } else if (choice == 1) {
            int ok = JOptionPane.showConfirmDialog(window(),
                    "Delete " + t.fullName() + "?\nThis removes the teacher profile and login account. Sections they advise are kept.",
                    "Delete teacher", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (ok == JOptionPane.YES_OPTION) mutate(() -> Core.deleteTeacher(t.teacherId()));
        }
    }

    private void addSectionDialog() {
        JTextField name = Ui.field("e.g. TechPro C", 18);
        JComboBox<String> grade = Ui.combo("Grade 10", "Grade 11", "Grade 12");
        grade.setSelectedIndex(1);
        JTextField schoolYear = Ui.field("e.g. 2026–2027", 18);
        schoolYear.setText(Year.now() + "–" + (Year.now().getValue() + 1));
        JComboBox<Core.Item> adviser = itemCombo(adviserChoices());
        JPanel form = Ui.stack(10,
                Ui.labeled("Section name", name),
                Ui.labeled("Grade level", grade),
                Ui.labeled("School year", schoolYear),
                Ui.labeled("Adviser", adviser));
        if (JOptionPane.showConfirmDialog(window(), form, "Add section",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        int g = 10 + grade.getSelectedIndex();
        Core.Item adv = (Core.Item) adviser.getSelectedItem();
        Integer adviserId = adv == null ? null : adv.id();
        mutate(() -> Core.addSection(name.getText(), g, schoolYear.getText(), adviserId));
    }

    private void adviserDialog(int sectionId, String currentAdviser) {
        JComboBox<Core.Item> adviser = itemCombo(adviserChoices());
        for (int i = 0; i < adviser.getItemCount(); i++)
            if (adviser.getItemAt(i).label().equals(currentAdviser)) { adviser.setSelectedIndex(i); break; }
        JPanel form = Ui.stack(10,
                Ui.labeled("Adviser", adviser),
                Ui.note("Removing an adviser keeps the section and its students.", 260));
        if (JOptionPane.showConfirmDialog(window(), form, "Set adviser",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        Core.Item adv = (Core.Item) adviser.getSelectedItem();
        Integer adviserId = adv == null ? null : adv.id();
        mutate(() -> Core.setAdviser(sectionId, adviserId));
    }

    private List<Core.Item> adviserChoices() {
        List<Core.Item> out = new ArrayList<>();
        out.add(new Core.Item(null, "No adviser"));
        out.addAll(teacherItems);
        return out;
    }

    private void mutate(Runnable write) {
        Core.async(() -> { write.run(); return Boolean.TRUE; }, ok -> reload(), this::showError);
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

    private static JComboBox<Core.Item> itemCombo(List<Core.Item> items) {
        return Ui.fixH(new JComboBox<>(items.toArray(new Core.Item[0])), 34);
    }

    private static String fmt(int n) { return String.format("%,d", n); }
}