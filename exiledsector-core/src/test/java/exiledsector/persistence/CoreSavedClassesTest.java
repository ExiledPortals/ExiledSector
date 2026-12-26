package exiledsector.persistence;

import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.ItemSaveAliases;
import exiledsector.items.ItemStore;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.testkit.SavedClassGuard;
import exiledsector.ui.bench.CraftingBenchSubmarket;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreSavedClassesTest {

    private static final Map<String, String> NEVER_SAVED = Map.ofEntries(
            Map.entry("exiledsector.TransientScripts$NextFrame", "added as a transient sector script"),
            Map.entry("exiledsector.loot.LootScreenTrigger$ClosingWatch", "added as a transient sector script"),
            Map.entry("exiledsector.skills.skilleffect.logistics.PlayerFleetConditionScript", "added as a transient sector script"),
            Map.entry("exiledsector.ui.bench.MarketBenchSession", "added as a transient sector script"),
            Map.entry("exiledsector.ui.cargo.LootAlertListener$Watcher", "added as a transient sector script"),
            Map.entry("exiledsector.ui.refit.RefitPickerWatch", "added as a transient sector script"),
            Map.entry("exiledsector.ui.refit.RefitScreenExit", "added as a transient sector script"),
            Map.entry("exiledsector.ui.refit.RefitShipSwitch", "added as a transient sector script"),
            Map.entry("exiledsector.ui.refit.TooltipWatcher", "added as a transient sector script"));

    @Test
    void everyClassTheCoreSavesStillLoadsUnderEveryNameAReleaseSavedItUnder() {
        XStream xstream = TestSaves.plain();
        MovedClassAliases.register(xstream);
        ItemSaveAliases.register(xstream);
        SavedClassGuard guard = new SavedClassGuard(MovedClassAliases.class, NEVER_SAVED);
        assertEquals(List.of(), guard.problems(List.of(ShipSkillData.class, ItemStore.class), xstream));
    }

    @Test
    void aSavedClassThatLostItsAliasIsReported() {
        SavedClassGuard guard = new SavedClassGuard(MovedClassAliases.class, NEVER_SAVED);
        List<String> problems = guard.problems(List.of(ShipSkillData.class, ItemStore.class), TestSaves.plain());
        assertTrue(problems.stream().anyMatch(problem -> problem.endsWith(": " + CraftingBenchSubmarket.class.getName())), problems.toString());
    }
}
