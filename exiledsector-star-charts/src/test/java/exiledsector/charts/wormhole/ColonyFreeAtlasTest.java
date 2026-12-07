package exiledsector.charts.wormhole;

import com.fs.starfarer.api.campaign.CharacterDataAPI;
import com.fs.starfarer.api.campaign.PersistentUIDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.StarChartSettings;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ColonyFreeAtlasTest {

    private static final int SLOTS_PER_BAR = 10;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final Set<String> abilities = new HashSet<>();
    private final FakeSlots slots = new FakeSlots();
    private final MemoryAPI sectorMemory = new Memory();

    @BeforeEach
    void setUp() {
        game.playerFleet();
        CharacterDataAPI character = mock(CharacterDataAPI.class);
        when(character.getAbilities()).thenReturn(abilities);
        doAnswer(invocation -> abilities.add(invocation.getArgument(0))).when(character).addAbility(anyString());
        doAnswer(invocation -> abilities.remove(invocation.getArgument(0))).when(character).removeAbility(anyString());
        when(game.sector().getCharacterData()).thenReturn(character);
        PersistentUIDataAPI uiData = mock(PersistentUIDataAPI.class);
        when(uiData.getAbilitySlotsAPI()).thenReturn(slots);
        when(game.sector().getUIData()).thenReturn(uiData);
        when(game.sector().getMemoryWithoutUpdate()).thenReturn(sectorMemory);
        game.luna().set(StarChartSettings.NO_COLONY_FIELD_ID, true);
        StarChartSettings.reloadSettings();
    }

    @Test
    void theAbilityWaitsForTheBlueprint() {
        ColonyFreeAtlas.syncAbility(game.sector());

        assertFalse(abilities.contains(ColonyFreeAtlas.ABILITY_ID));
    }

    @Test
    void theBlueprintGrantsTheAbilityIntoTheFirstFreeSlotOnce() {
        slots.bars.get(0).get(0).setAbilityId("transponder");
        slots.setCurrBarIndex(2);
        WormholeGateway.unlock(game.sector());

        ColonyFreeAtlas.syncAbility(game.sector());
        ColonyFreeAtlas.syncAbility(game.sector());

        assertTrue(abilities.contains(ColonyFreeAtlas.ABILITY_ID));
        assertEquals(ColonyFreeAtlas.ABILITY_ID, slots.bars.get(0).get(1).getAbilityId());
        assertEquals(1, slots.bars.stream().flatMap(List::stream).filter(slot -> ColonyFreeAtlas.ABILITY_ID.equals(slot.getAbilityId())).count());
        assertEquals(2, slots.getCurrBarIndex());
    }

    @Test
    void switchingTheSettingOffTakesTheAbilityAndItsSlotsAway() {
        WormholeGateway.unlock(game.sector());
        ColonyFreeAtlas.syncAbility(game.sector());
        slots.bars.get(3).get(4).setInHyperAbilityId(ColonyFreeAtlas.ABILITY_ID);
        game.luna().set(StarChartSettings.NO_COLONY_FIELD_ID, false);
        StarChartSettings.reloadSettings();

        ColonyFreeAtlas.syncAbility(game.sector());

        assertFalse(abilities.contains(ColonyFreeAtlas.ABILITY_ID));
        assertNull(slots.bars.get(0).get(0).getAbilityId());
        assertNull(slots.bars.get(3).get(4).getInHyperAbilityId());
    }

    @Test
    void starChartsSwitchedOffAlsoTakeTheAbilityAway() {
        WormholeGateway.unlock(game.sector());
        ColonyFreeAtlas.syncAbility(game.sector());
        game.luna().set(StarChartSettings.ENABLED_FIELD_ID, false);
        StarChartSettings.reloadSettings();
        ColonyFreeAtlas.syncAbility(game.sector());

        assertFalse(abilities.contains(ColonyFreeAtlas.ABILITY_ID));
    }

    private static final class FakeSlots implements PersistentUIDataAPI.AbilitySlotsAPI {

        private final List<List<FakeSlot>> bars = new ArrayList<>();
        private int currentBar;

        private FakeSlots() {
            for (int bar = 0; bar < ColonyFreeAtlas.ABILITY_BARS; bar++) {
                List<FakeSlot> barSlots = new ArrayList<>();
                for (int slot = 0; slot < SLOTS_PER_BAR; slot++) {
                    barSlots.add(new FakeSlot(slot));
                }
                bars.add(barSlots);
            }
        }

        @Override
        public List<PersistentUIDataAPI.AbilitySlotAPI> getCurrSlotsCopy() {
            return new ArrayList<>(bars.get(currentBar));
        }

        @Override
        public int getCurrBarIndex() {
            return currentBar;
        }

        @Override
        public void setCurrBarIndex(int index) {
            currentBar = index;
        }

        @Override
        public boolean isLocked() {
            return false;
        }

        @Override
        public void setLocked(boolean locked) {
        }
    }

    private static final class FakeSlot implements PersistentUIDataAPI.AbilitySlotAPI {

        private final int slotId;
        private String abilityId;
        private String inHyperAbilityId;

        private FakeSlot(int slotId) {
            this.slotId = slotId;
        }

        @Override
        public int getSlotId() {
            return slotId;
        }

        @Override
        public String getAbilityId() {
            return abilityId;
        }

        @Override
        public void setAbilityId(String abilityId) {
            this.abilityId = abilityId;
        }

        @Override
        public String getInHyperAbilityId() {
            return inHyperAbilityId;
        }

        @Override
        public void setInHyperAbilityId(String inHyperAbilityId) {
            this.inHyperAbilityId = inHyperAbilityId;
        }
    }
}
