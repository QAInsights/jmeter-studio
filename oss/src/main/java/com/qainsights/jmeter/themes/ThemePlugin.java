package com.qainsights.jmeter.themes;

import com.qainsights.jmeter.license.LicenseGuard;
import org.apache.jmeter.gui.plugin.MenuCreator;

import javax.swing.ButtonGroup;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JSeparator;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Component;
import java.awt.Container;
import java.util.HashMap;
import java.util.Map;

/**
 * JMeter plugin entry point. Implements {@link MenuCreator} to add theme items
 * to the Options menu.
 *
 * <p>On plugin load, this initializes the {@link ThemeManager}, registers all discovered
 * themes, and applies the saved theme. Menu items for theme switching are added under Options.</p>
 */
public class ThemePlugin implements MenuCreator {

    private static final String THEME_PREFIX = "JMeter Studio";
    private JMenu themeMenu;
    private final Map<String, JRadioButtonMenuItem> themeItems = new HashMap<>();

    // Static initializer to set icon properties BEFORE JMeter loads icons
    static {
        ThemeManager.initialize();
        ThemeManager.setIconPropertiesEarly();
    }

    public ThemePlugin() {
        SwingUtilities.invokeLater(() -> {
            ThemeManager.applyStartupTheme();
        });
        UIManager.addPropertyChangeListener(event -> {
            if ("lookAndFeel".equals(event.getPropertyName())) {
                // Enhanced UI marks its look and feel after installing it.
                SwingUtilities.invokeLater(this::showMenuWhenUsable);
            }
        });
    }

    @Override
    public JMenuItem[] getMenuItemsAtLocation(MENU_LOCATION location) {
        if (location == MENU_LOCATION.OPTIONS) {
            return new JMenuItem[] { createThemeMenu() };
        }
        return new JMenuItem[0];
    }

    @Override
    public JMenu[] getTopLevelMenus() {
        return new JMenu[0];
    }

    @Override
    public boolean localeChanged(MenuElement menu) {
        return false;
    }

    @Override
    public void localeChanged() {
    }

    private JMenu createThemeMenu() {
        themeMenu = new JMenu(THEME_PREFIX);
        ButtonGroup group = new ButtonGroup();
        String activeThemeId = ThemeManager.getActiveThemeId();

        JRadioButtonMenuItem restoreItem = new JRadioButtonMenuItem("Restore Default");
        restoreItem.setSelected("default".equals(activeThemeId));
        restoreItem.addActionListener(e -> SwingUtilities.invokeLater(this::onRestoreDefault));
        group.add(restoreItem);
        themeItems.clear();
        themeItems.put("default", restoreItem);
        themeMenu.add(restoreItem);

        themeMenu.add(new JSeparator());

        // JMeter's Metal menus do not scroll, so one long list would run off a short screen.
        JMenu lightMenu = new JMenu("Light Themes");
        JMenu darkMenu = new JMenu("Dark Themes");
        themeMenu.add(lightMenu);
        themeMenu.add(darkMenu);
        for (ThemeDescriptor descriptor : ThemeManager.getAvailableThemes().values()) {
            String label = descriptor.getDisplayName();
            if (descriptor.isPro()) {
                label += " \u2605";
            }

            JRadioButtonMenuItem item = new JRadioButtonMenuItem(label);
            item.setSelected(descriptor.getId().equals(activeThemeId));
            item.addActionListener(e -> SwingUtilities.invokeLater(() -> onThemeSelected(descriptor)));
            group.add(item);
            themeItems.put(descriptor.getId(), item);
            (descriptor.isDark() ? darkMenu : lightMenu).add(item);
        }

        showMenuWhenUsable();
        // JMeter adds this menu, and the divider above it, after this method returns.
        SwingUtilities.invokeLater(this::showMenuWhenUsable);
        if (ThemeManager.getAvailableThemes().values().stream().noneMatch(ThemeDescriptor::isPro)) {
            return themeMenu;
        }
        themeMenu.add(new JSeparator());

        if (LicenseGuard.isProLicensed()) {
            JMenuItem licenseItem = new JMenuItem("License: Active \u2713");
            licenseItem.setEnabled(true);
            licenseItem.addActionListener(e -> onShowLicenseInfo());
            themeMenu.add(licenseItem);
        } else {
            JMenuItem activateItem = new JMenuItem("Activate Pro License...");
            activateItem.addActionListener(e -> onActivateLicense());
            themeMenu.add(activateItem);
        }

        return themeMenu;
    }

    /** Enhanced UI lists these themes in its own Appearance dialog and controls the look and feel while it is on. */
    private void showMenuWhenUsable() {
        if (themeMenu != null) {
            themeMenu.setVisible(!ThemeManager.isEnhancedUiActive());
            showDividerWhenNeeded();
        }
    }

    /** JMeter puts one divider above all plugin items, which would be left at the end when this menu is hidden. */
    private void showDividerWhenNeeded() {
        Container options = themeMenu.getParent();
        if (options == null) {
            return;
        }
        JSeparator divider = null;
        boolean needed = false;
        boolean passedMenu = false;
        for (Component child : options.getComponents()) {
            if (child instanceof JSeparator separator) {
                if (passedMenu) {
                    break;
                }
                divider = separator;
                needed = false;
            } else {
                needed |= child.isVisible();
                passedMenu |= child == themeMenu;
            }
        }
        if (divider != null) {
            divider.setVisible(needed);
        }
    }

    private void showActiveTheme() {
        JRadioButtonMenuItem active = themeItems.get(ThemeManager.getActiveThemeId());
        if (active != null) {
            active.setSelected(true);
        }
    }

    /** Both products restyle all of JMeter, so only one can be in charge at a time. */
    private boolean enhancedUiIsActive() {
        if (!ThemeManager.isEnhancedUiActive()) {
            return false;
        }
        showActiveTheme();
        JOptionPane.showMessageDialog(null,
                "Feather Wand Enhanced UI is on and controls the JMeter theme.\n"
                + "Choose a theme in Appearance, or turn off Enhanced UI to use JMeter Studio.",
                THEME_PREFIX, JOptionPane.INFORMATION_MESSAGE);
        return true;
    }

    private void onThemeSelected(ThemeDescriptor descriptor) {
        closeMenu();
        if (enhancedUiIsActive()) {
            return;
        }
        if (descriptor.isPro() && !LicenseGuard.isProLicensed()) {
            showActiveTheme();
            JOptionPane.showMessageDialog(null,
                    "'" + descriptor.getDisplayName() + "' is a premium theme.\n"
                    + "Please purchase a JMeter Studio Pro license to unlock it.\n"
                    + "Visit https://qainsights.com for more information.",
                    "JMeter Studio Pro",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        if (!ThemeManager.applyTheme(descriptor.getId())) {
            showActiveTheme();
        }
    }

 
    private void onShowLicenseInfo() {
        LicenseGuard.getLicenseInfo().ifPresent(info -> {
            String expiry = info.isLifetime() ? "Lifetime" : info.getExpiresAt()
                    .map(Object::toString).orElse("Unknown");
            JOptionPane.showMessageDialog(null,
                    "JMeter Studio Pro License\n\n"
                    + "Email: " + info.getEmail() + "\n"
                    + "Edition: " + info.getEdition() + "\n"
                    + "Expires: " + expiry + "\n"
                    + "License ID: " + info.getLicenseId(),
                    "JMeter Studio Pro",
                    JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void onActivateLicense() {
        JOptionPane.showMessageDialog(null,
                "To activate JMeter Studio Pro:\n\n"
                + "1. Purchase a license at https://qainsights.com\n"
                + "2. Download the jmeter-studio.license file\n"
                + "3. Place it in your JMeter bin/ directory\n"
                + "4. Restart JMeter\n\n"
                + "Already have a license file? Place it in:\n"
                + "  \u2022 JMETER_HOME/bin/jmeter-studio.license\n"
                + "  \u2022 ~/.jmeter-studio/jmeter-studio.license",
                "Activate JMeter Studio Pro",
                JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Replacing the look and feel while a menu is open leaves it on screen with a stuck highlight.
     * Menu actions therefore run after the click has finished.
     */
    private static void closeMenu() {
        MenuSelectionManager.defaultManager().clearSelectedPath();
    }

    private void onRestoreDefault() {
        closeMenu();
        if (enhancedUiIsActive()) {
            return;
        }
        ThemeManager.restoreDefault();
    }
}
