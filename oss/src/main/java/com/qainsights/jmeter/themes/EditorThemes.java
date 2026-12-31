package com.qainsights.jmeter.themes;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.HierarchyEvent;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.io.InputStream;

/**
 * Gives code editors a syntax theme that matches the active Studio theme. JMeter only does this for
 * its own Darklaf themes, and applies its light syntax colors to every other look and feel.
 */
final class EditorThemes {
    private static final Logger logger = LoggerFactory.getLogger(EditorThemes.class);
    private static boolean dark;
    private static boolean installed;
    private static boolean applying;
    private static LookAndFeel studioLook;

    // Editors are created when an element is first opened, long after the theme is applied.
    private static final AWTEventListener SHOWN = event -> {
        if (event instanceof HierarchyEvent change && event.getSource() instanceof RSyntaxTextArea editor
                && (change.getChangeFlags() & (HierarchyEvent.PARENT_CHANGED | HierarchyEvent.SHOWING_CHANGED)) != 0) {
            // This runs before the editor's own listener, which queues JMeter's syntax theme. Queue behind it.
            SwingUtilities.invokeLater(() -> later(editor));
        }
    };

    // JMeter also restores its own syntax theme when it refreshes an open form, for example before Save? opens.
    private static final PropertyChangeListener REPLACED = event -> {
        if (!applying) {
            later((RSyntaxTextArea) event.getSource());
        }
    };

    private EditorThemes() {
    }

    static void install(boolean darkTheme) {
        dark = darkTheme;
        studioLook = UIManager.getLookAndFeel();
        if (!installed) {
            Toolkit.getDefaultToolkit().addAWTEventListener(SHOWN, AWTEvent.HIERARCHY_EVENT_MASK);
            installed = true;
        }
    }

    static void uninstall() {
        Toolkit.getDefaultToolkit().removeAWTEventListener(SHOWN);
        installed = false;
    }

    static void refresh() {
        if (!installed) {
            return;
        }
        for (Window window : Window.getWindows()) {
            visit(window);
        }
    }

    private static void visit(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof RSyntaxTextArea editor) {
                later(editor);
            } else if (child instanceof Container nested) {
                visit(nested);
            }
        }
    }

    static void later(RSyntaxTextArea editor) {
        SwingUtilities.invokeLater(() -> {
            // JMeter's own menu and Feather Wand can replace the look and feel without telling Studio.
            if (installed && UIManager.getLookAndFeel() == studioLook) {
                apply(editor, dark);
            }
        });
    }

    static void apply(RSyntaxTextArea editor, boolean dark) {
        String file = "/org/fife/ui/rsyntaxtextarea/themes/" + (dark ? "dark" : "default") + ".xml";
        try (InputStream stream = Theme.class.getResourceAsStream(file)) {
            if (stream == null) {
                return;
            }
            Theme theme = Theme.load(stream, editor.getFont());
            Color background = UIManager.getColor("TextArea.background");
            Color foreground = UIManager.getColor("TextArea.foreground");
            theme.bgColor = background;
            theme.caretColor = foreground;
            theme.currentLineHighlight = UIManager.getColor("Panel.background");
            theme.gutterBackgroundColor = background;
            theme.gutterBorderColor = UIManager.getColor("Component.borderColor");
            theme.lineNumberColor = UIManager.getColor("Label.disabledForeground");
            for (Style token : theme.scheme.getStyles()) {
                if (token != null && token.foreground != null) {
                    token.foreground = ReadableColors.text(token.foreground,
                            token.background != null ? token.background : background);
                }
            }
            theme.selectionBG = ReadableColors.selection(
                    UIManager.getColor("TextArea.selectionBackground"), foreground, background);
            theme.useSelectionFG = true;
            theme.selectionFG = ReadableColors.text(
                    UIManager.getColor("TextArea.selectionForeground"), theme.selectionBG);
            // Theme.apply changes token fonts in place. Keep JMeter's shared scheme untouched.
            applying = true;
            editor.setSyntaxScheme((SyntaxScheme) editor.getSyntaxScheme().clone());
            theme.apply(editor);
            editor.setForeground(foreground);
            editor.removePropertyChangeListener(RSyntaxTextArea.SYNTAX_SCHEME_PROPERTY, REPLACED);
            editor.addPropertyChangeListener(RSyntaxTextArea.SYNTAX_SCHEME_PROPERTY, REPLACED);
        } catch (IOException failure) {
            logger.warn("Could not load the editor theme", failure);
        } finally {
            applying = false;
        }
    }
}
