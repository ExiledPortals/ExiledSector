package exiledsector.skills.npc.report;

import exiledsector.skills.npc.identity.NpcWeaponFamily;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcPlanReportTest {

    private static final float TOLERANCE = 0.0001f;
    private static final NpcPlanReport.ThemeAsk BEAM_THEME = new NpcPlanReport.ThemeAsk(Set.of(NpcWeaponFamily.BEAM), Set.of("support"));

    @Test
    void realisationCountsTheDpOfShipsBuiltAroundAGroupTheThemeNamesAndLineHoldersSeparately() {
        NpcPlanReport.FleetCohesion cohesion = NpcPlanReport.FleetCohesion.of(fleet(), BEAM_THEME);

        assertEquals(20f / 35f, cohesion.realised(), TOLERANCE);
        assertEquals(30f / 35f, cohesion.realisedWithHolders(), TOLERANCE);
    }

    @Test
    void concentrationIsTheLargestDpShareSharingOneGroup() {
        NpcPlanReport.FleetCohesion cohesion = NpcPlanReport.FleetCohesion.of(fleet(), null);

        assertEquals(NpcWeaponFamily.BEAM, cohesion.concentratedFamily());
        assertEquals(20f / 35f, cohesion.concentration(), TOLERANCE);
        assertTrue(Float.isNaN(cohesion.realised()));
    }

    @Test
    void auraNodesBoostTheWholeFleetAndDoctrineNodesOnlyTheirOwnShip() {
        NpcPlanReport.FleetCohesion cohesion = NpcPlanReport.FleetCohesion.of(fleet(), null);

        assertEquals(400f / 700f, cohesion.fleetBoost(), TOLERANCE);
    }

    private static List<NpcPlanFacts> fleet() {
        return List.of(ship(20f, "artillery", Map.of(NpcWeaponFamily.BEAM, 300f), Set.of(NpcWeaponFamily.BEAM), Set.of()),
                ship(10f, "support", Map.of(NpcWeaponFamily.BALLISTIC, 200f), Set.of(), Set.of()),
                ship(5f, "artillery", Map.of(NpcWeaponFamily.BALLISTIC, 100f, NpcWeaponFamily.MISSILE, 100f), Set.of(), Set.of(NpcWeaponFamily.BALLISTIC)));
    }

    private static NpcPlanFacts ship(float deploymentPoints, String roleId, Map<NpcWeaponFamily, Float> offence, Set<NpcWeaponFamily> auraFamilies,
                                     Set<NpcWeaponFamily> doctrineFamilies) {
        return new NpcPlanFacts("line", roleId, deploymentPoints, new NpcShipPlan(offence), Float.NaN, Float.NaN, 0, 0, 0, Float.NaN, Map.of(),
                Float.NaN, auraFamilies, doctrineFamilies, List.of(), List.of(), List.of(), null, 0, null);
    }
}
