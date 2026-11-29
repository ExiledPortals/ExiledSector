package exiledsector.ui.tutorial;

public interface TutorialAction {

    void begin();

    default void refocus() {
    }

    boolean passesClickAt(float x, float y);

    boolean isDone();
}
