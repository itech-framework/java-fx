package io.github.itech_framework.java_fx.utils.node;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import javafx.scene.layout.Pane;

class StyleUtilsTest {

    @Test
    void handlesNullAndBlankStylesWithoutThrowing() {
        Pane pane = new Pane();
        pane.setStyle(null);

        assertFalse(StyleUtils.hasStyleProperty(pane, "-fx-font-family"));
        StyleUtils.addStyles(pane, "-fx-background-color: red;");
        assertTrue(StyleUtils.hasStyleProperty(pane, "-fx-background-color"));
        assertEquals("red", StyleUtils.getStyleValue(pane, "-fx-background-color").orElseThrow());

        StyleUtils.removeStyles(pane, "-fx-background-color");
        assertFalse(StyleUtils.hasStyleProperty(pane, "-fx-background-color"));
    }

    @Test
    void mergesStylesPreservingOrderAndOverridingDuplicates() {
        String merged = StyleUtils.mergeStyles(null, "-fx-padding: 8; -fx-opacity: 0.5;", "-fx-opacity: 1; -fx-spacing: 4;");
        assertEquals("-fx-padding: 8; -fx-opacity: 1; -fx-spacing: 4", merged);
    }
}
