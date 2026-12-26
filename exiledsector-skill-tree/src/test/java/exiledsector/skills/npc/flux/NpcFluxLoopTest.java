package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.npc.flux.NpcFluxWeapons.builtInSlot;
import static exiledsector.skills.npc.flux.NpcFluxWeapons.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFluxLoopTest {

    private static final String LINE_JOB = "line";
    private static final float DISSIPATION_PER_VENT = 10f;
    private static final float STEADY_BAND = 1.2f;
    private static final float FLUX_PER_CAPACITOR = 200f;
    private static final NpcPhaseCloak CLOAK = new NpcPhaseCloak(1000f, 100f);
    private static final String MEDIUM_LEFT = "MED_L";
    private static final String MEDIUM_RIGHT = "MED_R";
    private static final String BOW_LEFT = "BOW_L";
    private static final String BOW_RIGHT = "BOW_R";
    private static final String HYBRID_LEFT = "HYB_L";
    private static final String HYBRID_RIGHT = "HYB_R";
    private static final String ENERGY_LEFT = "EN_L";
    private static final String ENERGY_RIGHT = "EN_R";
    private static final String SUPPLEMENT_SLOT = "SUP";
    private static final String STRAY_SLOT = "STRAY";
    private static final String POINT_DEFENSE_SLOT = "PD";
    private static final String KEEL_SLOT = "KEEL";
    private static final String MISSILE_SLOT = "MSL";
    private static final String BUILT_IN_SLOT = "BUILT_IN";

    @RegisterExtension
    final TestGame game = new TestGame();

    private final NpcFluxWeapons weapons = new NpcFluxWeapons();

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        NpcJobs.load();
        game.weapons(weapons.all().toArray(new WeaponSpecAPI[0]));
    }

    private static ShipHullSpecAPI destroyerHull(int ordnancePoints) {
        return TestHullSpec.hullSpec().hullSize(HullSize.DESTROYER).ordnancePoints(ordnancePoints).weaponSlots(
                slot(MEDIUM_LEFT, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 20f, 15f),
                slot(MEDIUM_RIGHT, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 20f, -15f),
                slot(BOW_LEFT, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 40f, 25f),
                slot(BOW_RIGHT, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 40f, -25f),
                slot(HYBRID_LEFT, WeaponType.HYBRID, WeaponSize.MEDIUM, 0f, 30f),
                slot(HYBRID_RIGHT, WeaponType.HYBRID, WeaponSize.MEDIUM, 0f, -30f),
                slot(ENERGY_LEFT, WeaponType.ENERGY, WeaponSize.SMALL, 10f, 10f),
                slot(ENERGY_RIGHT, WeaponType.ENERGY, WeaponSize.SMALL, 10f, -10f),
                slot(KEEL_SLOT, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 0f, 0f),
                slot(SUPPLEMENT_SLOT, WeaponType.ENERGY, WeaponSize.SMALL, -10f, 0f),
                slot(STRAY_SLOT, WeaponType.ENERGY, WeaponSize.SMALL, -20f, 0f),
                slot(POINT_DEFENSE_SLOT, WeaponType.ENERGY, WeaponSize.SMALL, -30f, 0f),
                slot(MISSILE_SLOT, WeaponType.MISSILE, WeaponSize.SMALL, -40f, 0f),
                builtInSlot(BUILT_IN_SLOT, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 50f, 0f)).build();
    }

    private static ShipVariantAPI ship(int spareOrdnance, Map<String, WeaponSpecAPI> weaponsBySlot) {
        int weaponOrdnance = 0;
        for (Map.Entry<String, WeaponSpecAPI> fitted : weaponsBySlot.entrySet()) {
            if (!BUILT_IN_SLOT.equals(fitted.getKey())) {
                weaponOrdnance += Math.round(fitted.getValue().getOrdnancePointCost(null, null));
            }
        }
        TestVariant variant = TestVariant.variant().hullSpec(destroyerHull(weaponOrdnance + spareOrdnance));
        weaponsBySlot.forEach(variant::weapon);
        return variant.build();
    }

    private ShipVariantAPI mixedLineShip(int spareOrdnance) {
        return ship(spareOrdnance, Map.of(MEDIUM_LEFT, weapons.autocannon, MEDIUM_RIGHT, weapons.autocannon, SUPPLEMENT_SLOT, weapons.blaster,
                STRAY_SLOT, weapons.tacticalBeam, POINT_DEFENSE_SLOT, weapons.pointDefenseLaser));
    }

    private record Loop(ShipVariantAPI variant, float hullDissipation, NpcBuildQuality quality, List<WeaponSpecAPI> palette, boolean asymmetric,
                        boolean capacitorsFirst, int reservedOp, Set<NpcWeaponFamily> focusFamilies, float hullCapacity, NpcPhaseCloak phaseCloak) {

        Loop(ShipVariantAPI variant, float hullDissipation) {
            this(variant, hullDissipation, NpcBuildQuality.FACTION, List.of(), false, false, 0, Set.of(NpcWeaponFamily.BALLISTIC), 0f, null);
        }

        Loop palette(WeaponSpecAPI... offered) {
            return new Loop(variant, hullDissipation, quality, List.of(offered), asymmetric, capacitorsFirst, reservedOp, focusFamilies, hullCapacity,
                    phaseCloak);
        }

        Loop quality(NpcBuildQuality fleetQuality) {
            return new Loop(variant, hullDissipation, fleetQuality, palette, asymmetric, capacitorsFirst, reservedOp, focusFamilies, hullCapacity,
                    phaseCloak);
        }

        Loop mirrorless() {
            return new Loop(variant, hullDissipation, quality, palette, true, capacitorsFirst, reservedOp, focusFamilies, hullCapacity, phaseCloak);
        }

        Loop phase() {
            return new Loop(variant, hullDissipation, quality, palette, asymmetric, true, reservedOp, focusFamilies, hullCapacity, phaseCloak);
        }

        Loop cloaking(float capacity, NpcPhaseCloak cloak) {
            return new Loop(variant, hullDissipation, quality, palette, asymmetric, true, reservedOp, focusFamilies, capacity, cloak);
        }

        Loop reserving(int op) {
            return new Loop(variant, hullDissipation, quality, palette, asymmetric, capacitorsFirst, op, focusFamilies, hullCapacity, phaseCloak);
        }

        Loop focus(NpcWeaponFamily... families) {
            return new Loop(variant, hullDissipation, quality, palette, asymmetric, capacitorsFirst, reservedOp, Set.of(families), hullCapacity,
                    phaseCloak);
        }

        NpcFluxLoop build() {
            boolean cloaks = phaseCloak != null;
            NpcFluxBand band = cloaks ? NpcFluxBand.of(NpcBuildIdentity.Frame.GUNSHIP, phaseCloak, false, LINE_JOB, null) : new NpcFluxBand(STEADY_BAND);
            return build(NpcFluxUnit.of(variant, asymmetric), band);
        }

        NpcFluxLoop buildWithEmptyMounts(NpcFluxBand band) {
            return build(NpcFluxUnit.withEmptyMounts(variant, asymmetric), band);
        }

        private NpcFluxLoop build(List<NpcFluxUnit> units, NpcFluxBand band) {
            MutableShipStatsAPI stats = TestStats.create();
            stats.getFluxDissipation().setBaseValue(hullDissipation);
            stats.getFluxCapacity().setBaseValue(hullCapacity);
            NpcFluxMeter meter = new NpcFluxMeter(stats.getFluxDissipation(), DISSIPATION_PER_VENT, 1f, NpcFluxCosts.UNCHANGED, stats.getFluxCapacity(),
                    FLUX_PER_CAPACITOR);
            NpcFluxJudge judge = NpcFluxJudge.of(LINE_JOB, NpcWeaponProfiles.fittedWeaponIds(variant), focusFamilies, quality, phaseCloak != null);
            NpcFluxLoop.Setup setup = new NpcFluxLoop.Setup(judge, meter, band, new NpcFluxWeapons.HullOrdnance(), palette, capacitorsFirst, reservedOp);
            return new NpcFluxLoop(variant, units, NpcFluxUnit.builtInWeapons(variant), setup);
        }
    }

    private static float weaponFlux(ShipVariantAPI variant) {
        NpcFluxMeter meter = new NpcFluxMeter(TestStats.create().getFluxDissipation(), DISSIPATION_PER_VENT, 1f, NpcFluxCosts.UNCHANGED);
        float flux = 0f;
        for (String slotId : variant.getFittedWeaponSlots()) {
            flux += meter.fluxPerSecond(variant.getWeaponSpec(slotId));
        }
        return flux;
    }

    @Test
    void theWeaponsSortIntoFocusSupplementAndStrayForALineShip() {
        NpcFluxJudge judge = NpcFluxJudge.of(LINE_JOB, NpcWeaponProfiles.fittedWeaponIds(mixedLineShip(0)), Set.of(NpcWeaponFamily.BALLISTIC),
                NpcBuildQuality.FACTION, false);

        assertEquals(NpcFluxStanding.FOCUS, judge.standingOf(weapons.autocannon));
        assertEquals(NpcFluxStanding.SUPPLEMENT, judge.standingOf(weapons.blaster));
        assertEquals(NpcFluxStanding.STRAY, judge.standingOf(weapons.tacticalBeam));
        assertEquals(NpcFluxStanding.STRAY, judge.standingOf(weapons.cheapBeam));
    }

    @Test
    void lowQualityFleetsCountEveryOffFocusWeaponAsASupplement() {
        NpcFluxJudge judge = NpcFluxJudge.of(LINE_JOB, NpcWeaponProfiles.fittedWeaponIds(mixedLineShip(0)), Set.of(NpcWeaponFamily.BALLISTIC),
                NpcBuildQuality.LOW, false);

        assertEquals(NpcFluxStanding.SUPPLEMENT, judge.standingOf(weapons.tacticalBeam));
    }

    @Test
    void anOverFluxShipLosesTheStrayFirstThenTheSupplementAndKeepsItsLastFocusPair() {
        ShipVariantAPI variant = mixedLineShip(0);
        NpcFluxLoop fluxLoop = new Loop(variant, 40f).build();

        assertTrue(fluxLoop.lightenOneIfOver());
        assertNull(variant.getWeaponId(STRAY_SLOT));
        assertEquals(weapons.blaster.getWeaponId(), variant.getWeaponId(SUPPLEMENT_SLOT));

        assertTrue(fluxLoop.lightenOneIfOver());
        assertNull(variant.getWeaponId(SUPPLEMENT_SLOT));

        assertFalse(fluxLoop.lightenOneIfOver());
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(MEDIUM_LEFT));
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(MEDIUM_RIGHT));
        assertEquals(weapons.pointDefenseLaser.getWeaponId(), variant.getWeaponId(POINT_DEFENSE_SLOT));
    }

    @Test
    void aShipWellWithinItsBandKeepsEveryWeapon() {
        ShipVariantAPI variant = mixedLineShip(0);

        assertFalse(new Loop(variant, 200f).build().lightenOneIfOver());
        assertEquals(5, variant.getFittedWeaponSlots().size());
    }

    @Test
    void aShipUnderItsBandOnlyThroughItsVentsKeepsEveryWeapon() {
        ShipVariantAPI variant = mixedLineShip(10);
        variant.setNumFluxVents(10);
        float hullDissipation = 60f;
        assertTrue(weaponFlux(variant) > STEADY_BAND * hullDissipation);

        new Loop(variant, hullDissipation).palette(weapons.cheapBeam, weapons.lightAutocannon).build().run();

        assertEquals(5, variant.getFittedWeaponSlots().size());
        assertEquals(10, variant.getNumFluxVents());
    }

    private ShipVariantAPI blasterPairShip() {
        return ship(0, Map.of(ENERGY_LEFT, weapons.blaster, ENERGY_RIGHT, weapons.blaster, STRAY_SLOT, weapons.cheapBeam, POINT_DEFENSE_SLOT,
                weapons.pointDefenseLaser, MISSILE_SLOT, weapons.swarmer));
    }

    @Test
    void anEmptiedMountIsRefilledWithAWeaponThatFitsItsOrdnanceAndBand() {
        ShipVariantAPI variant = blasterPairShip();

        new Loop(variant, 60f).palette(weapons.blaster, weapons.pointDefenseLaser).build().run();

        assertEquals(weapons.pointDefenseLaser.getWeaponId(), variant.getWeaponId(ENERGY_LEFT));
        assertEquals(weapons.pointDefenseLaser.getWeaponId(), variant.getWeaponId(ENERGY_RIGHT));
        assertEquals(weapons.cheapBeam.getWeaponId(), variant.getWeaponId(STRAY_SLOT));
        assertEquals(4, variant.getNumFluxVents());
        assertTrue(new NpcFluxWeapons.HullOrdnance().spareOrdnance(variant) >= 0f);
    }

    @Test
    void aMountStaysEmptyWhenNoOfferedWeaponFitsItsOrdnanceAndBand() {
        ShipVariantAPI variant = blasterPairShip();

        new Loop(variant, 60f).palette(weapons.blaster).build().run();

        assertNull(variant.getWeaponId(ENERGY_LEFT));
        assertNull(variant.getWeaponId(ENERGY_RIGHT));
        assertEquals(12, variant.getNumFluxVents());
    }

    @Test
    void aMountTheFitLeftEmptyIsRefilledWithinTheShipsBandAndOrdnance() {
        ShipVariantAPI variant = ship(12, Map.of(ENERGY_LEFT, weapons.blaster));
        float hullDissipation = 40f;

        NpcFluxLoop fluxLoop = new Loop(variant, hullDissipation).palette(weapons.blaster, weapons.cheapBeam)
                .buildWithEmptyMounts(new NpcFluxBand(STEADY_BAND));
        fluxLoop.run();

        assertTrue(variant.getFittedWeaponSlots().size() > 1, variant.getFittedWeaponSlots().toString());
        assertTrue(fluxLoop.weaponFlux() <= STEADY_BAND * (hullDissipation + variant.getNumFluxVents() * DISSIPATION_PER_VENT) + 1e-3f);
        assertTrue(new NpcFluxWeapons.HullOrdnance().spareOrdnance(variant) >= 0f);
    }

    @Test
    void aShipWithoutAFluxBandRefillsItsEmptyMountsOnlyWithinTheBattlecarrierLimit() {
        ShipVariantAPI variant = ship(6, Map.of(ENERGY_LEFT, weapons.cheapBeam));
        float hullDissipation = 10f;

        NpcFluxLoop fluxLoop = new Loop(variant, hullDissipation).palette(weapons.blaster, weapons.cheapBeam).buildWithEmptyMounts(NpcFluxBand.NONE);
        fluxLoop.run();

        assertTrue(variant.getFittedWeaponSlots().stream().noneMatch(slotId -> weapons.blaster.equals(variant.getWeaponSpec(slotId))),
                variant.getFittedWeaponSlots().toString());
        assertTrue(variant.getFittedWeaponSlots().size() > 1, variant.getFittedWeaponSlots().toString());
        float refillLimit = NpcFluxBand.BATTLECARRIER_LIMIT * (hullDissipation + variant.getNumFluxVents() * DISSIPATION_PER_VENT);
        assertTrue(fluxLoop.weaponFlux() <= refillLimit + 1e-3f);
    }

    @Test
    void theLoopBalancesAnOverFluxShipIntoItsBand() {
        ShipVariantAPI variant = mixedLineShip(0);
        float hullDissipation = 100f;
        assertTrue(weaponFlux(variant) > STEADY_BAND * hullDissipation);

        new Loop(variant, hullDissipation).build().run();

        float dissipation = hullDissipation + variant.getNumFluxVents() * DISSIPATION_PER_VENT;
        assertTrue(weaponFlux(variant) <= STEADY_BAND * dissipation, weaponFlux(variant) + " flux on " + dissipation + " dissipation");
    }

    @Test
    void builtInWeaponsCountTowardsTheFluxButAreNeverRemoved() {
        ShipVariantAPI variant = ship(0, Map.of(KEEL_SLOT, weapons.autocannon, SUPPLEMENT_SLOT, weapons.blaster, BUILT_IN_SLOT, weapons.heavyMauler));
        ShipVariantAPI withoutBuiltIn = ship(0, Map.of(KEEL_SLOT, weapons.autocannon, SUPPLEMENT_SLOT, weapons.blaster));

        assertFalse(new Loop(withoutBuiltIn, 100f).build().lightenOneIfOver());
        assertTrue(new Loop(variant, 100f).build().lightenOneIfOver());
        assertNull(variant.getWeaponId(SUPPLEMENT_SLOT));
        assertEquals(weapons.heavyMauler.getWeaponId(), variant.getWeaponId(BUILT_IN_SLOT));
    }

    @Test
    void theLastFocusWeaponIsKeptWhenNothingOfItsFamilyIsOffered() {
        ShipVariantAPI variant = ship(0, Map.of(KEEL_SLOT, weapons.autocannon, POINT_DEFENSE_SLOT, weapons.pointDefenseLaser));

        assertFalse(new Loop(variant, 10f).palette(weapons.blaster, weapons.cheapBeam).build().lightenOneIfOver());
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(KEEL_SLOT));
        assertEquals(weapons.pointDefenseLaser.getWeaponId(), variant.getWeaponId(POINT_DEFENSE_SLOT));
        assertTrue(new NpcFluxWeapons.HullOrdnance().spareOrdnance(variant) >= 0f);
    }

    @Test
    void theLastFocusWeaponIsDownsizedWithinItsFamily() {
        ShipVariantAPI variant = ship(0, Map.of(KEEL_SLOT, weapons.autocannon, POINT_DEFENSE_SLOT, weapons.pointDefenseLaser));

        assertTrue(new Loop(variant, 10f).palette(weapons.heavyMauler, weapons.lightAutocannon, weapons.blaster).build().lightenOneIfOver());
        assertEquals(weapons.lightAutocannon.getWeaponId(), variant.getWeaponId(KEEL_SLOT));
        assertEquals(weapons.pointDefenseLaser.getWeaponId(), variant.getWeaponId(POINT_DEFENSE_SLOT));
    }

    @Test
    void aWeaponWhoseFluxCannotBeMeasuredIsNeverTheReplacement() {
        ShipVariantAPI variant = ship(0, Map.of(KEEL_SLOT, weapons.autocannon, POINT_DEFENSE_SLOT, weapons.pointDefenseLaser));

        assertTrue(new Loop(variant, 10f).palette(weapons.unmeasurableGun, weapons.lightAutocannon).build().lightenOneIfOver());
        assertEquals(weapons.lightAutocannon.getWeaponId(), variant.getWeaponId(KEEL_SLOT));
    }

    @Test
    void aHybridSlotNeverSwitchesItsWeaponFamily() {
        ShipVariantAPI variant = ship(0, Map.of(HYBRID_LEFT, weapons.autocannon, HYBRID_RIGHT, weapons.autocannon, KEEL_SLOT, weapons.autocannon));

        new Loop(variant, 10f).palette(weapons.blaster, weapons.tacticalBeam).build().run();

        for (String slotId : variant.getFittedWeaponSlots()) {
            assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(slotId), slotId);
        }
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(HYBRID_LEFT));
    }

    @Test
    void aMirroredPairIsDownsizedTogether() {
        ShipVariantAPI variant = ship(0, Map.of(MEDIUM_LEFT, weapons.autocannon, MEDIUM_RIGHT, weapons.autocannon, BOW_LEFT, weapons.autocannon,
                BOW_RIGHT, weapons.autocannon));

        assertTrue(new Loop(variant, 100f).palette(weapons.lightAutocannon).build().lightenOneIfOver());

        assertEquals(weapons.lightAutocannon.getWeaponId(), variant.getWeaponId(BOW_LEFT));
        assertEquals(weapons.lightAutocannon.getWeaponId(), variant.getWeaponId(BOW_RIGHT));
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(MEDIUM_LEFT));
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(MEDIUM_RIGHT));
    }

    @Test
    void aMixedPairIsJudgedByItsTotalCostAndFlux() {
        ShipVariantAPI variant = ship(0, Map.of(MEDIUM_LEFT, weapons.autocannon, MEDIUM_RIGHT, weapons.heavyMauler));

        assertTrue(new Loop(variant, 50f).palette(weapons.autocannon).build().lightenOneIfOver());

        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(MEDIUM_LEFT));
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(MEDIUM_RIGHT));
    }

    @Test
    void aMixedPairHoldingTheLastFocusWeaponIsNotEmptied() {
        ShipVariantAPI variant = ship(0, Map.of(HYBRID_LEFT, weapons.autocannon, HYBRID_RIGHT, weapons.blaster, MISSILE_SLOT, weapons.swarmer));

        assertFalse(new Loop(variant, 10f).palette(weapons.lightAutocannon).build().lightenOneIfOver());

        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(HYBRID_LEFT));
        assertEquals(weapons.blaster.getWeaponId(), variant.getWeaponId(HYBRID_RIGHT));
    }

    @Test
    void anAsymmetricShipActsOnOneSlotAtATime() {
        ShipVariantAPI variant = ship(0, Map.of(MEDIUM_LEFT, weapons.autocannon, MEDIUM_RIGHT, weapons.autocannon, BOW_LEFT, weapons.autocannon,
                BOW_RIGHT, weapons.autocannon));

        assertTrue(new Loop(variant, 100f).palette(weapons.lightAutocannon).mirrorless().build().lightenOneIfOver());

        assertEquals(weapons.lightAutocannon.getWeaponId(), variant.getWeaponId(BOW_LEFT));
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(BOW_RIGHT));
    }

    @Test
    void theGroupRuleCountsAMissileAsASecondWeaponGroupLikeALaser() {
        ShipVariantAPI withLaser = ship(0, Map.of(ENERGY_LEFT, weapons.blaster, ENERGY_RIGHT, weapons.blaster, STRAY_SLOT, weapons.cheapBeam));
        ShipVariantAPI withMissile = ship(0, Map.of(ENERGY_LEFT, weapons.blaster, ENERGY_RIGHT, weapons.blaster, MISSILE_SLOT, weapons.swarmer));
        ShipVariantAPI alone = ship(0, Map.of(ENERGY_LEFT, weapons.blaster, ENERGY_RIGHT, weapons.blaster));

        List<NpcFluxLoop.Reading> laserCandidates = new Loop(withLaser, 60f).build().candidates();
        List<NpcFluxLoop.Reading> missileCandidates = new Loop(withMissile, 52f).build().candidates();

        assertEquals(List.of(ENERGY_LEFT, ENERGY_RIGHT), laserCandidates.stream().flatMap(reading -> reading.unit().slotIds().stream()).toList());
        assertEquals(List.of(ENERGY_LEFT, ENERGY_RIGHT), missileCandidates.stream().flatMap(reading -> reading.unit().slotIds().stream()).toList());
        assertEquals(List.of(), new Loop(alone, 52f).build().candidates());
    }

    @Test
    void theGroupRuleLeavesAShipWellWithinItsBandAlone() {
        ShipVariantAPI variant = ship(0, Map.of(ENERGY_LEFT, weapons.blaster, ENERGY_RIGHT, weapons.blaster, MISSILE_SLOT, weapons.swarmer));

        assertEquals(List.of(), new Loop(variant, 80f).build().candidates());
    }

    @Test
    void aDominatingFocusGunWithinItsBandIsLeftAlone() {
        ShipVariantAPI variant = ship(0, Map.of(MEDIUM_LEFT, weapons.autocannon, MEDIUM_RIGHT, weapons.autocannon, SUPPLEMENT_SLOT, weapons.blaster));

        assertEquals(List.of(), new Loop(variant, 120f).build().candidates());
    }

    @Test
    void factionFleetsDownsizeAStrayWhileEliteFleetsClearIt() {
        ShipVariantAPI factionShip = mixedLineShip(0);
        ShipVariantAPI eliteShip = mixedLineShip(0);

        assertTrue(new Loop(factionShip, 40f).palette(weapons.cheapBeam).build().lightenOneIfOver());
        assertTrue(new Loop(eliteShip, 40f).palette(weapons.cheapBeam).quality(NpcBuildQuality.UNCAPPED).build().lightenOneIfOver());

        assertEquals(weapons.cheapBeam.getWeaponId(), factionShip.getWeaponId(STRAY_SLOT));
        assertNull(eliteShip.getWeaponId(STRAY_SLOT));
    }

    @Test
    void freedOrdnanceGoesIntoVents() {
        ShipVariantAPI variant = mixedLineShip(0);

        int unspentOp = new Loop(variant, 100f).build().run();

        assertNull(variant.getWeaponId(STRAY_SLOT));
        assertEquals(Math.round(weapons.tacticalBeam.getOrdnancePointCost(null, null)), variant.getNumFluxVents());
        assertEquals(0, variant.getNumFluxCapacitors());
        assertEquals(0, unspentOp);
    }

    @Test
    void ordnanceTheTreeTakesIsNotSpentOnVents() {
        ShipVariantAPI variant = mixedLineShip(0);

        new Loop(variant, 100f).reserving(2).build().run();

        assertEquals(Math.round(weapons.tacticalBeam.getOrdnancePointCost(null, null)) - 2, variant.getNumFluxVents());
    }

    @Test
    void spareOrdnanceFillsVentsToTheirCapBeforeCapacitorsWithoutMovingExistingOnes() {
        ShipVariantAPI variant = mixedLineShip(50);
        variant.setNumFluxVents(5);
        variant.setNumFluxCapacitors(0);

        int unspentOp = new Loop(variant, 1000f).build().run();

        assertEquals(20, variant.getNumFluxVents());
        assertEquals(20, variant.getNumFluxCapacitors());
        assertEquals(10, unspentOp);
    }

    @Test
    void anOverBudgetShipLosesVentsThenCapacitors() {
        ShipVariantAPI overBudget = mixedLineShip(3);
        overBudget.setNumFluxVents(5);
        overBudget.setNumFluxCapacitors(5);

        new Loop(overBudget, 1000f).build().run();

        assertEquals(0, overBudget.getNumFluxVents());
        assertEquals(3, overBudget.getNumFluxCapacitors());
        assertEquals(5, overBudget.getFittedWeaponSlots().size());
    }

    @Test
    void aShipStillOverBudgetWithoutVentsAndCapacitorsDropsWeapons() {
        ShipVariantAPI variant = mixedLineShip(0);
        variant.setNumFluxVents(2);

        new Loop(variant, 1000f).reserving(6).build().run();

        assertEquals(0, variant.getNumFluxCapacitors());
        assertNull(variant.getWeaponId(STRAY_SLOT));
        assertEquals(4, variant.getFittedWeaponSlots().size());
        assertTrue(new NpcFluxWeapons.HullOrdnance().spareOrdnance(variant) - 6 >= 0f);
    }

    @Test
    void aShipStillOverBudgetKeepsItsWantedPointDefenseAndItsLastFocusWeaponOnceItsVentsAndCapacitorsAreGone() {
        ShipVariantAPI variant = ship(0, Map.of(KEEL_SLOT, weapons.autocannon, POINT_DEFENSE_SLOT, weapons.pointDefenseLaser));
        variant.setNumFluxVents(2);
        variant.setNumFluxCapacitors(1);

        new Loop(variant, 1000f).reserving(20).build().run();

        assertEquals(0, variant.getNumFluxVents());
        assertEquals(0, variant.getNumFluxCapacitors());
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(KEEL_SLOT));
        assertEquals(weapons.pointDefenseLaser.getWeaponId(), variant.getWeaponId(POINT_DEFENSE_SLOT));
    }

    @Test
    void aShipStillOverBudgetNeverEmptiesASlotItsAuditSwapped() {
        ShipVariantAPI variant = ship(0, Map.of(KEEL_SLOT, weapons.autocannon, STRAY_SLOT, weapons.tacticalBeam));
        variant.setNumFluxVents(2);

        auditSwappedLoop(variant, 20, STRAY_SLOT).run();

        assertEquals(weapons.tacticalBeam.getWeaponId(), variant.getWeaponId(STRAY_SLOT));
        assertEquals(weapons.autocannon.getWeaponId(), variant.getWeaponId(KEEL_SLOT));
        assertEquals(0, variant.getNumFluxVents());
        assertTrue(new NpcFluxWeapons.HullOrdnance().spareOrdnance(variant) >= 0f);
    }

    @Test
    void aShipOverItsHullOrdnanceDropsWantedPointDefenseThenAuditSwapsButKeepsItsLastFocusWeaponEvenOverItsOrdnance() {
        Map<String, WeaponSpecAPI> protectedWeapons = Map.of(KEEL_SLOT, weapons.autocannon, POINT_DEFENSE_SLOT, weapons.pointDefenseLaser,
                STRAY_SLOT, weapons.tacticalBeam);
        ShipVariantAPI slightlyOver = ship(-2, protectedWeapons);
        ShipVariantAPI farOver = ship(-8, protectedWeapons);
        ShipVariantAPI overEvenWithOneWeapon = ship(-15, protectedWeapons);

        auditSwappedLoop(slightlyOver, 0, STRAY_SLOT).run();
        auditSwappedLoop(farOver, 0, STRAY_SLOT).run();
        auditSwappedLoop(overEvenWithOneWeapon, 0, STRAY_SLOT).run();

        assertNull(slightlyOver.getWeaponId(POINT_DEFENSE_SLOT));
        assertEquals(weapons.tacticalBeam.getWeaponId(), slightlyOver.getWeaponId(STRAY_SLOT));
        assertEquals(weapons.autocannon.getWeaponId(), slightlyOver.getWeaponId(KEEL_SLOT));
        assertNull(farOver.getWeaponId(POINT_DEFENSE_SLOT));
        assertNull(farOver.getWeaponId(STRAY_SLOT));
        assertEquals(weapons.autocannon.getWeaponId(), farOver.getWeaponId(KEEL_SLOT));
        assertEquals(List.of(KEEL_SLOT), overEvenWithOneWeapon.getFittedWeaponSlots());
        assertEquals(weapons.autocannon.getWeaponId(), overEvenWithOneWeapon.getWeaponId(KEEL_SLOT));
        assertTrue(new NpcFluxWeapons.HullOrdnance().spareOrdnance(overEvenWithOneWeapon) < 0f);
        for (ShipVariantAPI trimmed : List.of(slightlyOver, farOver)) {
            assertTrue(new NpcFluxWeapons.HullOrdnance().spareOrdnance(trimmed) >= 0f);
        }
    }

    @Test
    void aShipWithoutAFocusWeaponOverItsHullOrdnanceKeepsItsLastWeapon() {
        ShipVariantAPI variant = ship(-15, Map.of(POINT_DEFENSE_SLOT, weapons.pointDefenseLaser, STRAY_SLOT, weapons.tacticalBeam));

        auditSwappedLoop(variant, 0, STRAY_SLOT).run();

        assertEquals(1, variant.getFittedWeaponSlots().size(), variant.getFittedWeaponSlots().toString());
    }

    private NpcFluxLoop auditSwappedLoop(ShipVariantAPI variant, int reservedOp, String swappedSlotId) {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getFluxDissipation().setBaseValue(1000f);
        NpcFluxMeter meter = new NpcFluxMeter(stats.getFluxDissipation(), DISSIPATION_PER_VENT, 1f, NpcFluxCosts.UNCHANGED);
        NpcFluxJudge judge = NpcFluxJudge.of(LINE_JOB, NpcWeaponProfiles.fittedWeaponIds(variant), Set.of(NpcWeaponFamily.BALLISTIC),
                NpcBuildQuality.FACTION, false);
        NpcFluxLoop.Setup setup = new NpcFluxLoop.Setup(judge, meter, new NpcFluxBand(STEADY_BAND), new NpcFluxWeapons.HullOrdnance(), List.of(),
                false, reservedOp, Set.of(swappedSlotId));
        return new NpcFluxLoop(variant, NpcFluxUnit.of(variant, false), NpcFluxUnit.builtInWeapons(variant), setup);
    }

    @Test
    void phaseShipsFillCapacitorsFirst() {
        ShipVariantAPI variant = mixedLineShip(25);

        new Loop(variant, 1000f).phase().build().run();

        assertEquals(20, variant.getNumFluxCapacitors());
        assertEquals(5, variant.getNumFluxVents());
    }

    @Test
    void aPhaseShipOverItsBandTurnsCapacitorsIntoVentsBeforeLosingWeapons() {
        ShipVariantAPI fitted = mixedLineShip(10);
        fitted.setNumFluxCapacitors(10);

        new Loop(fitted, 40f).phase().build().run();

        assertEquals(10, fitted.getNumFluxVents());
        assertEquals(0, fitted.getNumFluxCapacitors());
        assertEquals(5, fitted.getFittedWeaponSlots().size());
    }

    @Test
    void aPhaseShipWithinItsBandKeepsItsCapacitors() {
        ShipVariantAPI variant = mixedLineShip(10);
        variant.setNumFluxCapacitors(10);

        new Loop(variant, 200f).phase().build().run();

        assertEquals(10, variant.getNumFluxCapacitors());
        assertEquals(0, variant.getNumFluxVents());
    }

    @Test
    void aPhaseShipKeepsTheGunsItsFluxBarCarriesThroughAFiringWindow() {
        ShipVariantAPI variant = mixedLineShip(0);

        new Loop(variant, 100f).cloaking(capacityCarrying(70f), CLOAK).build().run();

        assertEquals(5, variant.getFittedWeaponSlots().size());
    }

    @Test
    void aPhaseShipLosesTheGunsItsFluxBarCannotCarryAndSpendsTheirOrdnanceOnCapacitors() {
        ShipVariantAPI variant = mixedLineShip(0);

        new Loop(variant, 100f).cloaking(capacityCarrying(20f), CLOAK).build().run();

        float carriedByCapacitors = variant.getNumFluxCapacitors() * FLUX_PER_CAPACITOR / NpcFluxBand.PHASE_FIRING_WINDOW_SECONDS;
        assertEquals(4, variant.getFittedWeaponSlots().size());
        assertEquals(Math.round(weapons.tacticalBeam.getOrdnancePointCost(null, null)), variant.getNumFluxCapacitors());
        assertTrue(weaponFlux(variant) <= 120f + carriedByCapacitors, () -> String.valueOf(weaponFlux(variant)));
    }

    @Test
    void aPhaseShipOverItsBudgetKeepsCapacitorsThatCarryMoreFluxThanVents() {
        ShipVariantAPI fitted = mixedLineShip(10);
        fitted.setNumFluxCapacitors(10);
        float carriedByCapacitors = 10 * FLUX_PER_CAPACITOR / NpcFluxBand.PHASE_FIRING_WINDOW_SECONDS;

        new Loop(fitted, 40f).cloaking(capacityCarrying(100f - carriedByCapacitors), CLOAK).build().run();

        assertEquals(0, fitted.getNumFluxVents());
        assertEquals(10 + Math.round(weapons.tacticalBeam.getOrdnancePointCost(null, null)), fitted.getNumFluxCapacitors());
        assertEquals(4, fitted.getFittedWeaponSlots().size());
    }

    @Test
    void aPhaseShipOverItsBudgetTradesVentsForCapacitorsThatCarryMoreFlux() {
        ShipVariantAPI fitted = mixedLineShip(0);
        fitted.setNumFluxVents(10);

        new Loop(fitted, 10f).cloaking(capacityCarrying(0f), CLOAK).build().run();

        float carriedByCapacitors = fitted.getNumFluxCapacitors() * FLUX_PER_CAPACITOR / NpcFluxBand.PHASE_FIRING_WINDOW_SECONDS;
        assertEquals(0, fitted.getNumFluxVents());
        assertTrue(fitted.getNumFluxCapacitors() >= 10, () -> String.valueOf(fitted.getNumFluxCapacitors()));
        assertTrue(weaponFlux(fitted) <= 10f + carriedByCapacitors, () -> String.valueOf(weaponFlux(fitted)));
    }

    private static float capacityCarrying(float fluxAboveDissipation) {
        return CLOAK.activationCost() + CLOAK.upkeepPerSecond() * NpcFluxBand.CLOAK_UPKEEP_RESERVE_SECONDS
                + fluxAboveDissipation * NpcFluxBand.PHASE_FIRING_WINDOW_SECONDS;
    }

    @Test
    void phaseShipsValueBurstAtLeastAsMuchAsStrikeShips() {
        NpcFluxJudge lineJudge = NpcFluxJudge.of(LINE_JOB, List.of(), Set.of(), NpcBuildQuality.FACTION, false);
        NpcFluxJudge phaseJudge = NpcFluxJudge.of(LINE_JOB, List.of(), Set.of(), NpcBuildQuality.FACTION, true);

        assertTrue(lineJudge.wanted().score(NpcWeaponAxis.BURST) < NpcJobs.PHASE_BURST_WANT);
        assertEquals(NpcJobs.PHASE_BURST_WANT, phaseJudge.wanted().score(NpcWeaponAxis.BURST), 0.0001f);
        assertEquals(lineJudge.wanted().score(NpcWeaponAxis.SHIELD_PRESSURE), phaseJudge.wanted().score(NpcWeaponAxis.SHIELD_PRESSURE), 0.0001f);
    }

    @Test
    void theMountWeightFloorStopsTheLoop() {
        ShipVariantAPI variant = ship(0, Map.of(KEEL_SLOT, weapons.autocannon, SUPPLEMENT_SLOT, weapons.blaster, STRAY_SLOT, weapons.tacticalBeam));
        NpcFluxLoop fluxLoop = new Loop(variant, 1f).build();

        assertTrue(fluxLoop.lightenOneIfOver());
        assertFalse(fluxLoop.lightenOneIfOver());
        assertEquals(weapons.blaster.getWeaponId(), variant.getWeaponId(SUPPLEMENT_SLOT));
    }
}
