package com.eduludo.View;

import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Profile;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.List;

/**
 * Player profiles (SRS FR-12.1): create a profile with a unique name and a preferred colour, change its colour,
 * delete it after confirmation. A profile's colour is chosen automatically when its name is typed in the setup.
 */
public final class ProfilesPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    /** What the panel asks the controller to do; each change returns null or a message for the user. */
    public interface Actions {
        List<Profile> profiles();

        String create(String name, PlayerColor colour);

        String changeColour(String name, PlayerColor colour);

        /** Asks for confirmation first; returns null when deleted or cancelled. */
        String delete(String name);
    }

    private final transient Actions actions;
    private final DefaultListModel<String> rows = new DefaultListModel<>();
    private final JList<String> list = new JList<>(rows);
    private final JTextField name = new JTextField(14);
    private final JComboBox<PlayerColor> colour = new JComboBox<>(PlayerColor.values());
    private final JLabel status = Theme.label(" ", Theme.BODY_BOLD, Theme.DANGER);
    private transient List<Profile> shown = List.of();

    public ProfilesPanel(Actions actions) {
        super(new BorderLayout(0, 12));
        this.actions = actions;
        setOpaque(false);
        list.setName("profiles");
        name.setName("profileName");
        colour.setName("profileColour");
        list.setFont(Theme.BODY);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.addListSelectionListener(e -> {
            int i = list.getSelectedIndex();
            if (i >= 0 && i < shown.size()) {
                name.setText(shown.get(i).name());
                colour.setSelectedItem(shown.get(i).colour());
            }
        });
        add(Theme.label("Player profiles (optional: guest names also work)", Theme.BODY_BOLD, Theme.TEXT),
                BorderLayout.NORTH);
        add(new JScrollPane(list), BorderLayout.CENTER);

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        form.setOpaque(false);
        form.add(Theme.label("Name", Theme.BODY, Theme.TEXT));
        form.add(name);
        form.add(Theme.label("Preferred colour", Theme.BODY, Theme.TEXT));
        form.add(colour);
        RoundButton create = RoundButton.primary("Create");
        RoundButton change = RoundButton.secondary("Change colour");
        RoundButton delete = RoundButton.danger("Delete");
        create.addActionListener(e -> show(actions.create(name.getText(), (PlayerColor) colour.getSelectedItem())));
        change.addActionListener(e -> show(actions.changeColour(name.getText(), (PlayerColor) colour.getSelectedItem())));
        delete.addActionListener(e -> show(actions.delete(name.getText())));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(create);
        buttons.add(change);
        buttons.add(delete);
        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        south.add(form, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.CENTER);
        south.add(status, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);
        reload();
    }

    private void show(String problem) {
        status.setText(problem == null ? " " : problem);
        reload();
    }

    /** Reads the profiles again from the controller. */
    public void reload() {
        shown = actions.profiles();
        rows.clear();
        for (Profile p : shown) {
            rows.addElement(p.name() + "  -  " + p.colour().displayName());
        }
    }

    /** The message under the form (" " when the last action worked). */
    public String status() {
        return status.getText();
    }

    /** Opens the profiles in a dialog over the parent window. */
    public static void showDialog(Component parent, Actions actions) {
        Window owner = Theme.windowOf(parent);
        JDialog dialog = new JDialog(owner, "Player profiles", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));
        root.add(new ProfilesPanel(actions), BorderLayout.CENTER);
        RoundButton close = RoundButton.secondary("Close");
        close.addActionListener(e -> dialog.dispose());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bottom.setOpaque(false);
        bottom.add(close);
        root.add(bottom, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(680, 440);
        dialog.setLocationRelativeTo(owner);
        Theme.showDimmed(owner, dialog);
    }
}
