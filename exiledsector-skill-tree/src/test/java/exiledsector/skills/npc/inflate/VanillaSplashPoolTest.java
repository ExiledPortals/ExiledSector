package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.splash.NpcSplashPool;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.skills.npc.weapon.NpcWeaponOverrides;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VanillaSplashPoolTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private VanillaShipData ships;
    private final Map<String, FactionAPI> factionsById = new TreeMap<>();

    @BeforeEach
    void installVanilla() throws Exception {
        assumeTrue(VanillaWeaponData.available(), "No vanilla game data at " + VanillaWeaponData.GAME_DATA_FOLDER);
        VanillaWeaponData weapons = VanillaWeaponData.load();
        weapons.install(game);
        ships = VanillaShipData.load();
        List<ShipVariantAPI> stockVariants = new ArrayList<>();
        for (VanillaShipData.StockVariant stock : ships.variants()) {
            stockVariants.add(variant(stock));
        }
        game.variants(stockVariants.toArray(ShipVariantAPI[]::new));
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH,
                ProjectFiles.csvRows(NpcWeaponOverrides.DATA_PATH));
        NpcWeaponOverrides.load();
        TestCsv.serve(game.settings(), NpcSplashStops.WEAPON_COLUMN, NpcSplashStops.DATA_PATH, ProjectFiles.csvRows(NpcSplashStops.DATA_PATH));
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, ProjectFiles.csvRows(NpcSplashRates.DATA_PATH));
        NpcSplashes.load();
        Map<String, Set<String>> knownHullIdsByFaction = ships.knownHullIdsByFaction();
        List<FactionSpecAPI> factionSpecs = new ArrayList<>();
        weapons.knownWeaponIdsByFaction().forEach((factionId, knownWeaponIds) -> {
            Set<String> knownHullIds = knownHullIdsByFaction.getOrDefault(factionId, Set.of());
            FactionAPI faction = mock(FactionAPI.class);
            when(faction.getId()).thenReturn(factionId);
            when(faction.getKnownWeapons()).thenReturn(knownWeaponIds);
            when(faction.getKnownShips()).thenReturn(knownHullIds);
            when(faction.isWeaponKnownAt(anyString(), any())).thenReturn(true);
            when(faction.isShipKnownAt(anyString(), any())).thenReturn(true);
            factionsById.put(factionId, faction);
            FactionSpecAPI spec = mock(FactionSpecAPI.class);
            when(spec.getId()).thenReturn(factionId);
            when(spec.getKnownWeapons()).thenReturn(knownWeaponIds);
            factionSpecs.add(spec);
        });
        when(game.settings().getAllFactionSpecs()).thenReturn(factionSpecs);
        List<ShipHullSpecAPI> hullSpecs = new ArrayList<>();
        ships.hullsById().values().forEach(hull -> hullSpecs.add(hull.spec()));
        when(game.settings().getAllShipHullSpecs()).thenReturn(hullSpecs);
    }

    private ShipVariantAPI variant(VanillaShipData.StockVariant stock) {
        TestVariant variant = TestVariant.variant().hullVariantId(stock.variantId()).hullSpec(ships.hullsById().get(stock.hullId()).spec())
                .flux(stock.vents(), stock.capacitors());
        stock.weaponIdsBySlot().forEach((slotId, weaponId) -> {
            WeaponSpecAPI spec = game.settings().getWeaponSpec(weaponId);
            if (spec != null) {
                variant.weapon(slotId, spec);
            }
        });
        return variant.build();
    }

    @Test
    void theSplashScalingStartsAtTheVanillaCountOfEligibleWeapons() {
        assertEquals(NpcSplashRates.VANILLA_ELIGIBLE_WEAPONS, NpcSplashPool.eligibleCount());
    }

    @Test
    void noVanillaHardStopIsEverACandidate() {
        for (FactionAPI faction : factionsById.values()) {
            for (NpcSplashPool.Candidate candidate : NpcSplashPool.forFaction(faction, null).candidates()) {
                WeaponSpecAPI spec = candidate.spec();
                assertTrue(spec.getTags().stream().noneMatch(NpcSplashStops.STOP_TAGS::contains), faction.getId() + " " + spec.getWeaponId());
                assertFalse(faction.getKnownWeapons().contains(spec.getWeaponId()), faction.getId() + " " + spec.getWeaponId());
            }
        }
    }
}
