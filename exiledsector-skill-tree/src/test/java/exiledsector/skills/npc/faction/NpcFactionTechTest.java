package exiledsector.skills.npc.faction;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.TestCsv;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestWeaponSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcFactionTechTest {

    private static final float TOLERANCE = 1e-5f;

    @RegisterExtension
    final TestGame game = new TestGame();

    private final ShipHullSpecAPI lowTechCruiser = hull("low_cruiser", "Low Tech", HullSize.CRUISER, WeaponType.BALLISTIC, ShieldType.FRONT);
    private final ShipHullSpecAPI lowTechFrigate = hull("low_frigate", "Low Tech", HullSize.FRIGATE, WeaponType.BALLISTIC, ShieldType.FRONT);
    private final ShipHullSpecAPI midlineDestroyer = hull("mid_destroyer", "Midline", HullSize.DESTROYER, WeaponType.MISSILE, ShieldType.FRONT);
    private final ShipHullSpecAPI highTechCruiser = hull("high_cruiser", "High Tech", HullSize.CRUISER, WeaponType.ENERGY, ShieldType.OMNI);
    private final ShipHullSpecAPI highTechPhase = hull("high_phase", "High Tech", HullSize.FRIGATE, WeaponType.ENERGY, ShieldType.PHASE);
    private final List<ShipHullSpecAPI> allHulls = new ArrayList<>(List.of(lowTechCruiser, lowTechFrigate, midlineDestroyer, highTechCruiser,
            highTechPhase));

    @BeforeEach
    void serveHulls() {
        TestCsv.serve(game.settings(), NpcFactionTech.FACTION_COLUMN, NpcFactionTech.DATA_PATH, new JSONArray());
        NpcFactionTech.load();
        when(game.settings().getAllShipHullSpecs()).thenReturn(allHulls);
    }

    private static ShipHullSpecAPI hull(String hullId, String designType, HullSize hullSize, WeaponType mountType, ShieldType shieldType) {
        TestHullSpec hull = TestHullSpec.hullSpec(hullId).manufacturer(designType).hullSize(hullSize).maxSpeed(100f)
                .weaponSlots(TestWeaponSlot.slot("WS 001").type(mountType).size(WeaponSize.MEDIUM).build(),
                        TestWeaponSlot.slot("WS 002").type(mountType).size(WeaponSize.MEDIUM).build());
        return shieldType == ShieldType.PHASE ? hull.phase().build() : hull.shieldType(shieldType).build();
    }

    @Test
    void aHullOfAVanillaDesignTypeOrASkinOfOneTakesThatTech() {
        ShipHullSpecAPI skin = TestHullSpec.hullSpec("low_cruiser_lg").manufacturer("Lion's Guard").hullSize(HullSize.CRUISER).build();
        when(skin.getBaseHull()).thenReturn(lowTechCruiser);

        assertEquals(NpcTechLevel.LOW_TECH, NpcHullTech.of(lowTechCruiser));
        assertEquals(NpcTechLevel.HIGH_TECH, NpcHullTech.of(highTechPhase));
        assertEquals(NpcTechLevel.LOW_TECH, NpcHullTech.of(skin));
    }

    @Test
    void aHullOfAnyOtherDesignTypeTakesTheTechWhoseHullsItResemblesMost() {
        ShipHullSpecAPI moddedBeamCruiser = hull("modded_beams", "Modded Works", HullSize.CRUISER, WeaponType.ENERGY, ShieldType.OMNI);
        ShipHullSpecAPI moddedGunFrigate = hull("modded_guns", "Modded Works", HullSize.FRIGATE, WeaponType.BALLISTIC, ShieldType.FRONT);
        allHulls.add(moddedBeamCruiser);
        allHulls.add(moddedGunFrigate);

        assertEquals(NpcTechLevel.HIGH_TECH, NpcHullTech.of(moddedBeamCruiser));
        assertEquals(NpcTechLevel.LOW_TECH, NpcHullTech.of(moddedGunFrigate));
    }

    @Test
    void aFactionSitsAtTheMeanTechPositionOfItsHullsWeightedByHullSize() {
        NpcFactionTech.Reading reading = NpcFactionTech.read(List.of(lowTechFrigate, lowTechFrigate, midlineDestroyer, highTechCruiser));

        assertEquals(2f / 7f, reading.shares().get(NpcTechLevel.LOW_TECH), TOLERANCE);
        assertEquals(2f / 7f, reading.shares().get(NpcTechLevel.MIDLINE), TOLERANCE);
        assertEquals(3f / 7f, reading.shares().get(NpcTechLevel.HIGH_TECH), TOLERANCE);
        assertEquals(400f / 7f, reading.position(), TOLERANCE);
        assertNull(NpcFactionTech.read(List.of()).position());
    }

    @Test
    void anOverrideReplacesTheDerivedPositionAndOneOutsideZeroToAHundredIsSkipped() throws Exception {
        TestCsv.serve(game.settings(), NpcFactionTech.FACTION_COLUMN, NpcFactionTech.DATA_PATH, new JSONArray()
                .put(new JSONObject().put("faction", "pirates").put("tech", "35"))
                .put(new JSONObject().put("faction", "tritachyon").put("tech", "140"))
                .put(new JSONObject().put("faction", "hegemony").put("tech", "")));
        NpcFactionTech.load();

        assertEquals(35f, NpcFactionTech.positionOf("pirates", List.of(lowTechCruiser)), TOLERANCE);
        assertEquals(100f, NpcFactionTech.positionOf("tritachyon", List.of(highTechCruiser)), TOLERANCE);
        assertEquals(0f, NpcFactionTech.positionOf("hegemony", List.of(lowTechCruiser)), TOLERANCE);
        assertNull(NpcFactionTech.overrideFor("tritachyon"));
        assertNull(NpcFactionTech.overrideFor("hegemony"));
    }

    @Test
    void aFactionNexerelinListsAsPlayableIsAMarketFactionUnlessTheTableMarksItOtherwise() throws Exception {
        when(game.settings().getMergedSpreadsheetData(NexerelinMarketFactions.FACTION_COLUMN, NexerelinMarketFactions.FACTION_LIST_PATH))
                .thenReturn(new JSONArray()
                        .put(new JSONObject().put("faction", "modded_navy"))
                        .put(new JSONObject().put("faction", "modded_raiders"))
                        .put(new JSONObject().put("faction", "modded_hunters"))
                        .put(new JSONObject().put("faction", "modded_vault")));
        when(game.settings().getMergedJSON(NexerelinMarketFactions.configPath("modded_navy"))).thenReturn(new JSONObject().put("pirateFaction", true));
        when(game.settings().getMergedJSON(NexerelinMarketFactions.configPath("modded_raiders"))).thenReturn(new JSONObject().put("playableFaction", false));
        TestCsv.serve(game.settings(), NpcFactionTech.FACTION_COLUMN, NpcFactionTech.DATA_PATH, new JSONArray()
                .put(new JSONObject().put("faction", "mercenary").put("market", "yes").put("tech", "high"))
                .put(new JSONObject().put("faction", "modded_vault").put("market", "no").put("tech", "40"))
                .put(new JSONObject().put("faction", "modded_navy").put("market", "maybe")));
        NpcFactionTech.load();

        assertTrue(NpcFactionTech.isMarketFaction("modded_navy"));
        assertFalse(NpcFactionTech.isMarketFaction("modded_raiders"));
        assertTrue(NpcFactionTech.isMarketFaction("modded_hunters"));
        assertFalse(NpcFactionTech.isMarketFaction("modded_vault"));
        assertTrue(NpcFactionTech.isMarketFaction("mercenary"));
        assertEquals(0f, NpcFactionTech.positionOf("mercenary", List.of(lowTechCruiser)), TOLERANCE);
        assertFalse(NpcFactionTech.isMarketFaction("remnant"));
        assertFalse(NpcFactionTech.isMarketFaction(null));
        assertEquals(40f, NpcFactionTech.positionOf("modded_vault", List.of(lowTechCruiser)), TOLERANCE);
    }
}
