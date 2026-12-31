package com.qainsights.jmeter.themes;

import org.apache.jmeter.gui.util.JSyntaxTextArea;
import org.apache.jorphan.gui.JFactory;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.*;

class ThemeSwitchingTest {
    private LookAndFeel original;

    @BeforeEach
    void setUp() {
        original = UIManager.getLookAndFeel();
    }

    @AfterEach
    void tearDown() throws Exception {
        UIManager.put("FeatherWand.accent", null);
        UIManager.setLookAndFeel(original);
    }

    static Collection<ThemeDescriptor> themes() {
        ThemeManager.initialize();
        return ThemeManager.getAvailableThemes().values();
    }

    @ParameterizedTest
    @MethodSource("themes")
    void everyThemeKeepsTextReadable(ThemeDescriptor theme) throws Exception {
        activate(theme);
        for (String prefix : new String[]{"Label", "Tree", "Table", "List", "MenuItem", "Button", "TextField", "TextArea"}) {
            assertReadable(prefix + ".foreground", prefix + ".background", 4.5);
        }
        for (String prefix : new String[]{"Tree", "List", "MenuItem"}) {
            assertReadable(prefix + ".selectionForeground", prefix + ".selectionBackground", 4.5);
        }
        readableStates(false, theme.getId());
        readableStates(true, theme.getId());
        assertReadable("Label.disabledForeground", "Panel.background", 3);
    }

    @ParameterizedTest
    @MethodSource("themes")
    void codeEditorsUseTheThemeColorsWithoutChangingJMetersScheme(ThemeDescriptor theme) throws Exception {
        activate(theme);
        RSyntaxTextArea editor = new RSyntaxTextArea();
        SyntaxScheme shared = editor.getSyntaxScheme();
        EditorThemes.apply(editor, theme.isDark());
        assertEquals(UIManager.getColor("TextArea.background"), editor.getBackground());
        assertEquals(UIManager.getColor("TextArea.foreground"), editor.getForeground());
        assertNotSame(shared, editor.getSyntaxScheme());
        for (Style token : editor.getSyntaxScheme().getStyles()) {
            if (token == null || token.foreground == null) continue;
            Color fill = token.background != null ? token.background : editor.getBackground();
            assertTrue(ReadableColors.contrast(token.foreground, fill) >= 4.5, token.toString());
        }
        assertTrue(ReadableColors.contrast(editor.getSelectionColor(), editor.getBackground()) >= 1.5);
        assertTrue(ReadableColors.contrast(editor.getSelectedTextColor(), editor.getSelectionColor()) >= 4.5);
    }

    @Test
    void keepsTheThemeWhenJMeterMovesAnEditor() throws Exception {
        ThemeManager.initialize();
        activate(ThemeManager.getTheme("aura-dark"));
        EditorThemes.install(true);
        try {
            Color[] line = new Color[1];
            SwingUtilities.invokeAndWait(() -> {
                JSyntaxTextArea editor = JSyntaxTextArea.getInstance(5, 20);
                new JPanel().add(editor);
                SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(
                        () -> line[0] = editor.getCurrentLineHighlightColor())));
            });
            for (int turn = 0; turn < 4; turn++) {
                SwingUtilities.invokeAndWait(() -> { });
            }
            assertEquals(UIManager.getColor("Panel.background"), line[0]);
        } finally {
            EditorThemes.uninstall();
        }
    }

    @Test
    void keepsTheThemeWhenJMeterRefreshesAnOpenForm() throws Exception {
        ThemeManager.initialize();
        activate(ThemeManager.getTheme("aura-dark"));
        EditorThemes.install(true);
        try {
            JSyntaxTextArea editor = JSyntaxTextArea.getInstance(5, 20);
            SwingUtilities.invokeAndWait(() -> {
                EditorThemes.apply(editor, true);
                JFactory.updateUi(editor);
                assertNotEquals(UIManager.getColor("Panel.background"), editor.getCurrentLineHighlightColor());
            });
            SwingUtilities.invokeAndWait(() -> { });
            assertEquals(UIManager.getColor("Panel.background"), editor.getCurrentLineHighlightColor());
        } finally {
            EditorThemes.uninstall();
        }
    }

    @Test
    void leavesEditorsAloneAfterJMeterReplacesTheLookAndFeel() throws Exception {
        ThemeManager.initialize();
        activate(ThemeManager.getTheme("aura-dark"));
        EditorThemes.install(true);
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
            RSyntaxTextArea editor = new RSyntaxTextArea();
            SyntaxScheme scheme = editor.getSyntaxScheme();
            EditorThemes.later(editor);
            SwingUtilities.invokeAndWait(() -> { });
            assertSame(scheme, editor.getSyntaxScheme());
        } finally {
            EditorThemes.uninstall();
        }
    }

    @Test
    void disabledCheckmarksStayVisible() throws Exception {
        ThemeManager.initialize();
        for (ThemeDescriptor theme : ThemeManager.getAvailableThemes().values()) {
            activate(theme);
            double contrast = ReadableColors.contrast(UIManager.getColor("CheckBox.icon.disabledCheckmarkColor"),
                    ReadableColors.disabledCheckedFill(UIManager.getDefaults()));
            assertTrue(contrast >= 2.4, theme.getId() + " disabled checkmark is " + contrast);
        }
    }

    @Test
    void menuShortcutsAreReadable() throws Exception {
        ThemeManager.initialize();
        for (ThemeDescriptor theme : ThemeManager.getAvailableThemes().values()) {
            activate(theme);
            assertReadable("MenuItem.acceleratorForeground", "PopupMenu.background", 4.4);
            assertReadable("MenuItem.acceleratorSelectionForeground", "MenuItem.selectionBackground", 4.4);
        }
    }

    @Test
    void focusedCheckboxesKeepTheirFill() throws Exception {
        ThemeManager.initialize();
        for (ThemeDescriptor theme : ThemeManager.getAvailableThemes().values()) {
            if (theme.isIJTheme()) {
                continue;
            }
            activate(theme);
            assertReadable("CheckBox.icon.focusedSelectedBackground", "CheckBox.icon.checkmarkColor", 3);
        }
    }

    @Test
    void darkThemesDoNotInheritLightDefaults() {
        ThemeManager.initialize();
        var defaults = new ThemeLaf(ThemeManager.getTheme("aura-dark")).getDefaults();
        // Aura Dark does not define this key, so it comes from the base theme.
        assertTrue(ReadableColors.contrast(Color.WHITE, defaults.getColor("Component.disabledBorderColor")) > 4.5);
    }

    @Test
    void stepsAsideWhileEnhancedUiIsOn() {
        ThemeManager.initialize();
        LookAndFeel current = UIManager.getLookAndFeel();
        UIManager.put("FeatherWand.accent", Color.BLUE);
        assertTrue(ThemeManager.isEnhancedUiActive());
        assertFalse(ThemeManager.applyTheme("aura-dark"));
        assertFalse(ThemeManager.restoreDefault());
        assertSame(current, UIManager.getLookAndFeel());
    }

    private static void activate(ThemeDescriptor theme) throws Exception {
        UIManager.setLookAndFeel(theme.isIJTheme()
                ? (LookAndFeel) Class.forName(theme.getLafClass()).getDeclaredConstructor().newInstance()
                : new ThemeLaf(theme));
        ReadableColors.install(UIManager.getLookAndFeelDefaults());
    }

    private static void readableStates(boolean isDefault, String name) {
        var button = new JButton("     ");
        var root = new JRootPane();
        root.getContentPane().add(button);
        if (isDefault) root.setDefaultButton(button);
        button.setSize(120, 40);
        for (String state : new String[]{"normal", "hover", "pressed"}) {
            button.getModel().setRollover(!state.equals("normal"));
            button.getModel().setArmed(state.equals("pressed"));
            button.getModel().setPressed(state.equals("pressed"));
            var image = new BufferedImage(120, 40, BufferedImage.TYPE_INT_RGB);
            var graphics = image.createGraphics();
            button.paint(graphics);
            graphics.dispose();
            Color text = UIManager.getColor(isDefault ? "Button.default.foreground" : "Button.foreground");
            // Gradient fills run from top to bottom. Check the middle, behind the label.
            double contrast = ReadableColors.contrast(text, new Color(image.getRGB(60, 20)));
            assertTrue(contrast >= 4.4, name + " " + state + " default=" + isDefault + " is " + contrast);
        }
    }

    private static void assertReadable(String foreground, String background, double minimum) {
        double contrast = ReadableColors.contrast(UIManager.getColor(foreground), UIManager.getColor(background));
        assertTrue(contrast >= minimum, foreground + " on " + background + " is " + contrast);
    }
}
