package io.github.itech_framework.java_fx.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

class SVGUtilTest {

    @Test
    void iconIsScaledSynchronouslyWithoutWaitingForLayoutPass() {
        Node node = SVGUtil.getIcon(SVGUtil.ERROR_ICON_PATH, Color.RED, 24, 24);
        StackPane container = assertInstanceOf(StackPane.class, node);

        assertEquals(24, container.getPrefWidth(), 0.01);
        assertEquals(24, container.getPrefHeight(), 0.01);

        Group scaled = assertInstanceOf(Group.class, container.getChildren().get(0));
        Bounds bounds = scaled.getLayoutBounds();
        assertTrue(bounds.getWidth() > 0 && bounds.getWidth() <= 24.01,
                "Expected scaled width <= 24 immediately, got " + bounds.getWidth());
        assertTrue(bounds.getHeight() > 0 && bounds.getHeight() <= 24.01,
                "Expected scaled height <= 24 immediately, got " + bounds.getHeight());
    }

    @Test
    void extractPathDataCombinesMultiplePaths() throws Exception {
        String svg = "<svg><path d='M0 0 L10 10'/><path d='M10 0 L0 10'/></svg>";
        String data = SVGUtil.extractPathData(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertEquals("M0 0 L10 10 M10 0 L0 10", data);
    }

    @Test
    void extractPathDataRejectsDoctypeDeclarations() {
        String malicious = "<!DOCTYPE svg [<!ENTITY xxe SYSTEM 'file:///etc/passwd'>]><svg><path d='M0 0'/></svg>";
        assertThrows(Exception.class, () -> SVGUtil.extractPathData(
                new ByteArrayInputStream(malicious.getBytes(StandardCharsets.UTF_8))));
    }
}
