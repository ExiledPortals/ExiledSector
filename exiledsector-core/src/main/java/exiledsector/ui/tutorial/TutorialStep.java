package exiledsector.ui.tutorial;

import exiledsector.i18n.StyledText;

import java.util.List;
import java.util.function.Supplier;

public record TutorialStep(Supplier<String> title, Supplier<List<StyledText>> paragraphs, TutorialFocus focus, TutorialAction action,
                           Runnable onEnter, Runnable onLeave) {

    private static final Runnable NOTHING = () -> {
    };

    public static TutorialStep of(Supplier<String> title, Supplier<List<StyledText>> paragraphs, TutorialFocus focus) {
        return new TutorialStep(title, paragraphs, focus, null, NOTHING, NOTHING);
    }

    public TutorialStep withAction(TutorialAction stepAction) {
        return new TutorialStep(title, paragraphs, focus, stepAction, onEnter, onLeave);
    }

    public TutorialStep onEntering(Runnable entered) {
        return new TutorialStep(title, paragraphs, focus, action, entered, onLeave);
    }

    public TutorialStep onLeaving(Runnable left) {
        return new TutorialStep(title, paragraphs, focus, action, onEnter, left);
    }
}
