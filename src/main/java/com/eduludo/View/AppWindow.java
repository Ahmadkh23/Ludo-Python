package com.eduludo.View;

import javax.swing.JPanel;
import java.awt.Component;

/** The application window as the controllers see it: a set of screens, one shown at a time. */
public interface AppWindow {

    void addScreen(String name, JPanel panel);

    void show(String name);

    /** Makes the window visible. */
    void open();

    /** Closes the window for good. */
    void close();

    /** The component dialogs are centred on. */
    Component component();
}
