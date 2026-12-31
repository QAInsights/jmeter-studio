package com.qainsights.jmeter.themes;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;
import java.awt.Color;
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
        assertReadable("Button.default.foreground", "Button.default.background", 4.5);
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

    private static void assertReadable(String foreground, String background, double minimum) {
        double contrast = ReadableColors.contrast(UIManager.getColor(foreground), UIManager.getColor(background));
        assertTrue(contrast >= minimum, foreground + " on " + background + " is " + contrast);
    }
}
