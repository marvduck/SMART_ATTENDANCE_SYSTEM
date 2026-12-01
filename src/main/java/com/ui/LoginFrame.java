package com.ui;

import com.Core;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.ThreadLocalRandom;

public class LoginFrame extends JFrame {

    private static final String[] BACKGROUNDS = {
            "/img/IMG_f1a0216c-feb8-4cc4-8251-7af482c734b3.jpg",
            "/img/IMG_4d6fdd39-146c-4b22-bf5c-eb124f1c7a04.jpg"
    };
    private static final Image LOGO = loadImage("/img/deihs-logo.png");

    private final Image background = loadImage(BACKGROUNDS[
            ThreadLocalRandom.current().nextInt(BACKGROUNDS.length)]);
    private final JTextField username = Ui.field("Username", 18);
    private final JPasswordField password = Ui.password("Password");

    public LoginFrame() {
        setTitle("DEIHS / Smart Attendance");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(760, 600));
        setExtendedState(MAXIMIZED_BOTH);
        setIconImage(LOGO);
        build();
    }

    private void build() {
        AttendanceTheme.Palette p = Ui.p();
        BackgroundPanel root = new BackgroundPanel(background);
        root.setLayout(new GridBagLayout());

        Ui.Round card = new Ui.Round(new BorderLayout(), p.surface(), p.border(), 16);
        card.setBorder(new javax.swing.border.EmptyBorder(32, 36, 28, 36));

        JLabel title = Ui.label("Welcome back", Font.BOLD, 22f, p.text());
        title.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel sub = Ui.muted("Sign in to your Smart Attendance workspace.");
        sub.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel brand = Ui.label("DEIHS", Font.BOLD, 13f, p.muted());
        brand.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel logo = Ui.transparent(new FlowLayout(FlowLayout.CENTER, 0, 0));
        Image logoImage = LOGO.getScaledInstance(76, 76, Image.SCALE_SMOOTH);
        logo.add(new JLabel(new ImageIcon(logoImage)));

        JLabel error = Ui.label("", Font.PLAIN, 12f, p.danger());
        error.setHorizontalAlignment(SwingConstants.CENTER);

        JButton signIn = Ui.primary("Sign in");
        signIn.addActionListener(e -> signIn(signIn, error));
        JButton preview = Ui.outline("Preview pages without signing in");
        preview.addActionListener(e -> openPreview());

        JLabel status = Ui.label("Checking database…", Font.PLAIN, 11f, p.muted());
        status.setIcon(Ui.dot(p.muted()));
        status.setIconTextGap(6);
        status.setHorizontalAlignment(SwingConstants.CENTER);

        card.add(Ui.stack(12, logo, brand, title, sub, Ui.gap(4),
                Ui.labeled("Username", username),
                Ui.labeled("Password", password),
                error,
                Ui.gap(2), signIn, Ui.gap(2), preview, Ui.gap(2), Ui.sep(), status));
        card.setPreferredSize(new Dimension(420, card.getPreferredSize().height));
        root.add(card);

        setContentPane(root);
        getRootPane().setDefaultButton(signIn);
        revalidate();
        repaint();
        checkDatabase(status, p);
    }

    private void checkDatabase(JLabel status, AttendanceTheme.Palette p) {
        Core.async(Core::dbOnline, online -> {
            status.setText(online ? "SQL connected" : "SQL offline");
            status.setForeground(online ? p.accent() : p.danger());
            status.setIcon(Ui.dot(online ? p.accent() : p.danger()));
        }, e -> {
            status.setText("SQL offline");
            status.setForeground(p.danger());
            status.setIcon(Ui.dot(p.danger()));
        });
    }

    private static Image loadImage(String path) {
        return new ImageIcon(LoginFrame.class.getResource(path)).getImage();
    }

    private static final class BackgroundPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final Image image;

        private BackgroundPanel(Image image) {
            this.image = image;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            int width = getWidth();
            int height = getHeight();
            double scale = Math.max(
                    (double) width / image.getWidth(this),
                    (double) height / image.getHeight(this));
            int scaledWidth = (int) Math.ceil(image.getWidth(this) * scale);
            int scaledHeight = (int) Math.ceil(image.getHeight(this) * scale);

            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.drawImage(image, (width - scaledWidth) / 2, (height - scaledHeight) / 2,
                    scaledWidth, scaledHeight, this);
            g2.setColor(new Color(5, 17, 14, 155));
            g2.fillRect(0, 0, width, height);
            g2.dispose();
        }
    }

    private void openPreview() {
        Object[] options = {"Admin", "Teacher", "Student"};
        int choice = JOptionPane.showOptionDialog(this,
                "Choose a workspace to preview.\nNo password or database connection is used.",
                "Preview pages", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, options, options[0]);
        if (choice < 0) return;
        AppShell.Role role = switch (choice) {
            case 0 -> AppShell.Role.ADMIN;
            case 1 -> AppShell.Role.TEACHER;
            default -> AppShell.Role.STUDENT;
        };
        AppShell shell = new AppShell(role, "Preview user", "Sample data · read only", true);
        dispose();
        shell.setVisible(true);
    }

    private void signIn(JButton button, JLabel error) {
        error.setText("");
        button.setEnabled(false);
        button.setText("Signing in…");
        Core.async(() -> Core.login(username.getText(), new String(password.getPassword())),
                session -> {
                    AppShell shell = new AppShell(AppShell.Role.valueOf(session.role().name()),
                            session.name(), session.subtitle());
                    dispose();
                    shell.setVisible(true);
                },
                e -> {
                    button.setEnabled(true);
                    button.setText("Sign in");
                    error.setText(centeredHtml(Core.describe(e)));
                    password.selectAll();
                    password.requestFocusInWindow();
                });
    }

    private static String centeredHtml(String text) {
        String safe = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<html><div style='width:340px; text-align:center;'>" + safe + "</div></html>";
    }

    public static void main(String[] args) {
        Core.main(args);
    }
}
