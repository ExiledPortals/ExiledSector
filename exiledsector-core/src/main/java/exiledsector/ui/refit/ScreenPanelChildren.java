package exiledsector.ui.refit;

import java.util.List;

public final class ScreenPanelChildren {

    private Object screenPanel;
    private List<?> children = List.of();

    public Object screenPanel() {
        return screenPanel;
    }

    public Object top() throws Throwable {
        follow();
        int childCount = children.size();
        return childCount == 0 ? null : children.get(childCount - 1);
    }

    public boolean shows(Object child) {
        for (int index = children.size() - 1; index >= 0; index--) {
            if (children.get(index) == child) return true;
        }
        return false;
    }

    private void follow() throws Throwable {
        Object currentScreenPanel = UiReflection.call(UiReflection.currentAppState(), "getScreenPanel");
        if (currentScreenPanel == null) {
            throw new IllegalStateException("the campaign has no screen panel");
        }
        if (currentScreenPanel != screenPanel) {
            screenPanel = currentScreenPanel;
            children = UiReflection.children(currentScreenPanel);
        }
    }
}
