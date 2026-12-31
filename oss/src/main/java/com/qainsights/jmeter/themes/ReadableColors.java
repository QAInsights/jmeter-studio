package com.qainsights.jmeter.themes;

import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.UIDefaults;
import javax.swing.plaf.ColorUIResource;
import java.awt.Color;

/** Lifts theme text that is too faint to read against its own background. */
final class ReadableColors {
    private static final double TEXT = 4.5;
    private static final double DISABLED = 3;

    private ReadableColors() {
    }

    static void install(UIDefaults ui) {
        Color panel = ui.getColor("Panel.background");
        for (String prefix : new String[]{"Label", "Tree", "Table", "TableHeader", "List", "MenuBar", "Menu", "MenuItem",
                "Button", "ToggleButton", "CheckBox", "RadioButton", "ComboBox", "TextField", "TextArea", "TextPane",
                "EditorPane", "TabbedPane", "ToolTip"}) {
            Color background = ui.getColor(prefix + ".background");
            if (background == null) {
                background = panel;
            }
            lift(ui, prefix + ".foreground", background, TEXT);
            lift(ui, prefix + ".disabledForeground", background, DISABLED);
            lift(ui, prefix + ".disabledText", background, DISABLED);
            lift(ui, prefix + ".inactiveForeground", background, DISABLED);
            lift(ui, prefix + ".selectionForeground", ui.getColor(prefix + ".selectionBackground"), TEXT);
        }
        for (String prefix : new String[]{"Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
            // The open menu shows through its items, so shortcuts are painted on the popup.
            lift(ui, prefix + ".acceleratorForeground", ui.getColor("PopupMenu.background"), TEXT);
            lift(ui, prefix + ".acceleratorSelectionForeground", ui.getColor(prefix + ".selectionBackground"), TEXT);
        }
        lift(ui, "CheckBox.icon.disabledCheckmarkColor", disabledCheckedFill(ui), DISABLED);
        button(ui, "Button.");
        button(ui, "Button.default.");
    }

    static Color disabledCheckedFill(UIDefaults ui) {
        Color fill = ui.getColor("CheckBox.icon.disabledSelectedBackground");
        return fill != null ? fill : ui.getColor("CheckBox.icon.disabledBackground");
    }

    private static void button(UIDefaults ui, String prefix) {
        // FlatLaf paints the start and end colors instead of the background when a theme sets them.
        Color fill = ui.getColor(prefix + "startBackground");
        if (fill == null) {
            fill = ui.getColor(prefix + "background");
        }
        lift(ui, prefix + "foreground", fill, TEXT);
        Color text = ui.getColor(prefix + "foreground");
        if (fill == null || text == null) {
            return;
        }
        Color away = contrast(text, Color.BLACK) > contrast(text, Color.WHITE) ? Color.BLACK : Color.WHITE;
        for (String state : new String[]{"focused", "hover", "pressed"}) {
            Color raw = ui.getColor(prefix + state + "Background");
            if (raw == null) {
                continue;
            }
            // FlatLaf derives state colors from the painted fill, so the raw value is not what shows.
            Color painted = FlatUIUtils.deriveColor(raw, fill);
            Color candidate = painted;
            for (int step = 1; step <= 20 && contrast(text, candidate) < TEXT; step++) {
                candidate = blend(painted, away, step / 20f);
            }
            if (candidate != painted) {
                ui.put(prefix + state + "Background", new ColorUIResource(candidate));
            }
        }
    }

    private static void lift(UIDefaults ui, String key, Color background, double minimum) {
        Color color = ui.getColor(key);
        if (color == null || background == null) {
            return;
        }
        Color candidate = lift(color, background, minimum);
        if (candidate != color) {
            ui.put(key, new ColorUIResource(candidate));
        }
    }

    static Color text(Color color, Color background) {
        return lift(color, background, TEXT);
    }

    private static Color lift(Color color, Color background, double minimum) {
        Color target = contrast(Color.WHITE, background) >= contrast(Color.BLACK, background) ? Color.WHITE : Color.BLACK;
        Color candidate = color;
        for (int step = 1; step <= 20 && contrast(candidate, background) < minimum; step++) {
            candidate = blend(color, target, step / 20f);
        }
        return candidate;
    }

    /** Selection fill that stands out from the background it is painted on. */
    static Color selection(Color color, Color foreground, Color background) {
        Color candidate = color;
        for (int step = 1; step <= 20 && contrast(candidate, background) < 1.5; step++) {
            candidate = blend(color, foreground, step / 20f);
        }
        return candidate;
    }

    private static Color blend(Color from, Color to, float amount) {
        return new Color(Math.round(from.getRed() + (to.getRed() - from.getRed()) * amount),
                Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * amount),
                Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * amount));
    }

    static double contrast(Color a, Color b) {
        double first = luminance(a);
        double second = luminance(b);
        return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
    }

    private static double luminance(Color color) {
        return 0.2126 * channel(color.getRed()) + 0.7152 * channel(color.getGreen()) + 0.0722 * channel(color.getBlue());
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
