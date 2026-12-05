package exiledsector.skills.tags;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipRequirementTest {

    @Test
    void theRequirementVocabularyListsShipTagsBeforeHullTags() {
        assertEquals(List.of("req_shields", "req_no_shields", "req_front_shield", "req_omni_shield", "req_phase", "req_no_phase",
                "req_strikecraft_bays", "req_no_strikecraft_bays", "req_ballistic", "req_missile", "req_energy", "req_beam", "req_offensive_beam", "req_non_beam_energy",
                "req_flagship", "req_crewed", "req_automated", "req_unscripted_hull", "campaign_only", "player_only",
                "req_civilian_hull", "req_non_phase_hull", "req_system_charges", "req_modules", "req_phase_concord", "req_phase_skimmer"), NodeRequirements.TAGS);
        assertEquals(HullRequirement.tags(), NodeRequirements.HULL_TAGS);
    }

    @Test
    void tagsLookUpTheirOwnRequirementOnly() {
        assertSame(ShipRequirement.CREWED, ShipRequirement.byTag(NodeRequirements.CREWED));
        assertSame(HullRequirement.MODULES, HullRequirement.byTag("req_modules"));
        assertNull(ShipRequirement.byTag("req_modules"));
        assertNull(HullRequirement.byTag("req_shields"));
        assertNull(ShipRequirement.byTag(null));
    }

    @Test
    void campaignOnlyAndPlayerOnlyAreNeverMet() {
        ShipProfile everything = ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.OMNI).fighterBays(4)
                .weaponKinds(EnumSet.allOf(WeaponKind.class)).flagship(true).phaseHull(true).build();

        assertFalse(ShipRequirement.CAMPAIGN_ONLY.isMetBy(everything));
        assertFalse(ShipRequirement.PLAYER_ONLY.isMetBy(everything));
    }

    @Test
    void noPhaseIsMetOnlyByShipsThatCanTakeNoPhaseNodes() {
        ShipProfile shielded = profile(false, false);
        ShipProfile phaseHull = profile(true, false);
        ShipProfile concordShift = profile(false, true);

        assertTrue(ShipRequirement.NO_PHASE.isMetBy(shielded));
        assertFalse(ShipRequirement.NO_PHASE.isMetBy(phaseHull));
        assertFalse(ShipRequirement.NO_PHASE.isMetBy(concordShift));
    }

    private static ShipProfile profile(boolean phaseHull, boolean concordShift) {
        return ShipProfileFixture.of(HullSize.CRUISER, ShieldType.OMNI).weaponKinds(EnumSet.noneOf(WeaponKind.class)).phaseHull(phaseHull)
                .concordShift(concordShift).build();
    }
}
