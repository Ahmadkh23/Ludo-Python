package com.eduludo.View;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

/** Opening screen for players and administrators. */
public final class StartPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private final JPanel card = new JPanel(new BorderLayout());
    private final JLabel bankInfo = Theme.label(" ", Theme.SMALL, Theme.MUTED);
    private RoundButton resume;

    public interface Actions {
        void newGame();
        /** Continues the game that was saved when it was quit. */
        void resumeGame();
        void statistics();
        void history();
        void questionManager();
        void rules();
        void exit();

        /** Opens the player profiles (SRS 3.1.1 main menu, FR-12.1). */
        default void manageProfiles() {
        }

        /** Opens the learning report. */
        default void learningReport() {
        }
    }

    public StartPanel(Actions actions) {
        super(new GridBagLayout());
        setOpaque(false);
        card.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        card.setPreferredSize(new Dimension(1040, 590));
        card.add(buildBrand(), BorderLayout.WEST);
        card.add(buildMenu(actions), BorderLayout.CENTER);
        add(card);
    }

    @Override
    public void doLayout() {
        card.setPreferredSize(new Dimension(Math.max(1, Math.min(1040, getWidth() - 48)),
                Math.max(1, Math.min(590, getHeight() - 32))));
        super.doLayout();
    }

    private static JPanel buildBrand() {
        JPanel brand = new JPanel(new BorderLayout(0, 18));
        brand.setBackground(Theme.PRIMARY_DARK);
        brand.setPreferredSize(new Dimension(363, 590));
        brand.setBorder(BorderFactory.createEmptyBorder(34, 34, 28, 34));

        JPanel title = new JPanel(new BorderLayout(0, 7));
        title.setOpaque(false);
        title.add(Theme.label("EduLudo", Theme.BRAND_TITLE, Theme.WHITE),
                BorderLayout.NORTH);
        title.add(Theme.label("Ludo with software engineering trivia",
                Theme.BODY, Theme.BRAND_SUBTEXT), BorderLayout.CENTER);
        brand.add(title, BorderLayout.NORTH);
        brand.add(new BoardIllustration(), BorderLayout.CENTER);

        JLabel team = Theme.label("Team Python", Theme.BODY_BOLD, Theme.WHITE);
        team.setForeground(Theme.ACCENT_GOLD);
        team.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BRAND_RULE),
                BorderFactory.createEmptyBorder(13, 0, 0, 0)));
        brand.add(team, BorderLayout.SOUTH);
        return brand;
    }

    private JPanel buildMenu(Actions actions) {
        JPanel menu = new JPanel();
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBackground(Theme.PANEL);
        menu.setBorder(BorderFactory.createEmptyBorder(37, 32, 29, 32));

        menu.add(Box.createVerticalGlue());
        menu.add(Theme.label("Main menu", Theme.HEADING.deriveFont(30f), Theme.TEXT));
        menu.add(Box.createVerticalStrut(6));
        menu.add(Theme.label("Local play for up to four players", Theme.BODY, Theme.MUTED));
        menu.add(Box.createVerticalStrut(26));

        RoundButton play = menuButton("Start a new game", "pawn", true, actions::newGame);
        play.setFont(Theme.SUBHEADING.deriveFont(18f));
        JPanel playRow = new JPanel(new BorderLayout());
        playRow.setOpaque(false);
        playRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        playRow.setPreferredSize(new Dimension(380, 68));
        playRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
        playRow.add(play);
        menu.add(playRow);
        menu.add(Box.createVerticalStrut(16));

        JPanel shortcuts = new JPanel(new GridLayout(4, 2, 12, 10));
        shortcuts.setOpaque(false);
        shortcuts.setAlignmentX(Component.LEFT_ALIGNMENT);
        shortcuts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 218));
        shortcuts.setPreferredSize(new Dimension(380, 218));
        resume = menuButton("Resume saved game", "resume", false, actions::resumeGame);
        resume.setEnabled(false);
        resume.setToolTipText("No saved game. Quit a game with \"Save and quit\" to continue it later.");
        shortcuts.add(resume);
        shortcuts.add(menuButton("Statistics", "stats", false, actions::statistics));
        shortcuts.add(menuButton("Game history", "history", false, actions::history));
        shortcuts.add(menuButton("How to play", "rules", false, actions::rules));
        shortcuts.add(menuButton("Learning report", "stats", false, actions::learningReport));
        shortcuts.add(menuButton("Player profiles", "pawn", false, actions::manageProfiles));
        shortcuts.add(menuButton("Question manager", "admin", false, actions::questionManager));

        RoundButton exit = menuButton("Exit", "exit", false, actions::exit);
        exit.setBase(Theme.EXIT_BUTTON);
        shortcuts.add(exit);
        menu.add(shortcuts);

        menu.add(Box.createVerticalGlue());
        bankInfo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.MENU_RULE),
                BorderFactory.createEmptyBorder(13, 0, 0, 0)));
        JPanel footer = new JPanel(new BorderLayout(Theme.SPACE_8, 0));
        footer.setOpaque(false);
        footer.setAlignmentX(Component.LEFT_ALIGNMENT);
        footer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        bankInfo.setBorder(BorderFactory.createEmptyBorder());
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.MENU_RULE),
                BorderFactory.createEmptyBorder(13, 0, 0, 0)));
        footer.add(bankInfo, BorderLayout.CENTER);
        JPanel switches = new JPanel(new BorderLayout(Theme.SPACE_8, 0));
        switches.setOpaque(false);
        switches.add(new SoundToggle(), BorderLayout.WEST);
        switches.add(ThemeToggle.forFooter(), BorderLayout.CENTER);
        footer.add(switches, BorderLayout.EAST);
        menu.add(footer);
        return menu;
    }

    private static RoundButton menuButton(String label, String icon, boolean primary, Runnable action) {
        Color foreground = primary ? Theme.WHITE : Theme.TEXT;
        RoundButton button = new RoundButton(label, primary ? Theme.PRIMARY : Theme.SECONDARY_BUTTON, foreground);
        button.setThemeIcon(icon, 21);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.addActionListener(event -> action.run());
        return button;
    }

    /** Enables "Resume saved game" when a saved game exists; {@code description} says which game it is. */
    public void setSavedGame(boolean available, String description) {
        resume.setEnabled(available);
        resume.setToolTipText(available ? "Continue: " + description
                : "No saved game. Quit a game with \"Save and quit\" to continue it later.");
    }

    public void setBankInfo(String text) {
        bankInfo.setText(text);
        revalidate();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Theme.paintTabletop(g, this);
        g.dispose();
    }

    private static final class BoardIllustration extends JPanel {
        private static final long serialVersionUID = 1L;
        private static Color[] homeColors() { return new Color[] {
                Theme.ILLUSTRATION_RED, Theme.ILLUSTRATION_GREEN, Theme.ILLUSTRATION_BLUE, Theme.ACCENT_GOLD
        }; }

        private BoardIllustration() {
            setOpaque(false);
            getAccessibleContext().setAccessibleName("Team Python mascot curled around a four-color Ludo board");
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double scale = Math.min(getWidth(), getHeight()) / 270.0;
            g.translate(getWidth() / 2.0, getHeight() / 2.0);
            g.scale(scale, scale);

            g.setColor(Theme.BRAND_DISC);
            g.fillOval(-135, -135, 270, 270);
            g.setColor(Theme.BRAND_DISC_LINE);
            g.drawOval(-124, -124, 248, 248);
            Graphics2D board = (Graphics2D) g.create();
            board.translate(-14, -11);
            board.scale(0.83, 0.83);
            paintBoard(board);
            board.dispose();
            paintPython(g);
            g.dispose();
        }

        private static void paintBoard(Graphics2D g) {
            g.rotate(-Math.PI / 18);
            g.setColor(Theme.ILLUSTRATION_SHADOW);
            g.fillRoundRect(-92, -87, 184, 184, 25, 25);
            g.setColor(Theme.ILLUSTRATION_BOARD);
            g.fillRoundRect(-92, -92, 184, 184, 25, 25);

            for (Color color : homeColors()) {
                paintQuarter(g, color);
                g.rotate(Math.PI / 2);
            }
            g.setColor(Theme.PRIMARY_DARK);
            g.fillRoundRect(-16, -16, 32, 32, 9, 9);
            g.setColor(Theme.WHITE);
            g.fillOval(-3, -3, 6, 6);
        }

        private static void paintPython(Graphics2D g) {
            Color outline = Theme.ILLUSTRATION_GREEN_SHADOW;
            Color scales = Theme.ILLUSTRATION_GREEN_LIGHT;
            Color markings = Theme.ILLUSTRATION_GREEN_DARK;
            Path2D coil = new Path2D.Double();
            coil.moveTo(-103, 77);
            coil.curveTo(-81, 127, 2, 131, 59, 108);
            coil.curveTo(113, 86, 137, 35, 114, 9);
            coil.curveTo(100, -7, 80, 4, 77, 21);

            g.setStroke(new BasicStroke(29, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(outline);
            g.draw(coil);
            g.setStroke(new BasicStroke(22, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(scales);
            g.draw(coil);

            g.setColor(markings);
            for (int[] spot : new int[][] {{-92, 94}, {-70, 109}, {-42, 118},
                    {-11, 121}, {21, 118}, {50, 110}, {76, 96}, {98, 76},
                    {113, 51}, {117, 24}, {100, 8}}) {
                g.fillOval(spot[0] - 5, spot[1] - 5, 10, 10);
            }

            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.ILLUSTRATION_PINK);
            g.drawLine(77, 35, 71, 49);
            g.drawLine(71, 49, 65, 51);
            g.drawLine(71, 49, 73, 55);

            g.setColor(outline);
            g.fillRoundRect(49, 11, 56, 37, 31, 31);
            g.setColor(scales);
            g.fillRoundRect(52, 13, 50, 32, 27, 27);
            g.setColor(Theme.ILLUSTRATION_GREEN_BELLY);
            g.fillRoundRect(58, 29, 38, 14, 13, 13);
            g.setColor(Theme.WHITE);
            g.fillOval(58, 17, 15, 15);
            g.fillOval(82, 17, 15, 15);
            g.setColor(outline);
            g.fillOval(65, 21, 6, 8);
            g.fillOval(87, 21, 6, 8);
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawArc(71, 30, 13, 8, 195, 150);
        }

        private static void paintQuarter(Graphics2D g, Color color) {
            g.setColor(color);
            g.fillRoundRect(-82, -82, 64, 64, 15, 15);
            g.setColor(Theme.mix(color, Theme.PRIMARY_DARK, 0.73));
            for (int y = -66; y <= -44; y += 22) {
                for (int x = -66; x <= -44; x += 22) {
                    g.fillOval(x, y, 10, 10);
                }
            }
            for (int y = -82; y <= -34; y += 16) {
                g.setColor(Theme.ILLUSTRATION_TILE);
                g.fillRoundRect(-15, y, 14, 14, 4, 4);
                g.setColor(color);
                g.fillRoundRect(1, y, 14, 14, 4, 4);
            }
        }
    }
}
