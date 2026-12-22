package exiledsector.ui.refit;

import com.fs.starfarer.api.ui.UIComponentAPI;

import java.awt.Color;
import java.util.Arrays;

final class ColouredComponents {

    private static final int INITIAL_CAPACITY = 8;

    private UIComponentAPI[] components = new UIComponentAPI[INITIAL_CAPACITY];
    private Color[] colours = new Color[INITIAL_CAPACITY];
    private int componentCount;

    void add(UIComponentAPI component, Color colour) {
        if (componentCount == components.length) {
            components = Arrays.copyOf(components, componentCount * 2);
            colours = Arrays.copyOf(colours, componentCount * 2);
        }
        components[componentCount] = component;
        colours[componentCount] = colour;
        componentCount++;
    }

    void clear() {
        Arrays.fill(components, 0, componentCount, null);
        Arrays.fill(colours, 0, componentCount, null);
        componentCount = 0;
    }

    int count() {
        return componentCount;
    }

    UIComponentAPI component(int index) {
        return components[index];
    }

    Color colour(int index) {
        return colours[index];
    }
}
