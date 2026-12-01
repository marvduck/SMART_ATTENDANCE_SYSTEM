package com.ui;

import com.Core;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

public class AlertsPanel extends Ui.Page {

    private static final String[] COLS = {"Type", "Details", "Time", "Status", "Action"};

    private final JComboBox<String> typeFilter = Ui.combo("All types", "Invalid card", "Out of bounds", "Absence limit");
    private final JCheckBox unreadOnly = new JCheckBox("Unread only");
    private final Ui.DataTable table = new Ui.DataTable(COLS, new Object[0][]).pills(0, 3).links(4).widths(110, 300, 80, 80, 80);
    private final JLabel countLabel = Ui.small("Loading…");
    private final JLabel openVal = statValue();
    private final JLabel invalidVal = statValue();
    private final JLabel boundsVal = statValue();
    private final JLabel nearVal = statValue();
    private final JTextField thresholdField = Ui.field("10", 8);
    private final JTextField offsetField = Ui.field("2", 8);

    private List<Core.Row> rows = new ArrayList<>();
    private int seq;

    public AlertsPanel() {
        unreadOnly.setOpaque(false);
        unreadOnly.setFont(Ui.font(Font.PLAIN, 12.5f));
        unreadOnly.setForeground(Ui.p().text());
        unreadOnly.setFocusPainted(false);
        typeFilter.addActionListener(e -> reload());
        unreadOnly.addActionListener(e -> reload());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int vr = table.rowAtPoint(e.getPoint());
                int vc = table.columnAtPoint(e.getPoint());
                if (vr < 0 || vc != 4) return;
                actOn(rows.get(table.convertRowIndexToModel(vr)));
            }
        });

        block(Ui.header("Workspace / Alerts & thresholds", "Alerts & thresholds", "Review exceptions and set the school absence limit."), 0);
        block(Ui.equal(16,
                stat("Open alerts", openVal, "Unread right now", Ui.Kind.WARN),
                stat("Invalid cards", invalidVal, "Unread invalid-card alerts", Ui.Kind.CARD),
                stat("Out of bounds", boundsVal, "Unread schedule exceptions", Ui.Kind.CLOCK),
                stat("Near the limit", nearVal, "Unread absence warnings", Ui.Kind.PEOPLE)), 18);
        block(Ui.cols(16, new double[]{2, 1}, alertsCard(), settingsCard()), 16);
        finish();
        reload();
    }

    private JComponent alertsCard() {
        JButton markAll = Ui.outline("Mark all read");
        markAll.addActionListener(e ->
                mutate(Core::markAllAlertsRead, "All alerts marked read.", "Could not mark alerts read"));
        Ui.Card c = Ui.card("Alerts", "Newest first. Mark an alert read once it is handled.", markAll);
        JLabel clear = Ui.link("Clear read alerts", null);
        clear.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { confirmClearRead(); }
        });
        JPanel footer = Ui.transparent(new BorderLayout());
        footer.setBorder(new javax.swing.border.EmptyBorder(10, 0, 0, 0));
        footer.add(countLabel, BorderLayout.WEST);
        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(clear);
        footer.add(right, BorderLayout.EAST);
        c.body.add(Ui.stack(12, Ui.filters(typeFilter, unreadOnly),
                Ui.tableView(table), footer), BorderLayout.CENTER);
        return c;
    }

    private JComponent settingsCard() {
        Ui.Card c = Ui.card("Absence limit settings", "Applies to every section.", null);
        JButton save = Ui.primary("Save settings");
        save.addActionListener(e -> mutate(
                () -> Core.saveLimits(thresholdField.getText(), offsetField.getText()),
                "Absence limits saved.", "Could not save limits"));
        c.body.add(Ui.stack(12,
                Ui.labeled("Absence threshold (days)", thresholdField),
                Ui.small("Unexcused absences allowed before the drop flag."),
                Ui.labeled("Warning offset (days)", offsetField),
                Ui.small("Students are flagged this many days before the threshold."),
                Ui.note("Teachers see these limits on their Threshold watch screen.", 250),
                save), BorderLayout.NORTH);
        return c;
    }

    private void reload() {
        final int my = ++seq;
        String type = (String) typeFilter.getSelectedItem();
        boolean unread = unreadOnly.isSelected();
        Core.async(() -> new Object[]{Core.alertsOverview(), Core.alertRows(type, unread)},
                res -> { if (my == seq) apply(res); },
                e -> { if (my == seq) { countLabel.setText("Could not load alerts"); error("Could not load alerts", e); } });
    }

    @SuppressWarnings("unchecked")
    private void apply(Object[] res) {
        Core.AlertsOverview ov = (Core.AlertsOverview) res[0];
        rows = (List<Core.Row>) res[1];
        openVal.setText(String.valueOf(ov.open()));
        invalidVal.setText(String.valueOf(ov.invalid()));
        boundsVal.setText(String.valueOf(ov.outOfBounds()));
        nearVal.setText(String.valueOf(ov.near()));
        thresholdField.setText(String.valueOf(ov.threshold()));
        offsetField.setText(String.valueOf(ov.offset()));
        ((DefaultTableModel) table.getModel()).setDataVector(Core.cells(rows), COLS);
        countLabel.setText(rows.size() + (rows.size() == 1 ? " alert shown" : " alerts shown")
                + " · " + ov.open() + " unread overall");
    }

    private void actOn(Core.Row row) {
        Object[] key = (Object[]) row.key();
        int id = (Integer) key[0];
        String action = String.valueOf(row.cells()[4]);
        if ("Mark read".equals(action)) {
            Core.async(() -> { Core.markAlertRead(id); return Boolean.TRUE; },
                    ok -> reload(), e -> error("Could not mark alert read", e));
        } else if ("Delete".equals(action)) {
            JPanel form = Ui.stack(10, Ui.plain("Delete this alert? This cannot be undone."),
                    Ui.wrap(String.valueOf(row.cells()[1]), 300, Ui.p().muted(), 12f));
            int choice = JOptionPane.showConfirmDialog(window(), form, "Delete alert",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice == JOptionPane.YES_OPTION)
                mutate(() -> Core.deleteAlert(id), null, "Could not delete alert");
        }
    }

    private void confirmClearRead() {
        int choice = JOptionPane.showConfirmDialog(window(),
                Ui.stack(8, Ui.plain("Delete every alert that is already read?"),
                        Ui.small("Unread alerts are kept. This cannot be undone.")),
                "Clear read alerts", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION)
            mutate(Core::clearReadAlerts, "Read alerts cleared.", "Could not clear read alerts");
    }

    private void mutate(Runnable write, String success, String failTitle) {
        Core.async(() -> { write.run(); return Boolean.TRUE; },
                ok -> {
                    reload();
                    if (success != null)
                        JOptionPane.showMessageDialog(window(), success, "Alerts & thresholds", JOptionPane.INFORMATION_MESSAGE);
                },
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