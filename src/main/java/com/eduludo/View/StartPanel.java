package com.eduludo.View;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Opening screen for players and administrators: the Team Python mascot behind the name of the game, with every
 * button of the main menu below it. When the game opens, the mascot first comes in; a click or a key skips that.
 */
public final class StartPanel extends PythonScene {

    private static final long serialVersionUID = 1L;
    private static final int GAP = Theme.SPACE_8;
    private static final int MARGIN = Theme.SPACE_24;

    private final JLabel bankInfo = Theme.label(" ", Theme.SMALL, Theme.TEXT);
    private final Menu menu = new Menu();
    private final JLabel team = Theme.label("Team Python presents", Theme.HEADING, Theme.SUCCESS);
    private final JLabel subtitle = Theme.label("Ludo with software engineering trivia", Theme.BODY, Theme.TEXT);
    private final JLabel skip = Theme.label("Click or press any key to skip", Theme.BODY, Theme.TEXT);
    private final SoundToggle sound = new SoundToggle();
    private final ThemeToggle theme = new ThemeToggle();
    private final transient KeyEventDispatcher skipKey = this::skipWithKey;
    private RoundButton play;
    private RoundButton resume;
    private boolean introSeen;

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
        setLayout(null);
        getAccessibleContext().setAccessibleName("EduLudo start page with the Team Python mascot");
        buildMenu(actions);
        skip.setHorizontalAlignment(SwingConstants.CENTER);
        skip.setVisible(false);
        for (Component c : List.of(team, subtitle, sound, theme, skip, menu)) {
            add(c);
        }
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skipIntro();
            }
        });
    }

    private void buildMenu(Actions actions) {
        play = menuButton("Start a new game", "pawn", actions::newGame);
        play.setFont(Theme.SUBHEADING.deriveFont(18f));
        play.setBase(Theme.ACCENT_GOLD);
        play.setTextColor(Theme.TEXT_ON_LIGHT);
        play.setThemeIcon("pawn", 21);
        resume = menuButton("Resume saved game", "resume", actions::resumeGame);
        resume.setFont(Theme.SUBHEADING);
        resume.setEnabled(false);
        resume.setToolTipText("No saved game. Quit a game with \"Save and quit\" to continue it later.");
        menu.main.addAll(List.of(play, resume));
        menu.more.addAll(List.of(
                menuButton("Statistics", "stats", actions::statistics),
                menuButton("Game history", "history", actions::history),
                menuButton("How to play", "rules", actions::rules),
                menuButton("Learning report", "stats", actions::learningReport),
                menuButton("Player profiles", "pawn", actions::manageProfiles),
                menuButton("Question manager", "admin", actions::questionManager),
                menuButton("Exit", "exit", actions::exit)));
        menu.main.forEach(menu::add);
        menu.more.forEach(menu::add);
        bankInfo.setHorizontalAlignment(SwingConstants.CENTER);
        menu.add(bankInfo);
    }

    private static RoundButton menuButton(String label, String icon, Runnable action) {
        RoundButton button = new RoundButton(label, Theme.PANEL, Theme.TEXT);
        button.setThemeIcon(icon, 18);
        button.addActionListener(event -> action.run());
        return button;
    }

    // ------------------------------------------------------------------ the mascot comes in first

    @Override
    public void addNotify() {
        super.addNotify();
        if (!introSeen) {
            introSeen = true;
            menu.setVisible(false);
            skip.setVisible(true);
            KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(skipKey);
        }
    }

    private boolean skipWithKey(KeyEvent e) {
        boolean plain = (e.getModifiersEx() & (KeyEvent.CTRL_DOWN_MASK | KeyEvent.ALT_DOWN_MASK | KeyEvent.META_DOWN_MASK)) == 0
                && e.getKeyCode() != KeyEvent.VK_CONTROL && e.getKeyCode() != KeyEvent.VK_ALT;
        if (e.getID() != KeyEvent.KEY_PRESSED || !plain || !isShowing() || !isIntro()) {
            return false; // Ctrl+D and Ctrl+M keep working
        }
        skipIntro();
        return true;
    }

    @Override
    void introEnded() {
        if (menu.isVisible()) {
            return;
        }
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(skipKey);
        skip.setVisible(false);
        menu.alpha = 0;
        menu.setVisible(true);
        play.requestFocusInWindow(); // so that Enter starts a new game
        Timer fade = new Timer(30, null);
        fade.addActionListener(e -> {
            menu.alpha = Math.min(1f, menu.alpha + 0.08f);
            menu.repaint();
            if (menu.alpha >= 1f) {
                fade.stop();
            }
        });
        fade.start();
    }

    @Override
    public void removeNotify() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(skipKey);
        super.removeNotify();
    }

    // ------------------------------------------------------------------ layout

    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        int menuHeight = menu.arrange(w - 2 * MARGIN, false);
        setReservedBelow(menuHeight + Theme.SPACE_16);
        menu.setBounds(MARGIN, h - menuHeight - Theme.SPACE_8, Math.max(1, w - 2 * MARGIN), menuHeight);
        skip.setBounds(MARGIN, h - 52, Math.max(1, w - 2 * MARGIN), 24);
        Dimension t = theme.getPreferredSize();
        theme.setBounds(w - MARGIN - t.width, Theme.SPACE_16, t.width, t.height);
        sound.setBounds(theme.getX() - GAP - t.height, Theme.SPACE_16, t.height, t.height);
        team.setBounds(MARGIN, Theme.SPACE_16, team.getPreferredSize().width, team.getPreferredSize().height);
        subtitle.setBounds(MARGIN, team.getY() + team.getHeight() + 2, subtitle.getPreferredSize().width,
                subtitle.getPreferredSize().height);
    }

    /** The two large buttons, the other buttons in as many rows as they need, and the line about the question bank. */
    private final class Menu extends JPanel {
        private static final long serialVersionUID = 1L;
        private final transient List<RoundButton> main = new ArrayList<>();
        private final transient List<RoundButton> more = new ArrayList<>();
        private float alpha = 1f;

        private Menu() {
            super(null);
            setOpaque(false);
        }

        @Override
        public void doLayout() {
            arrange(getWidth(), true);
        }

        /** Places the buttons (or only measures them) and returns the height they need. */
        private int arrange(int width, boolean place) {
            int y = row(main, width, 0, 54, place) + GAP;
            int total = more.stream().mapToInt(b -> b.getPreferredSize().width + GAP).sum() - GAP;
            if (total <= width) {
                y = row(more, width, y, 44, place);
            } else {
                y = row(more.subList(0, 4), width, y, 42, place) + GAP;
                y = row(more.subList(4, more.size()), width, y, 42, place);
            }
            if (place) {
                bankInfo.setBounds(0, y + 4, width, 18);
            }
            return y + 22;
        }

        private int row(List<RoundButton> buttons, int width, int y, int height, boolean place) {
            if (place) {
                int total = buttons.stream().mapToInt(b -> b.getPreferredSize().width + GAP).sum() - GAP;
                int x = Math.max(0, (width - total) / 2);
                for (RoundButton b : buttons) {
                    b.setBounds(x, y, b.getPreferredSize().width, height);
                    x += b.getWidth() + GAP;
                }
            }
            return y + height;
        }

        @Override
        public void paint(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            if (alpha < 1f) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            }
            super.paint(g);
            g.dispose();
        }
    }

    // ------------------------------------------------------------------ what the menu shows

    /** Enables "Resume saved game" when a saved game exists; {@code description} says which game it is. */
    public void setSavedGame(boolean available, String description) {
        resume.setEnabled(available);
        resume.setToolTipText(available ? "Continue: " + description
                : "No saved game. Quit a game with \"Save and quit\" to continue it later.");
    }

    public void setBankInfo(String text) {
        bankInfo.setText(text);
    }
}
