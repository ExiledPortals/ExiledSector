package exiledsector.harness;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.testkit.TestVariant;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShipFitSnapshotTest {

    private static ShipVariantAPI fittedVariant() {
        ShipVariantAPI variant = TestVariant.variant().mods("heavyarmor", "hardenedshieldemitter").permaMods(SkillTreeHullMod.ID).flux(12, 8).build();
        variant.addWeapon("WS 001", "heavymauler");
        variant.addWeapon("WS 002", "harpoon");
        variant.addMod("exiledSector_opReserve_3");
        return variant;
    }

    @Test
    void theSnapshotLeavesOutHullModsTheTreePlaces() {
        ShipFitSnapshot snapshot = ShipFitSnapshot.of(fittedVariant());

        assertEquals(Map.of("WS 001", "heavymauler", "WS 002", "harpoon"), snapshot.weaponsBySlot());
        assertEquals(Set.of("heavyarmor", "hardenedshieldemitter"), snapshot.hullModIds());
        assertEquals(12, snapshot.fluxVents());
        assertEquals(8, snapshot.fluxCapacitors());
    }

    @Test
    void anUnchangedFitHasNoDifferences() {
        ShipFitSnapshot builtFit = ShipFitSnapshot.of(fittedVariant());

        assertEquals(List.of(), ShipFitSnapshot.of(fittedVariant()).differencesFrom(builtFit));
    }

    @Test
    void aChangedFitListsEveryDifferenceAndIsPutBack() {
        ShipVariantAPI variant = fittedVariant();
        ShipFitSnapshot builtFit = ShipFitSnapshot.of(variant);
        variant.clearSlot("WS 002");
        variant.addWeapon("WS 001", "lightac");
        variant.removeMod("heavyarmor");
        variant.addMod("eccm");
        variant.setNumFluxVents(5);

        assertEquals(List.of("WS 001 holds lightac instead of heavymauler", "WS 002 holds nothing instead of harpoon", "lost hull mod heavyarmor",
                "gained hull mod eccm", "5 vents instead of 12"), ShipFitSnapshot.of(variant).differencesFrom(builtFit));

        builtFit.restoreOnto(variant);

        assertEquals(List.of(), ShipFitSnapshot.of(variant).differencesFrom(builtFit));
        assertEquals(Set.of("heavyarmor", "hardenedshieldemitter", SkillTreeHullMod.ID, "exiledSector_opReserve_3"), Set.copyOf(variant.getHullMods()));
    }

    @Test
    void theJsonHoldsTheWholeFit() throws JSONException {
        JSONObject fitJson = ShipFitSnapshot.of(fittedVariant()).toJson();

        assertEquals("harpoon", fitJson.getJSONObject("weapons").getString("WS 002"));
        assertEquals(2, fitJson.getJSONArray("hullMods").length());
        assertEquals(12, fitJson.getInt("vents"));
        assertEquals(8, fitJson.getInt("capacitors"));
    }
}
