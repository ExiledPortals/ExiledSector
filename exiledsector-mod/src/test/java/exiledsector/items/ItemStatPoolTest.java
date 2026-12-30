package exiledsector.items;

import exiledsector.items.modifier.ModifierParts;
import exiledsector.items.modifier.ShippedModifierParts;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemStatPoolTest {

    @BeforeEach
    void loadRealData() throws Exception {
        ShippedModifierParts.load();
    }

    private static Set<String> statsOf(List<Modifier> modifiers) {
        Set<String> stats = new LinkedHashSet<>();
        modifiers.forEach(modifier -> modifier.lines().stream().map(ModifierLine::effectName).forEach(stats::add));
        return stats;
    }

    @Test
    void eachPartListsTheStatsOfEveryModifierItCanCarry() {
        Set<String> listed = new LinkedHashSet<>();
        for (ItemKind kind : ItemKind.sectionItemTypes()) {
            List<String> kindStats = ItemStatPool.stats(List.of(kind));
            Set<String> missing = statsOf(ModifierParts.index().modifiers(kind));
            kindStats.forEach(missing::remove);

            assertTrue(missing.isEmpty(), kind.id() + " does not list " + missing);
            listed.addAll(kindStats);
        }
        assertEquals(listed, new LinkedHashSet<>(ItemStatPool.stats(List.of())), "no chosen type lists every stat");
    }
}
