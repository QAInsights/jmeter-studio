package com.qainsights.jmeter.themes;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.qainsights.jmeter.license.LicenseGuard;
import org.apache.jmeter.gui.GUIFactory;
import org.apache.jmeter.gui.GuiPackage;
import org.apache.jmeter.gui.util.JMeterToolBar;
import org.apache.jmeter.util.JMeterUtils;
import org.apache.jmeter.util.LocaleChangeListener;
import org.apache.jorphan.gui.JFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.AbstractButton;
import javax.swing.ImageIcon;
import javax.swing.JTextArea;
import javax.swing.JToolBar;
import javax.swing.LookAndFeel;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Core theme engine — discovers themes from classpath, manages switching, persists preferences.
 *
 * <p>Themes are defined as data in {@code themes.json} files on the classpath (contributed by
 * both OSS and Pro JARs). The engine builds a registry and exposes methods to apply themes
 * at runtime.</p>
 */
public final class ThemeManager {

    private static final Logger logger = LoggerFactory.getLogger(ThemeManager.class);
    private static final String THEME_PREFIX = "JMeter Studio";
    private static final String THEMES_MANIFEST = "com/qainsights/jmeter/themes/themes.json";
    private static final Preferences PREFS = Preferences.userNodeForPackage(ThemeManager.class);
    private static final String PREF_KEY = "jmeter.studio.theme.active";
    private static final String DEFAULT_THEME = "default";

    private static final String JMETER_TOOLBAR_ICONS_PROP = "jmeter.toolbar.icons";

    private static final String JMETER_TREE_ICONS_PROP = "jmeter.icons";

    private static final Map<String, ThemeDescriptor> themes = new LinkedHashMap<>();

    private static boolean initialized = false;

    private static final String DEFAULT_TREE_ICONS = "org/apache/jmeter/images/icon.properties";

    private static LookAndFeel originalLaf;

    private static String originalToolbarIcons;

    private static String originalTreeIcons;

    private ThemeManager() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;

        originalLaf = UIManager.getLookAndFeel();
        if (JMeterUtils.getJMeterProperties() != null) {
            originalToolbarIcons = JMeterUtils.getProperty(JMETER_TOOLBAR_ICONS_PROP);
            originalTreeIcons = JMeterUtils.getProperty(JMETER_TREE_ICONS_PROP);
        }

        Gson gson = new Gson();
        Type listType = new TypeToken<List<ThemeDescriptor>>() {}.getType();

        try {
            ClassLoader cl = ThemeManager.class.getClassLoader();
            Enumeration<URL> resources = cl.getResources(THEMES_MANIFEST);
            if (!resources.hasMoreElements()) {
                cl = Thread.currentThread().getContextClassLoader();
                if (cl != null) {
                    resources = cl.getResources(THEMES_MANIFEST);
                }
            }
            while (resources.hasMoreElements()) {
                URL url = resources.nextElement();
                try (InputStream is = url.openStream();
                     InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                    List<ThemeDescriptor> descriptors = gson.fromJson(reader, listType);
                    if (descriptors != null) {
                        for (ThemeDescriptor desc : descriptors) {
                            ThemeDescriptor known = themes.get(desc.getId());
                            if (desc.isPro() && known != null && !known.isPro()) {
                                // An older Pro JAR still lists themes that are now free.
                                continue;
                            }
                            themes.put(desc.getId(), desc);
                            logger.info("{} Registered theme: {}", THEME_PREFIX, desc.getDisplayName());
                        }
                    }
                } catch (IOException e) {
                    logger.error("{} Error reading themes manifest: {}", THEME_PREFIX, e.getMessage());
                }
            }
        } catch (IOException e) {
            logger.error("{} Error scanning for theme manifests: {}", THEME_PREFIX, e.getMessage());
        }
    }

    public static Map<String, ThemeDescriptor> getAvailableThemes() {
        return Collections.unmodifiableMap(themes);
    }

    public static ThemeDescriptor getTheme(String id) {
        return themes.get(id);
    }

    public static String getActiveThemeId() {
        return PREFS.get(PREF_KEY, DEFAULT_THEME);
    }

    public static boolean isStudioThemeActive() {
        String activeId = getActiveThemeId();
        return !DEFAULT_THEME.equals(activeId) && themes.containsKey(activeId);
    }

    /** Feather Wand's Enhanced UI paints JMeter itself and offers these themes in its Appearance window. */
    public static boolean isEnhancedUiActive() {
        return UIManager.getColor("FeatherWand.accent") != null;
    }

    private static boolean enhancedUiStartsWithJMeter() {
        if (isEnhancedUiActive()) {
            return true;
        }
        if (!JMeterUtils.getPropDefault("jmeter.ai.ui.enhanced", false)) {
            return false;
        }
        try {
            Class.forName("org.qainsights.jmeter.ai.gui.desktop.EnhancedUi", false, ThemeManager.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException notInstalled) {
            return false;
        }
    }

    public static boolean applyTheme(String themeId) {
        ThemeDescriptor descriptor = themes.get(themeId);
        if (descriptor == null) {
            logger.error("{} Theme not found: {}", THEME_PREFIX, themeId);
            return false;
        }
        if (isEnhancedUiActive()) {
            logger.warn("{} Enhanced UI is on. Theme '{}' was not applied.", THEME_PREFIX, themeId);
            return false;
        }
        try {
            install(descriptor);
            setIconProperties(descriptor);
            refreshIcons();
            refreshWindows();
            save(themeId);
            logger.info("{} Applied theme: {}", THEME_PREFIX, descriptor.getDisplayName());
            return true;
        } catch (Exception e) {
            logger.error("{} Failed to apply theme '{}'", THEME_PREFIX, themeId, e);
            return false;
        }
    }

    public static boolean restoreDefault() {
        if (isEnhancedUiActive()) {
            logger.warn("{} Enhanced UI is on. The JMeter theme was not restored.", THEME_PREFIX);
            return false;
        }
        EditorThemes.uninstall();
        restoreProperty(JMETER_TOOLBAR_ICONS_PROP, originalToolbarIcons);
        restoreProperty(JMETER_TREE_ICONS_PROP, originalTreeIcons);
        boolean restored = true;
        try {
            if (originalLaf != null) {
                UIManager.setLookAndFeel(originalLaf);
            }
            refreshIcons();
            refreshWindows();
        } catch (Exception e) {
            restored = false;
            logger.error("{} Failed to restore the JMeter look and feel", THEME_PREFIX, e);
        }
        save(DEFAULT_THEME);
        logger.info("{} Restored default JMeter theme.", THEME_PREFIX);
        return restored;
    }

    public static void applyStartupTheme() {
        ThemeDescriptor descriptor = startupTheme();
        if (descriptor == null) {
            return;
        }
        if (descriptor.isPro() && !LicenseGuard.isProLicensed()) {
            logger.warn("{} Saved theme '{}' is pro but no valid license found. Falling back to default.",
                    THEME_PREFIX, descriptor.getDisplayName());
            restoreDefault();
            return;
        }
        try {
            install(descriptor);
            refreshIcons();
            refreshWindows();
            logger.info("{} Startup theme applied: {}", THEME_PREFIX, descriptor.getDisplayName());
        } catch (Exception e) {
            logger.error("{} Failed to apply startup theme", THEME_PREFIX, e);
        }
    }

    public static void setIconPropertiesEarly() {
        ThemeDescriptor descriptor = startupTheme();
        if (descriptor != null) {
            setIconProperties(descriptor);
        }
    }

    private static ThemeDescriptor startupTheme() {
        ThemeDescriptor descriptor = themes.get(getActiveThemeId());
        if (descriptor != null && enhancedUiStartsWithJMeter()) {
            logger.info("{} Enhanced UI is on, skipping the saved theme.", THEME_PREFIX);
            return null;
        }
        return descriptor;
    }

    private static void install(ThemeDescriptor descriptor) throws ReflectiveOperationException,
            UnsupportedLookAndFeelException {
        LookAndFeel laf = descriptor.isIJTheme()
                ? (LookAndFeel) Class.forName(descriptor.getLafClass()).getDeclaredConstructor().newInstance()
                : new ThemeLaf(descriptor);
        UIManager.setLookAndFeel(laf);
        ReadableColors.install(UIManager.getLookAndFeelDefaults());
        EditorThemes.install(descriptor.isDark());
    }

    private static void setIconProperties(ThemeDescriptor descriptor) {
        String toolbar = descriptor.getToolbarPropertiesPath();
        String tree = descriptor.getTreeIconPropertiesPath();
        restoreProperty(JMETER_TOOLBAR_ICONS_PROP, toolbar != null ? toolbar : originalToolbarIcons);
        restoreProperty(JMETER_TREE_ICONS_PROP, tree != null ? tree : originalTreeIcons);
    }

    private static void restoreProperty(String key, String value) {
        Properties properties = JMeterUtils.getJMeterProperties();
        if (properties == null) {
            return;
        }
        if (value == null) {
            properties.remove(key);
        } else {
            properties.setProperty(key, value);
        }
    }

    private static void refreshWindows() {
        GuiPackage gui = GuiPackage.getInstance();
        if (gui != null) {
            // Editors that are not on screen refresh when the user opens them.
            gui.updateUIForHiddenComponents();
        }
        for (Window window : Window.getWindows()) {
            if (window instanceof RootPaneContainer container) {
                // Unlike a plain Swing refresh, this also reruns JMeter's own component styles.
                JFactory.updateUi(container.getRootPane());
            } else {
                SwingUtilities.updateComponentTreeUI(window);
            }
        }
        EditorThemes.refresh();
        // Swing's wrapped text keeps the old width on the first layout after a UI swap, so lay out twice.
        SwingUtilities.invokeLater(ThemeManager::fitWindows);
        SwingUtilities.invokeLater(ThemeManager::fitWindows);
    }

    private static void fitWindows() {
        for (Window window : Window.getWindows()) {
            narrowWrappedText(window);
            window.validate();
            window.repaint();
        }
    }

    /** A wrapping text area asks for its current width, so wider theme borders would push the form past the window. */
    private static void narrowWrappedText(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof JTextArea area && area.getLineWrap()) {
                area.setSize(Math.min(area.getWidth(), 200), area.getHeight());
                // Parents that are already invalid keep a stale cached width unless each one is reset.
                for (Component parent = area; parent != null; parent = parent.getParent()) {
                    parent.invalidate();
                }
            } else if (child instanceof Container nested) {
                narrowWrappedText(nested);
            }
        }
    }

    private static void refreshIcons() {
        GuiPackage gui = GuiPackage.getInstance();
        if (gui == null) {
            return;
        }
        registerTreeIcons(JMeterUtils.getPropDefault(JMETER_TREE_ICONS_PROP, DEFAULT_TREE_ICONS));
        refreshToolbarIcons(gui.getMainToolbar());
    }

    /** Swap icons in place. Rebuilding the toolbar would drop the run clock and buttons added by other plugins. */
    private static void refreshToolbarIcons(JToolBar toolbar) {
        if (toolbar == null) {
            return;
        }
        JToolBar template = JMeterToolBar.createToolbar(true);
        if (template instanceof LocaleChangeListener listener) {
            JMeterUtils.removeLocaleChangeListener(listener);
        }
        Map<String, AbstractButton> source = new HashMap<>();
        for (Component component : template.getComponents()) {
            if (component instanceof AbstractButton button) {
                source.put(button.getActionCommand(), button);
            }
        }
        for (Component component : toolbar.getComponents()) {
            if (component instanceof AbstractButton button && source.containsKey(button.getActionCommand())) {
                AbstractButton themed = source.get(button.getActionCommand());
                button.setIcon(themed.getIcon());
                button.setPressedIcon(themed.getPressedIcon());
                button.setDisabledIcon(null);
            }
        }
    }

    /** JMeter only reads tree icons at startup. Register the same mappings again after a switch. */
    private static void registerTreeIcons(String path) {
        ClassLoader loader = ThemeManager.class.getClassLoader();
        String size = JMeterUtils.getPropDefault("jmeter.tree.icons.size", "19x19");
        Properties icons = JMeterUtils.loadProperties(path);
        if (icons == null) {
            return;
        }
        for (String component : icons.stringPropertyNames()) {
            String[] images = icons.getProperty(component).trim().split("\\s+");
            URL enabled = loader.getResource(images[0].replace("<SIZE>", size));
            if (enabled != null) {
                GUIFactory.registerIcon(component, new ImageIcon(enabled));
            }
            URL disabled = images.length > 1 ? loader.getResource(images[1].replace("<SIZE>", size)) : null;
            GUIFactory.registerDisabledIcon(component, disabled == null ? null : new ImageIcon(disabled));
        }
    }

    private static void save(String themeId) {
        PREFS.put(PREF_KEY, themeId);
        try {
            PREFS.flush();
        } catch (BackingStoreException e) {
            logger.warn("{} Could not save the theme choice: {}", THEME_PREFIX, e.getMessage());
        }
    }
}
