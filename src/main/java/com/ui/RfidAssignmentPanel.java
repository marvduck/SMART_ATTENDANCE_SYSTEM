package com.ui;

import com.Core;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class RfidAssignmentPanel extends Ui.Page {

    private static final String[] COLS = {"Student", "Section", "Card UID", "Status", "Last tap", "Action"};

    private final JTextField search = Ui.search("Search student or card UID", 18);
    private final JComboBox<String> filter = Ui.combo("All cards", "Active", "Lost", "Disabled", "Unregistered");
    private final Ui.DataTable table = new Ui.DataTable(COLS, new Object[0][]).pills(3).links(5).widths(120, 100, 120, 90, 80, 70);
    private final JLabel countLabel = Ui.small("Loading…");
    private final JComboBox<Core.Item> studentCombo = Ui.fixH(new JComboBox<>(), 34);
    private final JTextField uidField = Ui.field("Type or paste the card UID", 16);
    private final JLabel waitLabel = Ui.label("Loading…", Font.BOLD, 12.5f, Ui.p().accent());
    private final JLabel linkedVal = statValue();
    private final JLabel freeVal = statValue();
    private final JLabel lostVal = statValue();
    private final JLabel invalidVal = statValue();
    private final Ui.Card invalidCard = Ui.card("Latest invalid card attempt", "Most recent unregistered tap at the gate.", null);
    private final Timer debounce = new Timer(280, e -> reload());

    private List<Core.Row> rows = new ArrayList<>();
    private Core.Rfid overview;
    private int seq;

    public RfidAssignmentPanel() {
        debounce.setRepeats(false);
        table.setAutoCreateRowSorter(true);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { debounce.restart(); }
            public void removeUpdate(DocumentEvent e) { debounce.restart(); }
            public void changedUpdate(DocumentEvent e) { debounce.restart(); }
        });
        filter.addActionListener(e -> reload());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int vr = table.rowAtPoint(e.getPoint());
                int vc = table.columnAtPoint(e.getPoint());
                if (vr < 0 || vc != 5) return;
                actOn(rows.get(table.convertRowIndexToModel(vr)));
            }
        });

        block(Ui.header("Workspace / RFID cards", "RFID card management", "Link cards to students, replace lost cards and review invalid scans."), 0);
        block(Ui.equal(16,
                stat("Linked cards", linkedVal, "Active and in use", Ui.Kind.CARD),
                stat("Unregistered", freeVal, "Students without a card", Ui.Kind.WARN),
                stat("Lost / disabled", lostVal, "Not accepted at the gate", Ui.Kind.CLOCK),
                stat("Invalid scans", invalidVal, "Today", Ui.Kind.CALENDAR)), 18);
        block(Ui.cols(16, new double[]{2, 1}, Ui.stack(16, assignmentsCard(), invalidCard), registerCard()), 16);
        finish();
        reload();
    }

    private JComponent assignmentsCard() {
        JButton export = Ui.outline("Export list ↓");
        export.addActionListener(e -> exportList());
        Ui.Card c = Ui.card("Student card assignments", "Every student and the card linked to them.", export);
        JPanel footer = Ui.transparent(new BorderLayout());
        footer.setBorder(new javax.swing.border.EmptyBorder(10, 0, 0, 0));
        footer.add(countLabel, BorderLayout.WEST);
        c.body.add(Ui.stack(12, Ui.filters(search, filter), Ui.tableView(table), footer), BorderLayout.CENTER);
        return c;
    }

    private JComponent registerCard() {
        Ui.Card c = Ui.card("Register RFID card", "Assign a card to a student who has none.", null);
        JPanel status = Ui.transparent(new BorderLayout(8, 0));
        status.add(new JLabel(Ui.icon(Ui.Kind.CLOCK, 16, Ui.p().accent())), BorderLayout.WEST);
        status.add(waitLabel, BorderLayout.CENTER);
        JButton register = Ui.primary("Register card");
        register.addActionListener(e -> {
            Core.Item chosen = (Core.Item) studentCombo.getSelectedItem();
            Integer id = chosen == null ? null : chosen.id();
            String uid = uidField.getText();
            Core.async(() -> { Core.registerCard(id, uid); return Boolean.TRUE; }, ok -> {
                uidField.setText("");
                reload();
                JOptionPane.showMessageDialog(window(), "Card registered.", "RFID cards", JOptionPane.INFORMATION_MESSAGE);
            }, ex -> error("Could not register card", ex));
        });
        JButton clear = Ui.outline("Clear form");
        clear.addActionListener(e -> {
            uidField.setText("");
            if (studentCombo.getItemCount() > 0) studentCombo.setSelectedIndex(0);
        });
        c.body.add(Ui.stack(12,
                Ui.labeled("1 · Student", studentCombo),
                Ui.labeled("2 · Card UID", uidField),
                Ui.box(status),
                Ui.note("Type the UID printed on the card, or paste the value shown by the gate reader. It is saved in upper case.", 250),
                register, clear), BorderLayout.NORTH);
        return c;
    }

    private void reload() {
        final int my = ++seq;
        String kw = search.getText();
        String f = (String) filter.getSelectedItem();
        Core.async(() -> new Object[]{Core.rfidOverview(), Core.rfidRows(kw, f)},
                res -> { if (my == seq) apply(res); },
                e -> { if (my == seq) { countLabel.setText("Could not load cards"); error("Could not load RFID data", e); } });
    }

    @SuppressWarnings("unchecked")
    private void apply(Object[] res) {
        overview = (Core.Rfid) res[0];
        rows = (List<Core.Row>) res[1];
        linkedVal.setText(String.valueOf(overview.linked()));
        freeVal.setText(String.valueOf(overview.withoutCard()));
        lostVal.setText(String.valueOf(overview.lostOrDisabled()));
        invalidVal.setText(String.valueOf(overview.invalidToday()));
        ((DefaultTableModel) table.getModel()).setDataVector(Core.cells(rows), COLS);
        countLabel.setText(rows.size() + (rows.size() == 1 ? " student shown" : " students shown"));

        Object selected = studentCombo.getSelectedItem();
        Integer keep = selected instanceof Core.Item it ? it.id() : null;
        DefaultComboBoxModel<Core.Item> model = new DefaultComboBoxModel<>();
        for (Core.Item item : overview.studentsWithoutCard()) model.addElement(item);
        studentCombo.setModel(model);
        for (int i = 0; i < model.getSize(); i++)
            if (model.getElementAt(i).id().equals(keep)) { studentCombo.setSelectedIndex(i); break; }
        int waiting = overview.studentsWithoutCard().size();
        waitLabel.setText(waiting + (waiting == 1 ? " student waiting for a card" : " students waiting for a card"));

        invalidCard.body.removeAll();
        invalidCard.body.add(invalidBody(), BorderLayout.CENTER);
        invalidCard.revalidate();
        invalidCard.repaint();
    }

    private JComponent invalidBody() {
        JPanel row = Ui.transparent(new BorderLayout(12, 0));
        if (overview == null || overview.invalidUid() == null) {
            row.add(new JLabel(Ui.icon(Ui.Kind.CHECK, 22, Ui.p().accent())), BorderLayout.WEST);
            row.add(Ui.stack(3, Ui.bold("No invalid card attempts", 13f),
                    Ui.small("Unregistered taps at the gate will appear here.")), BorderLayout.CENTER);
            row.add(Ui.pill("All clear", Ui.Tone.ACCENT), BorderLayout.EAST);
            return row;
        }
        String uid = overview.invalidUid();
        row.add(new JLabel(Ui.icon(Ui.Kind.CARD, 22, Ui.p().danger())), BorderLayout.WEST);
        row.add(Ui.stack(3, Ui.bold("UID " + uid, 13f),
                Ui.small("No student linked · " + overview.invalidWhen())), BorderLayout.CENTER);
        JLabel register = Ui.link("Register card →", null);
        register.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { openRegisterDialog(null, uid); }
        });
        row.add(Ui.flow(16, Ui.link("Review attempt →", "Alerts & thresholds"), register), BorderLayout.EAST);
        return row;
    }

    private void actOn(Core.Row row) {
        Object[] key = (Object[]) row.key();
        int studentId = (Integer) key[0];
        String uid = (String) key[1];
        String status = (String) key[2];
        String name = String.valueOf(row.cells()[0]);
        switch (String.valueOf(row.cells()[5])) {
            case "Register" -> openRegisterDialog(studentId, null);
            case "Disable" -> confirmDisable(studentId, uid, name);
            case "Replace" -> openReplaceDialog(studentId, uid, status, name);
            default -> { }
        }
    }

    private void confirmDisable(int studentId, String uid, String name) {
        JPanel form = Ui.stack(10,
                Ui.plain("Disable this card? It will stop working at the gate."),
                Ui.kv("Student", name), Ui.kv("Card UID", uid));
        int choice = JOptionPane.showConfirmDialog(window(), form, "Disable card",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION)
            mutate(() -> Core.disableCard(studentId, uid), "Card disabled.", "Could not disable card");
    }

    private void openRegisterDialog(Integer preselect, String uid) {
        if (overview == null) { error("Could not register card", new Core.UserError("Card data is still loading. Try again in a moment.")); return; }
        if (overview.studentsWithoutCard().isEmpty()) {
            JOptionPane.showMessageDialog(window(), "Every student already has a card on file.", "Register card", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JComboBox<Core.Item> box = Ui.fixH(new JComboBox<>(), 34);
        boolean found = preselect == null;
        for (Core.Item item : overview.studentsWithoutCard()) {
            box.addItem(item);
            if (preselect != null && preselect.equals(item.id())) { box.setSelectedItem(item); found = true; }
        }
        if (!found) {
            error("Could not register card", new Core.UserError("That student already has a card on file."));
            return;
        }
        JTextField uidInput = Ui.field("Type or paste the card UID", 18);
        if (uid != null) uidInput.setText(uid);
        JPanel form = Ui.stack(10, Ui.labeled("Student", box), Ui.labeled("Card UID", uidInput),
                Ui.note("Only students without a card on file are listed.", 280));
        int choice = JOptionPane.showConfirmDialog(window(), form, "Register card",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        Core.Item chosen = (Core.Item) box.getSelectedItem();
        Integer id = chosen == null ? null : chosen.id();
        String text = uidInput.getText();
        mutate(() -> Core.registerCard(id, text), "Card registered.", "Could not register card");
    }

    private void openReplaceDialog(int studentId, String oldUid, String oldStatus, String name) {
        JComboBox<String> statusBox = Ui.combo("Lost", "Disabled");
        statusBox.setSelectedItem("LOST".equalsIgnoreCase(oldStatus) ? "Lost" : "Disabled");
        JTextField newUid = Ui.field("New card UID", 18);
        JPanel form = Ui.stack(10,
                Ui.kv("Student", name), Ui.kv("Old card", oldUid),
                Ui.labeled("Old card status", statusBox), Ui.labeled("New card UID", newUid),
                Ui.note("The old card is kept on file and the new card becomes active immediately.", 280));
        int choice = JOptionPane.showConfirmDialog(window(), form, "Replace card",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        String status = (String) statusBox.getSelectedItem();
        String text = newUid.getText();
        mutate(() -> Core.replaceCard(studentId, text, status), "Card replaced.", "Could not replace card");
    }

    private void exportList() {
        if (rows.isEmpty()) {
            JOptionPane.showMessageDialog(window(), "Nothing to export yet.", "Export list", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String[] header = {"Student", "Section", "Card UID", "Status", "Last tap"};
        Object[][] data = new Object[rows.size()][];
        for (int i = 0; i < rows.size(); i++) {
            Object[] cells = rows.get(i).cells();
            data[i] = new Object[]{cells[0], cells[1], cells[2], cells[3], cells[4]};
        }
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Export card assignments");
        fc.setFileFilter(new FileNameExtensionFilter("CSV files", "csv"));
        fc.setSelectedFile(new File("rfid-assignments.csv"));
        if (fc.showSaveDialog(window()) != JFileChooser.APPROVE_OPTION) return;
        File file = csvFile(fc.getSelectedFile());
        if (file.exists() && JOptionPane.showConfirmDialog(window(),
                "Replace the existing file\n" + file.getAbsolutePath() + "?", "Export list",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        Core.async(() -> { Core.exportCsv(file, header, data); return file; },
                done -> JOptionPane.showMessageDialog(window(), "Exported to\n" + done.getAbsolutePath(),
                        "Export list", JOptionPane.INFORMATION_MESSAGE),
                e -> error("Could not export list", e));
    }

    private static File csvFile(File f) {
        return f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".csv")
                ? f : new File(f.getParentFile(), f.getName() + ".csv");
    }

    private void mutate(Runnable write, String success, String failTitle) {
        Core.async(() -> { write.run(); return Boolean.TRUE; },
                ok -> { reload(); JOptionPane.showMessageDialog(window(), success, "RFID cards", JOptionPane.INFORMATION_MESSAGE); },
                e -> error(failTitle, e));
    }

    private void error(String title, Throwable e) {
        JOptionPane.showMessageDialog(window(), Core.describe(e), title, JOptionPane.ERROR_MESSAGE);
    }

    private Window window() { return SwingUtilities.getWindowAncestor(this); }

    private static JLabel statValue() { return Ui.label("…", Font.BOLD, 30f, Ui.p().text()); }

    private static JComponent stat(String label, JLabel value, String sub, Ui.Kind kind) {
        Ui.Card c = Ui.card(null, null, null);
        JPanel top = Ui.transparent(new BorderLayout());
        top.add(Ui.muted(label), BorderLayout.WEST);
        top.add(new JLabel(Ui.icon(kind, 16, Ui.p().muted())), BorderLayout.EAST);
        c.body.add(Ui.stack(4, top, value, Ui.small(sub)), BorderLayout.CENTER);
        return c;
    }
}