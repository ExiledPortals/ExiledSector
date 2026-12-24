package exiledsector.skills.npc.scoring;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.TestCsv;
import exiledsector.data.CsvRows;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.ship.NpcFitFacts;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcNodeTagsFactsTest {

    private static final ShipProfile CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).build();
    private static final NpcFitFacts.Weights NO_WEAPONS = NpcFitFacts.Weights.NONE;
    private static final SkillType INHIBITOR = type("inhibitor", SkillTier.NOTABLE).build();
    private static final SkillType ACCELERATOR = type("accelerator", SkillTier.NOTABLE).build();
    private static final SkillType MISTYPED = type("mistyped", SkillTier.NOTABLE).build();

    @BeforeEach
    void loadRows() throws Exception {
        TestCsv.load("type", NpcNodeTags.DATA_PATH, new JSONArray("""
                [{"type": "inhibitor", "never": "flux_comfortable", "first": "ballistic_half+flux_strained"},
                 {"type": "accelerator", "never": "no_projectiles", "first": "slow_projectiles; missile_half + unguided_missiles"},
                 {"type": "mistyped", "never": "no_projectiles+not_a_fact", "first": "not_a_fact; flux_strained"}]"""), NpcNodeTags::load);
    }

    private static NpcWeaponShare fit(WeaponKind kind, float weaponFlux, float dissipation) {
        return new NpcWeaponShare(Map.of(kind, 1f), 0f, Map.of(), 0f, 0f)
                .withFitFacts(new NpcFitFacts(true, NO_WEAPONS, weaponFlux, dissipation));
    }

    @Test
    void factsJoinedByPlusMustAllHold() {
        NpcWeaponShare strainedBallistics = fit(WeaponKind.BALLISTIC, 300f, 100f);
        NpcWeaponShare strainedMissiles = fit(WeaponKind.MISSILE, 300f, 100f);
        NpcWeaponShare comfortableBallistics = fit(WeaponKind.BALLISTIC, 10f, 100f);

        assertEquals(List.of(true, false, false), List.of(NpcNodeTags.takenFirstBy(INHIBITOR, CRUISER, strainedBallistics),
                NpcNodeTags.takenFirstBy(INHIBITOR, CRUISER, strainedMissiles), NpcNodeTags.takenFirstBy(INHIBITOR, CRUISER, comfortableBallistics)));
        assertEquals(List.of(false, false, true), List.of(NpcNodeTags.neverTakenBy(INHIBITOR, CRUISER, strainedBallistics),
                NpcNodeTags.neverTakenBy(INHIBITOR, CRUISER, strainedMissiles), NpcNodeTags.neverTakenBy(INHIBITOR, CRUISER, comfortableBallistics)));
    }

    @Test
    void entriesSeparatedBySemicolonsAreAlternatives() {
        NpcFitFacts.Weights unguidedMissiles = new NpcFitFacts.Weights(4f, 0f, 0f, 0f, 4f, 0f, 0f, 0f, 0f, 4f, 0f, 4f, 4f, 0f);
        NpcWeaponShare missileBoat = new NpcWeaponShare(Map.of(WeaponKind.MISSILE, 1f), 0f, Map.of(), 0f, 0f)
                .withFitFacts(new NpcFitFacts(true, unguidedMissiles, 0f, 100f));

        assertEquals(List.of(true, true), List.of(NpcNodeTags.takenFirstBy(ACCELERATOR, CRUISER, missileBoat),
                NpcNodeTags.neverTakenBy(ACCELERATOR, CRUISER, missileBoat)));
    }

    @Test
    void anEntryNamingAnUnknownFactIsDroppedWhole() {
        NpcWeaponShare beamsOnly = fit(WeaponKind.ENERGY, 300f, 100f);

        assertEquals(List.of(false, true), List.of(NpcNodeTags.neverTakenBy(MISTYPED, CRUISER, beamsOnly),
                NpcNodeTags.takenFirstBy(MISTYPED, CRUISER, beamsOnly)));
        assertEquals(List.of(Set.of(NpcRoleFact.FLUX_STRAINED)), NpcNodeTags.parseFacts(new CsvRows(NpcNodeTags.DATA_PATH), "mistyped", "first", "not_a_fact; flux_strained"));
    }
}
