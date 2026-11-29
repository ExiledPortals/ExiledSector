package exiledsector.ui.tutorial;

import exiledsector.ui.ScreenRect;

@FunctionalInterface
public interface TutorialFocus {

    TutorialFocus NO_HIGHLIGHT = () -> ScreenRect.NONE;

    ScreenRect resolve();
}
