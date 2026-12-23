package exiledsector.harness;

import com.fs.starfarer.api.ui.ButtonAPI;
import exiledsector.ui.refit.PickerList;
import exiledsector.ui.refit.UiReflection;

import java.util.ArrayList;
import java.util.List;

final class UiTree {

    static final String PICKER_SUFFIX = "PickerDialog";

    interface Match {
        boolean matches(Object component) throws Throwable;
    }

    private UiTree() {
    }

    static Object find(Object root, Match match) throws Throwable {
        List<?> children = UiReflection.children(root);
        for (Object child : children) {
            Object found = matchOrFind(child, match);
            if (found != null) {
                return found;
            }
        }
        Object innerPanel = pickerInnerPanel(root);
        return innerPanel == null || children.contains(innerPanel) ? null : matchOrFind(innerPanel, match);
    }

    private static Object matchOrFind(Object component, Match match) throws Throwable {
        return match.matches(component) ? component : find(component, match);
    }

    private static Object pickerInnerPanel(Object component) throws Throwable {
        return component.getClass().getSimpleName().endsWith(PICKER_SUFFIX) && UiReflection.hasMethod(component, PickerList.PICKER_INNER_PANEL, 0)
                ? UiReflection.call(component, PickerList.PICKER_INNER_PANEL) : null;
    }

    static <T> T find(Object root, Class<T> type) throws Throwable {
        return type.cast(find(root, type::isInstance));
    }

    static ButtonAPI button(Object root, String text) throws Throwable {
        return (ButtonAPI) find(root, component -> component instanceof ButtonAPI button && text.equalsIgnoreCase(button.getText()));
    }

    static List<String> buttonTexts(Object root) throws Throwable {
        List<String> texts = new ArrayList<>();
        find(root, component -> {
            if (component instanceof ButtonAPI button && button.getText() != null && !button.getText().isBlank()) {
                texts.add(button.getText());
            }
            return false;
        });
        return texts;
    }

    static void press(ButtonAPI button) throws Throwable {
        Object listener = UiReflection.call(button, "getListener");
        if (listener == null) {
            throw new IllegalStateException("the \"" + button.getText() + "\" button has no listener");
        }
        UiReflection.call(listener, "actionPerformed", null, button);
    }
}
