package io.github.itech_framework.java_fx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class FxSettingsDialogTest {

    @AfterEach
    void resetSettings() {
        FxSettings.reset();
    }

    @Test
    void exposesDefaultDialogSettingsAndAllowsOverrides() {
        FxSettings.Dialog defaults = FxSettings.get().dialog();
        assertTrue(defaults.animated());
        assertEquals(180L, defaults.animationMillis());
        assertTrue(defaults.blur());
        assertEquals(10.0, defaults.blurRadius(), 0.001);
        assertEquals(0.96, defaults.fromScale(), 0.001);
        assertEquals(10.0, defaults.slideY(), 0.001);
        assertTrue(defaults.inheritOwnerTheme());

        FxSettings.override("fx.dialog.animated", false);
        FxSettings.override("fx.dialog.blur", false);
        FxSettings.override("fx.dialog.animation-ms", 120);

        FxSettings.Dialog updated = FxSettings.get().dialog();
        assertFalse(updated.animated());
        assertFalse(updated.blur());
        assertEquals(120L, updated.animationMillis());
    }
}
