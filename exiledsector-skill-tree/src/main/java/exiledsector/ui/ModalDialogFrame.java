package exiledsector.ui;

import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.ui.util.HoloFrame;

import java.awt.Color;

final class ModalDialogFrame {

    static final float PADDING = 24f;
    static final float BUTTON_WIDTH = 140f;
    static final float BUTTON_HEIGHT = 36f;
    private static final float BUTTON_GAP = 8f;

    private final HoloFrame modalFrame = new HoloFrame(HoloFrame.Look.MODAL);
    private boolean dialogOpen;

    void open() {
        dialogOpen = true;
        modalFrame.open();
    }

    void close() {
        dialogOpen = false;
        modalFrame.close();
    }

    boolean isOpen() {
        return dialogOpen;
    }

    boolean isBlocking() {
        return dialogOpen || modalFrame.isBlocking();
    }

    void advance(float amount) {
        modalFrame.advance(amount);
    }

    ScreenRect render(PositionAPI canvasPosition, float dialogWidth, float dialogHeight, Color accent, float alphaMult, HoloFrame.Content content) {
        if (!modalFrame.isVisible()) {
            return null;
        }
        ScreenRect dialogBox = ScreenRect.centeredIn(canvasPosition, dialogWidth, dialogHeight);
        modalFrame.renderBackdrop(canvasPosition, alphaMult);
        modalFrame.render(dialogBox.left(), dialogBox.bottom(), dialogWidth, dialogHeight, accent, alphaMult, content);
        return dialogBox;
    }

    static void placeButtonPair(SkillTreeUiButton primaryButton, SkillTreeUiButton cancelButton, float dialogLeft, float dialogBottom,
                                float dialogWidth) {
        float buttonBottom = dialogBottom + PADDING;
        cancelButton.place(dialogLeft + dialogWidth - PADDING - BUTTON_WIDTH, buttonBottom, BUTTON_WIDTH, BUTTON_HEIGHT);
        primaryButton.place(dialogLeft + dialogWidth - PADDING - BUTTON_WIDTH * 2f - BUTTON_GAP, buttonBottom, BUTTON_WIDTH, BUTTON_HEIGHT);
    }
}
