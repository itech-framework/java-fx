package io.github.itech_framework.java_fx.ui.dialog;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import io.github.itech_framework.core.utils.validator.CommonValidator;
import io.github.itech_framework.java_fx.config.FxSettings;
import io.github.itech_framework.java_fx.utils.FxResources;
import io.github.itech_framework.java_fx.utils.FxTheme;
import io.github.itech_framework.java_fx.utils.FxThread;
import io.github.itech_framework.java_fx.utils.node.StyleUtils;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

public abstract class AbstractFxDialog {

    protected static final Duration ANIMATION_DURATION = Duration.millis(180);

    private static final int MAX_SHOW_RETRIES = 3;
    private static final double MIN_SHADOW_PADDING = 18;

    private enum State {
        NEW, SHOWING, SHOWN, CLOSING, CLOSED
    }

    protected final Stage dialogStage = new Stage();
    protected final StackPane rootPane = new StackPane();

    private final Stage owner;
    private final DropShadow shadow = new DropShadow();
    private final CompletableFuture<Void> closedFuture = new CompletableFuture<>();

    private OwnerEffectGuard guard = OwnerEffectGuard.none();
    private Animation activeAnimation;
    private volatile State state = State.NEW;
    private boolean closeRequested;
    private boolean closeOnEscape = true;
    private int showRetries;
    private double blurRadius;
    private boolean animated;
    private Duration animationDuration;
    private double fromScale;
    private double slideY;
    private boolean inheritOwnerTheme;

    protected AbstractFxDialog(Stage owner, double blurRadius) {
        FxSettings.Dialog defaults = FxSettings.get().dialog();
        this.owner = owner;
        this.blurRadius = defaults.blur() ? Math.max(0, blurRadius) : 0;
        this.animated = defaults.animated();
        this.animationDuration = Duration.millis(defaults.animationMillis());
        this.fromScale = defaults.fromScale();
        this.slideY = defaults.slideY();
        this.inheritOwnerTheme = defaults.inheritOwnerTheme();

        dialogStage.initModality(Modality.APPLICATION_MODAL);
        dialogStage.initStyle(StageStyle.TRANSPARENT);
        if (owner != null) {
            dialogStage.initOwner(owner);
        }

        rootPane.getStyleClass().add("dialog-root");
        updateRootPadding();

        Scene scene = new Scene(rootPane);
        scene.setFill(Color.TRANSPARENT);
        scene.setOnKeyPressed(e -> {
            if (closeOnEscape && e.getCode() == KeyCode.ESCAPE) {
                e.consume();
                requestClose(true);
            }
        });
        FxResources.applyTheme(scene.getStylesheets());
        if (inheritOwnerTheme) {
            mirrorOwnerStylesheets(scene.getStylesheets());
        }
        dialogStage.setScene(scene);

        applyDarkModeStyle();

        dialogStage.setOnShown(e -> handleShown());
        dialogStage.setOnHidden(e -> finish());
    }

    @Deprecated
    protected AbstractFxDialog(Stage owner, double blurRadius, double cornerRadius) {
        this(owner, blurRadius);
    }

    protected final void configureShadow(double radius, double opacity, double spread) {
        if (radius <= 0 || opacity <= 0) {
            rootPane.setEffect(null);
            return;
        }
        shadow.setColor(Color.gray(0, opacity));
        shadow.setRadius(radius);
        shadow.setSpread(spread);
        rootPane.setEffect(shadow);
    }

    protected final void configureAnimation(double fromScale, double slideY) {
        this.fromScale = fromScale;
        this.slideY = slideY;
        updateRootPadding();
    }

    protected final void setAnimated(boolean animated) {
        this.animated = animated;
        updateRootPadding();
    }

    protected final void setAnimationDuration(Duration duration) {
        this.animationDuration = duration == null || duration.lessThan(Duration.ZERO)
                ? Duration.ZERO
                : duration;
    }

    protected final void setBlurRadius(double blurRadius) {
        this.blurRadius = Math.max(0, blurRadius);
    }

    protected final void setCloseOnEscape(boolean closeOnEscape) {
        this.closeOnEscape = closeOnEscape;
    }

    public final Stage getStage() {
        return dialogStage;
    }

    protected void beforeShow() {
    }

    protected void afterClosed() {
    }

    public final void showAsync() {
        FxThread.run(() -> open(false));
    }

    public final void showAndWait() {
        if (Platform.isFxApplicationThread()) {
            open(true);
            return;
        }
        showAsync();
        closedFuture.join();
    }

    public final void close() {
        FxThread.run(() -> requestClose(true));
    }

    public final void closeImmediately() {
        FxThread.run(() -> requestClose(false));
    }

    public final boolean isShowing() {
        return state == State.SHOWN;
    }

    public void applyFonts(List<String> fontFamilies) {
        if (CommonValidator.validList(fontFamilies)) {
            StyleUtils.setFontFamily(dialogStage.getScene().getRoot(), fontFamilies);
        }
    }

    public void applyStylesheets(List<String> stylesheets) {
        if (CommonValidator.validList(stylesheets)) {
            List<String> existing = dialogStage.getScene().getStylesheets();
            for (String stylesheet : stylesheets) {
                if (!existing.contains(stylesheet)) {
                    existing.add(stylesheet);
                }
            }
        }
    }

    private void updateRootPadding() {
        double vertical = animated ? Math.max(MIN_SHADOW_PADDING, Math.ceil(Math.abs(slideY)) + 14) : MIN_SHADOW_PADDING;
        rootPane.setPadding(new Insets(vertical, MIN_SHADOW_PADDING, vertical, MIN_SHADOW_PADDING));
    }

    private boolean shouldAnimate() {
        return animated && animationDuration != null && animationDuration.greaterThan(Duration.ZERO);
    }

    private void open(boolean wait) {
        if (state != State.NEW) {
            return;
        }
        state = State.SHOWING;
        try {
            beforeShow();
            applyDarkModeStyle();
            guard = OwnerEffectGuard.apply(owner, blurRadius, ownerFill());
            if (shouldAnimate()) {
                rootPane.setOpacity(0);
                rootPane.setTranslateY(slideY);
                rootPane.setScaleX(fromScale);
                rootPane.setScaleY(fromScale);
            } else {
                rootPane.setOpacity(1);
                rootPane.setTranslateY(0);
                rootPane.setScaleX(1);
                rootPane.setScaleY(1);
            }
            rootPane.applyCss();
            rootPane.layout();
            dialogStage.sizeToScene();
            centerOnOwner();
            if (wait) {
                dialogStage.showAndWait();
            } else {
                dialogStage.show();
            }
        } catch (IllegalStateException ex) {
            if (wait && !dialogStage.isShowing() && showRetries++ < MAX_SHOW_RETRIES) {
                guard.release();
                guard = OwnerEffectGuard.none();
                state = State.NEW;
                Platform.runLater(() -> open(true));
            } else {
                finish();
                throw ex;
            }
        } catch (RuntimeException ex) {
            finish();
            throw ex;
        }
    }

    private void handleShown() {
        if (state != State.SHOWING) {
            return;
        }
        state = State.SHOWN;
        if (closeRequested) {
            closeNow(false);
            return;
        }
        centerOnOwner();
        if (!shouldAnimate()) {
            rootPane.setOpacity(1);
            rootPane.setTranslateY(0);
            rootPane.setScaleX(1);
            rootPane.setScaleY(1);
            return;
        }
        stopActiveAnimation();
        activeAnimation = transition(animationDuration, Interpolator.EASE_OUT, 0, 1, slideY, 0, fromScale, 1);
        activeAnimation.play();
    }

    private void centerOnOwner() {
        if (owner == null || !owner.isShowing() || owner.isIconified()) {
            dialogStage.centerOnScreen();
            return;
        }
        double width = dialogStage.getWidth();
        if (Double.isNaN(width) || width <= 0) {
            width = rootPane.prefWidth(-1);
        }
        double height = dialogStage.getHeight();
        if (Double.isNaN(height) || height <= 0) {
            height = rootPane.prefHeight(width > 0 ? width : -1);
        }
        double x = owner.getX() + (owner.getWidth() - width) / 2;
        double y = owner.getY() + (owner.getHeight() - height) / 2;
        Rectangle2D screen = screenFor(owner).getVisualBounds();
        if (width > 0 && screen.getWidth() >= width) {
            x = Math.max(screen.getMinX(), Math.min(x, screen.getMaxX() - width));
        }
        if (height > 0 && screen.getHeight() >= height) {
            y = Math.max(screen.getMinY(), Math.min(y, screen.getMaxY() - height));
        }
        dialogStage.setX(x);
        dialogStage.setY(y);
    }

    private static Screen screenFor(Stage window) {
        double cx = window.getX() + Math.max(0, window.getWidth()) / 2;
        double cy = window.getY() + Math.max(0, window.getHeight()) / 2;
        for (Screen screen : Screen.getScreens()) {
            if (screen.getBounds().contains(cx, cy)) {
                return screen;
            }
        }
        List<Screen> overlapping = Screen.getScreensForRectangle(
                window.getX(), window.getY(),
                Math.max(1, window.getWidth()), Math.max(1, window.getHeight()));
        return overlapping.isEmpty() ? Screen.getPrimary() : overlapping.get(0);
    }

    private void requestClose(boolean animate) {
        switch (state) {
        case NEW:
            finish();
            break;
        case SHOWING:
            closeRequested = true;
            break;
        case SHOWN:
            closeNow(animate);
            break;
        case CLOSING:
            if (!animate) {
                stopActiveAnimation();
                dialogStage.close();
            }
            break;
        default:
            break;
        }
    }

    private void closeNow(boolean animate) {
        state = State.CLOSING;
        stopActiveAnimation();
        if (animate && shouldAnimate()) {
            Duration closeDuration = Duration.millis(Math.min(140, animationDuration.toMillis()));
            double currentOpacity = rootPane.getOpacity();
            double currentY = rootPane.getTranslateY();
            double currentScale = rootPane.getScaleX();
            Animation hide = transition(closeDuration, Interpolator.EASE_IN,
                    currentOpacity, 0, currentY, slideY, currentScale, fromScale);
            hide.setOnFinished(e -> dialogStage.close());
            activeAnimation = hide;
            hide.play();
        } else {
            dialogStage.close();
        }
    }

    private void stopActiveAnimation() {
        if (activeAnimation != null) {
            activeAnimation.stop();
            activeAnimation = null;
        }
    }

    private void finish() {
        if (state == State.CLOSED) {
            return;
        }
        state = State.CLOSED;
        stopActiveAnimation();
        try {
            guard.release();
            afterClosed();
        } finally {
            closedFuture.complete(null);
            if (dialogStage.isShowing()) {
                dialogStage.close();
            }
        }
    }

    private Animation transition(Duration duration, Interpolator interpolator,
            double fade0, double fade1, double y0, double y1, double scale0, double scale1) {
        FadeTransition fade = new FadeTransition(duration, rootPane);
        fade.setFromValue(fade0);
        fade.setToValue(fade1);
        fade.setInterpolator(interpolator);

        TranslateTransition translate = new TranslateTransition(duration, rootPane);
        translate.setFromY(y0);
        translate.setToY(y1);
        translate.setInterpolator(interpolator);

        ScaleTransition scale = new ScaleTransition(duration, rootPane);
        scale.setFromX(scale0);
        scale.setFromY(scale0);
        scale.setToX(scale1);
        scale.setToY(scale1);
        scale.setInterpolator(interpolator);

        return new ParallelTransition(fade, translate, scale);
    }

    private void mirrorOwnerStylesheets(List<String> target) {
        if (owner == null || owner.getScene() == null) {
            return;
        }
        for (String stylesheet : owner.getScene().getStylesheets()) {
            if (!target.contains(stylesheet)) {
                target.add(stylesheet);
            }
        }
    }

    private Boolean resolveDarkMode() {
        String darkClass = FxSettings.get().theme().darkStyleClass();
        if (inheritOwnerTheme && owner != null && owner.getScene() != null) {
            Parent ownerRoot = owner.getScene().getRoot();
            if (ownerRoot != null) {
                return ownerRoot.getStyleClass().contains(darkClass);
            }
        }
        return FxTheme.storedDarkMode();
    }

    private void applyDarkModeStyle() {
        String darkClass = FxSettings.get().theme().darkStyleClass();
        rootPane.getStyleClass().remove(darkClass);
        if (Boolean.TRUE.equals(resolveDarkMode())) {
            rootPane.getStyleClass().add(darkClass);
        }
    }

    private Paint ownerFill() {
        Boolean dark = resolveDarkMode();
        if (dark == null) {
            return null;
        }
        FxSettings.Theme theme = FxSettings.get().theme();
        return dark ? theme.darkFill() : theme.lightFill();
    }
}
