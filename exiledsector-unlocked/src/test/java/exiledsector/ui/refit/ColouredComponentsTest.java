package exiledsector.ui.refit;

import com.fs.starfarer.api.ui.UIComponentAPI;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

class ColouredComponentsTest {

    private final ColouredComponents colouredComponents = new ColouredComponents();

    @Test
    void componentsKeepTheirColoursInOrderPastTheFirstCapacity() {
        List<UIComponentAPI> added = new ArrayList<>();
        for (int index = 0; index < 20; index++) {
            UIComponentAPI component = mock(UIComponentAPI.class);
            added.add(component);
            colouredComponents.add(component, new Color(index, 0, 0));
        }

        assertEquals(20, colouredComponents.count());
        for (int index = 0; index < 20; index++) {
            assertSame(added.get(index), colouredComponents.component(index));
            assertEquals(new Color(index, 0, 0), colouredComponents.colour(index));
        }
    }

    @Test
    void clearingStartsTheListOver() {
        colouredComponents.add(mock(UIComponentAPI.class), Color.RED);
        colouredComponents.clear();
        UIComponentAPI component = mock(UIComponentAPI.class);
        colouredComponents.add(component, Color.BLUE);

        assertEquals(1, colouredComponents.count());
        assertSame(component, colouredComponents.component(0));
        assertEquals(Color.BLUE, colouredComponents.colour(0));
    }
}
