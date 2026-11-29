package com.eduludo.View;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import javax.swing.SwingUtilities;

/** Asks for the current admin password and the new one (twice). */
public final class ChangePasswordDialog {

    private ChangePasswordDialog() {
    }

    /** Returns {current, new, repeat}, or null if cancelled. The caller must clear the arrays after use. */
    public static char[][] ask(Component parent) {
        JPasswordField current = new JPasswordField(20);
        JPasswordField fresh = new JPasswordField(20);
        JPasswordField repeat = new JPasswordField(20);
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        p.setOpaque(false);
        p.add(Theme.label("Current password", Theme.SMALL, Theme.MUTED));
        p.add(current);
        p.add(Theme.label("New password (8+ characters, letters and digits)", Theme.SMALL, Theme.MUTED));
        p.add(fresh);
        p.add(Theme.label("Repeat new password", Theme.SMALL, Theme.MUTED));
        p.add(repeat);
        for (JPasswordField field : new JPasswordField[] {current, fresh, repeat}) {
            field.setBackground(Theme.PANEL);
            field.setForeground(Theme.TEXT);
            field.setCaretColor(Theme.PRIMARY);
            field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER),
                    BorderFactory.createEmptyBorder(4, 6, 4, 6)));
        }
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "Change admin password", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 14));
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        root.add(p, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        char[][][] result = {null};
        RoundButton cancel = RoundButton.secondary("Cancel");
        RoundButton save = RoundButton.primary("Save");
        cancel.addActionListener(e -> dialog.dispose());
        save.addActionListener(e -> {
            result[0] = new char[][] {current.getPassword(), fresh.getPassword(), repeat.getPassword()};
            dialog.dispose();
        });
        buttons.add(cancel);
        buttons.add(save);
        root.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(460, 340);
        dialog.setLocationRelativeTo(owner);
        dialog.getRootPane().setDefaultButton(save);
        Theme.showDimmed(owner, dialog);
        return result[0];
    }
}

