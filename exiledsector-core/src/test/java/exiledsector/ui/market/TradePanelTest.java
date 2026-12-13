package exiledsector.ui.market;

import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TradePanelTest {

    private final SubmarketAPI openMarket = submarket("open_market");
    private final SubmarketAPI blackMarket = submarket("black_market");
    private final SubmarketAPI bench = submarket(MarketBench.SUBMARKET_ID);

    @Test
    void leavingTheBenchPicksTheTabShownBeforeIt() throws Throwable {
        FakePicker picker = new FakePicker(new FakeButton(openMarket), new FakeButton(bench), new FakeButton(blackMarket));

        boolean switched = tradePanelWith(picker).showOtherSubmarket(MarketBench.SUBMARKET_ID, blackMarket);

        assertTrue(switched);
        assertSame(blackMarket, picker.pickedSubmarket());
    }

    @Test
    void leavingTheBenchWithNoEarlierTabPicksTheFirstOtherTab() throws Throwable {
        FakePicker picker = new FakePicker(new FakeButton(bench), new FakeButton(openMarket), new FakeButton(blackMarket));

        boolean switched = tradePanelWith(picker).showOtherSubmarket(MarketBench.SUBMARKET_ID, null);

        assertTrue(switched);
        assertSame(openMarket, picker.pickedSubmarket());
    }

    @Test
    void aPickerWithOnlyTheBenchLeavesTheTabAlone() throws Throwable {
        FakePicker picker = new FakePicker(new FakeButton(bench));

        boolean switched = tradePanelWith(picker).showOtherSubmarket(MarketBench.SUBMARKET_ID, openMarket);

        assertFalse(switched);
        assertNull(picker.pickedSubmarket());
    }

    private static TradePanel tradePanelWith(FakePicker picker) {
        PanelWithPicker panel = mock(PanelWithPicker.class);
        panel.picker = picker;
        return new TradePanel(panel);
    }

    private static SubmarketAPI submarket(String specId) {
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        when(submarket.getSpecId()).thenReturn(specId);
        return submarket;
    }

    public abstract static class PanelWithPicker implements UIPanelAPI {
        public FakePicker picker;
    }

    public static final class FakePicker {

        private final List<Object> buttons = new ArrayList<>();
        private Object pickedButton;

        FakePicker(FakeButton... buttons) {
            this.buttons.addAll(List.of(buttons));
        }

        public void freezeOpenTab() {
        }

        public List<Object> getChildrenNonCopy() {
            return buttons;
        }

        public void actionPerformed(Object source, Object button) {
            pickedButton = button;
        }

        SubmarketAPI pickedSubmarket() {
            return pickedButton instanceof FakeButton button ? button.submarket : null;
        }
    }

    public static final class FakeButton {

        private final SubmarketAPI submarket;

        FakeButton(SubmarketAPI submarket) {
            this.submarket = submarket;
        }

        public Object getCustomData() {
            return submarket;
        }
    }
}
