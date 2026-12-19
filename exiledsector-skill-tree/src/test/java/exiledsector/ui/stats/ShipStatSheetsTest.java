package exiledsector.ui.stats;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.SocketedItem;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.effects.ResolvedTree;
import exiledsector.effects.StatSheetTreeFixture;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestStats;
import exiledsector.ui.stats.ShipStatSheet.Combine;
import exiledsector.ui.stats.ShipStatSheet.Detail;
import exiledsector.ui.stats.ShipStatSheet.Section;
import exiledsector.ui.stats.ShipStatSheet.SourceLine;
import exiledsector.ui.stats.ShipStatSheet.Trend;
import exiledsector.ui.stats.ShipStatSheet.ValueRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShipStatSheetsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private MutableShipStatsAPI stats;
    private ShipHullSpecAPI hullSpec;
    private ShipSkillData data;
    private StatBonus armorBonus;
    private MutableStat energyDamage;
    private MutableStat beamDamage;

    @BeforeEach
    void setUp() {
        game.settings();
        SkillNode root = TestTrees.root("root_1", "Low Tech");
        SkillNode capacitors = TestTrees.node("capacitors_1", TestTrees.type("capacitors", "Capacitor Banks", SkillTier.NOTABLE)
                .effects(List.of(new SkillTypeEffect(FluxSkillEffect.FLUX_CAPACITY_PERCENT, 20f),
                        new SkillTypeEffect(WeaponSkillEffect.MISSILE_RELOAD_PERCENT_PER_MINUTE, 10f))).build(), "root_1");
        data = TestTrees.allocated(root, capacitors);

        stats = TestStats.create();
        stats.getFluxCapacity().setBaseValue(1000f);
        armorBonus = stats.getArmorBonus();
        energyDamage = stats.getEnergyWeaponDamageMult();
        beamDamage = stats.getBeamWeaponDamageMult();
        hullSpec = TestHullSpec.of(HullSize.CRUISER);
        when(hullSpec.getArmorRating()).thenReturn(1000f);
    }

    @Test
    void aStatRowShowsItsValueAndChangeAndNamesTheNodeBehindIt() {
        ShipStatSheet sheet = sheetWithTree(Detail.STANDARD);

        ValueRow maxFlux = row(sheet, StatGroup.FLUX, "Max Flux");
        assertEquals("1200", maxFlux.value());
        assertEquals("+20%", maxFlux.change());
        assertEquals(Trend.BETTER, maxFlux.trend());
        assertEquals(List.of(new SourceLine("Capacitor Banks", Combine.PERCENT, "+20%", true)), maxFlux.breakdown().sources());
        assertTrue(maxFlux.breakdown().nodeIds().contains("capacitors_1"));
    }

    @Test
    void eachSourceIsPlacedInTheColumnOfHowTheEngineCombinesIt() {
        MutableStat fluxCapacity = stats.getFluxCapacity();
        fluxCapacity.modifyMult("overload", 0.9f, "Overload");
        fluxCapacity.modifyFlat("capacitors", 100f, "Capacitors");
        fluxCapacity.modifyPercent("lattice", 20f, "Lattice");
        fluxCapacity.modifyPercent("strain", -5f, "Strain");

        ShipStatSheet.Breakdown breakdown = row(build(null, Detail.STANDARD), StatGroup.FLUX, "Max Flux").breakdown();

        assertEquals(List.of(new SourceLine("Capacitors", Combine.FLAT, "+100", false), new SourceLine("Lattice", Combine.PERCENT, "+20%", false),
                new SourceLine("Strain", Combine.PERCENT, "-5%", false), new SourceLine("Overload", Combine.MULTI, "-10%", false)), breakdown.sources());
        assertEquals("Final value: 1125", breakdown.result());
    }

    @Test
    void theTreesPooledMultiplierIsOneMultiRowNamingEveryNode() {
        SkillNode cells = TestTrees.node("cells_1", TestTrees.typeWithEffect("cells", "Overcharged Cells", SkillTier.SMALL,
                FluxSkillEffect.FLUX_CAPACITY_MULT, 10f), "root_1");
        SkillNode lattice = TestTrees.node("lattice_1", TestTrees.typeWithEffect("lattice", "Hardened Lattice", SkillTier.SMALL,
                FluxSkillEffect.FLUX_CAPACITY_MULT, 10f), "root_1");
        ShipTrees.allocate(data, cells, 0);
        ShipTrees.allocate(data, lattice, 0);

        ValueRow maxFlux = row(sheetWithTree(Detail.STANDARD), StatGroup.FLUX, "Max Flux");

        List<SourceLine> multi = maxFlux.breakdown().sources().stream().filter(line -> line.combine() == Combine.MULTI).toList();
        assertEquals(List.of(new SourceLine("Overcharged Cells, Hardened Lattice", Combine.MULTI, "+21%", true)), multi);
        assertEquals("1452", maxFlux.value());
    }

    @Test
    void percentsOnASecondScaledStatGoInTheMultiColumn() {
        stats.getShieldAbsorptionMult().modifyPercent("absorb", -10f, "Absorb");
        stats.getShieldDamageTakenMult().modifyPercent("harden", -20f, "Harden");
        stats.getShieldDamageTakenMult().modifyPercent("brace", -10f, "Brace");
        when(hullSpec.getShieldType()).thenReturn(ShieldAPI.ShieldType.FRONT);
        when(hullSpec.getShieldSpec()).thenReturn(mock(ShipHullSpecAPI.ShieldSpecAPI.class));
        when(hullSpec.getBaseShieldFluxPerDamageAbsorbed()).thenReturn(1f);

        ShipStatSheet.Breakdown breakdown = row(build(null, Detail.STANDARD), StatGroup.SHIELDS, "Shield Flux/Damage").breakdown();

        assertEquals(List.of(new SourceLine("Absorb", Combine.PERCENT, "-10%", false), new SourceLine("Brace, Harden", Combine.MULTI, "-30%", false)),
                breakdown.sources());
    }

    @Test
    void effectsAStatRowAlreadyShowsAreNotRepeatedAsLines() {
        ShipStatSheet sheet = sheetWithTree(Detail.STANDARD);

        Section flux = section(sheet, StatGroup.FLUX);
        String capacityLine = FluxSkillEffect.FLUX_CAPACITY_PERCENT.description(20f).plain();
        assertTrue(flux.effects().stream().noneMatch(row -> row.line().plain().equals(capacityLine)));
    }

    @Test
    void effectsNoStatRowShowsAppearAsLinesInTheirPartsGroup() {
        ShipStatSheet sheet = sheetWithTree(Detail.STANDARD);

        String reloadLine = WeaponSkillEffect.MISSILE_RELOAD_PERCENT_PER_MINUTE.description(10f).plain();
        ShipStatSheet.EffectRow reload = section(sheet, StatGroup.WEAPONS).effects().stream()
                .filter(row -> row.line().plain().equals(reloadLine)).findFirst().orElseThrow();
        assertEquals(List.of("Capacitor Banks"), reload.breakdown().sources().stream().map(SourceLine::source).toList());
        assertTrue(reload.breakdown().nodeIds().contains("capacitors_1"));
    }

    @Test
    void theStandardDetailKeepsCoreRowsNothingChanges() {
        ValueRow armor = row(build(null, Detail.STANDARD), StatGroup.DURABILITY, "Armor");
        assertEquals("1000", armor.value());
        assertEquals("", armor.change());
        assertEquals(Trend.NEUTRAL, armor.trend());
    }

    @Test
    void modifiersFromOutsideTheTreeAreNamedFromTheirDescription() {
        armorBonus.modifyFlat("heavyarmor", 500f, "Heavy Armor");

        ValueRow armor = row(build(null, Detail.STANDARD), StatGroup.DURABILITY, "Armor");

        assertEquals("1500", armor.value());
        assertEquals("+50%", armor.change());
        assertEquals(List.of(new SourceLine("Heavy Armor", Combine.FLAT, "+500", false)), armor.breakdown().sources());
        assertTrue(armor.breakdown().nodeIds().isEmpty());
    }

    @Test
    void theWeaponGridOnlyAddsTheBeamColumnWhenABeamStatChanges() {
        energyDamage.modifyPercent("energyMod", 10f);

        ShipStatSheet.Grid weapons = section(build(null, Detail.STANDARD), StatGroup.WEAPONS).grids().get(0);
        assertEquals(List.of("Ballistic", "Energy", "Missile"), weapons.columns());
        assertEquals("Damage", weapons.rows().get(0).label());
        assertEquals("+10%", weapons.rows().get(0).cells().get(1).text());
        assertEquals("0%", weapons.rows().get(0).cells().get(0).text());

        beamDamage.modifyPercent("beamMod", 5f);

        ShipStatSheet.Grid withBeams = section(build(null, Detail.STANDARD), StatGroup.WEAPONS).grids().get(0);
        assertEquals(List.of("Ballistic", "Energy", "Missile", "Beam"), withBeams.columns());
        assertEquals("+5%", withBeams.rows().get(0).cells().get(3).text());
    }

    @Test
    void theAllProjectileSpeedMultiplierScalesTheBallisticAndEnergyCellsButNotMissiles() {
        stats.getProjectileSpeedMult().modifyMult("ugh_magnetobarrels", 2f, "Magneto Turbo Barrels");
        stats.getBallisticProjectileSpeedMult().modifyPercent("rangefinder", 10f, "Rangefinder");

        ShipStatSheet.Grid weapons = section(build(null, Detail.STANDARD), StatGroup.WEAPONS).grids().get(0);
        ShipStatSheet.GridRow projectileSpeed = weapons.rows().stream().filter(row -> row.label().equals("Projectile Speed")).findFirst().orElseThrow();

        assertEquals("+120%", projectileSpeed.cells().get(0).text());
        assertEquals("+100%", projectileSpeed.cells().get(1).text());
        assertEquals("0%", projectileSpeed.cells().get(2).text());
        assertEquals(List.of(new SourceLine("Rangefinder", Combine.PERCENT, "+10%", false),
                new SourceLine("Magneto Turbo Barrels", Combine.MULTI, "+100%", false)), projectileSpeed.cells().get(0).breakdown().sources());
    }

    @Test
    void temporaryNodesAppliedToTheShipAreNamedAsTreeSources() {
        SkillNode surge = TestTrees.node("surge_1", TestTrees.type("surge", "Opening Surge", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(FluxSkillEffect.FLUX_CAPACITY_FLAT, 100f))).temporaryAfterDeploymentSeconds(30f).build(),
                "root_1");
        ShipTrees.allocate(data, surge, 0);

        ValueRow maxFlux = row(sheetWithTree(Detail.STANDARD), StatGroup.FLUX, "Max Flux");

        assertTrue(maxFlux.breakdown().sources().contains(new SourceLine("Opening Surge", Combine.FLAT, "+100", true)));
        assertTrue(maxFlux.breakdown().nodeIds().contains("surge_1"));
    }

    @Test
    void aParentEffectsBreakdownNamesTheNodesBehindTheEffectsShownInItsLine() {
        SkillNode frenzy = TestTrees.node("frenzy_1", TestTrees.typeWithEffect("frenzy", "Blood in the Water", SkillTier.NOTABLE,
                AuraSkillEffect.PIRATE_FRENZY_ON_NEARBY_DESTRUCTION_RANGE_FLAT, 1000f), "root_1");
        SkillNode frenzyTraining = TestTrees.node("frenzy_training_1", TestTrees.typeWithEffect("frenzy_training", "Frenzy Drills", SkillTier.SMALL,
                WeaponSkillEffect.PIRATE_FRENZY_SECONDS_FLAT, 5f), "root_1");
        ShipTrees.allocate(data, frenzy, 0);
        ShipTrees.allocate(data, frenzyTraining, 0);

        ShipStatSheet.Breakdown breakdown = build(StatSheetTreeFixture.resolve(data, HullSize.CRUISER), Detail.STANDARD).sections().stream()
                .flatMap(section -> section.effects().stream())
                .map(ShipStatSheet.EffectRow::breakdown)
                .filter(rowBreakdown -> rowBreakdown.nodeIds().contains("frenzy_1"))
                .findFirst().orElseThrow();

        assertEquals(List.of(new SourceLine("Blood in the Water", Combine.OTHER, "+1000", true),
                new SourceLine("Frenzy Drills", Combine.FLAT, "+5", true)), breakdown.sources());
        assertTrue(breakdown.nodeIds().contains("frenzy_training_1"));
    }

    @Test
    void aShieldFromAHullItemShowsTheShieldRowsOnAShieldlessHull() {
        assertNull(findSection(build(StatSheetTreeFixture.resolve(data, HullSize.CRUISER), Detail.STANDARD), StatGroup.SHIELDS));

        ResolvedTree resolvedTree = StatSheetTreeFixture.resolve(data, HullSize.CRUISER,
                List.of(hullItem(new SkillTypeEffect(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, 1f))));
        ShipStatSheet sheet = build(resolvedTree, Detail.STANDARD);

        assertEquals("Front", row(sheet, StatGroup.SHIELDS, "Shield Type").value());
        assertEquals(String.valueOf((int) ShieldSkillEffect.MAKESHIFT_SHIELD_ARC), row(sheet, StatGroup.SHIELDS, "Shield Arc").value());
    }

    @Test
    void aFixedShieldArcReplacesTheArcTheBonusesWouldGive() {
        stats.getShieldArcBonus().modifyPercent("extendedshieldemitter", 50f, "Extended Shields");
        ShipHullSpecAPI.ShieldSpecAPI shieldSpec = mock(ShipHullSpecAPI.ShieldSpecAPI.class);
        when(shieldSpec.getArc()).thenReturn(120f);
        when(hullSpec.getShieldType()).thenReturn(ShieldAPI.ShieldType.FRONT);
        when(hullSpec.getShieldSpec()).thenReturn(shieldSpec);
        ResolvedTree resolvedTree = StatSheetTreeFixture.resolve(data, HullSize.CRUISER,
                List.of(hullItem(new SkillTypeEffect(ShieldSkillEffect.SHIELD_ARC_FIXED, 60f))));

        ValueRow arc = row(build(resolvedTree, Detail.STANDARD), StatGroup.SHIELDS, "Shield Arc");

        assertEquals("60", arc.value());
        assertEquals("-50%", arc.change());
        assertEquals(Trend.WORSE, arc.trend());
        assertEquals(List.of(new SourceLine(StatSheetTreeFixture.OTHER_SOURCE_NAME, Combine.OTHER, "60", true)), arc.breakdown().sources());
        assertEquals("180", row(build(null, Detail.STANDARD), StatGroup.SHIELDS, "Shield Arc").value());
    }

    @Test
    void sheetsWithoutStatsAreEmpty() {
        ShipStatSheet sheet = ShipStatSheets.build(new ShipStatSheets.Input(null, hullSpec, data, null, null, Detail.FULL));

        assertTrue(sheet.isEmpty());
        assertFalse(build(null, Detail.FULL).isEmpty());
    }

    private ShipStatSheet sheetWithTree(Detail detail) {
        ResolvedTree resolvedTree = StatSheetTreeFixture.resolve(data, HullSize.CRUISER);
        StatSheetTreeFixture.apply(resolvedTree, stats);
        return build(resolvedTree, detail);
    }

    private ShipStatSheet build(ResolvedTree resolvedTree, Detail detail) {
        return ShipStatSheets.build(new ShipStatSheets.Input(stats, hullSpec, data, resolvedTree, null, detail));
    }

    private record SectionItemSlot(String slotId) implements SocketedItem {
        @Override
        public Category category() {
            return Category.SECTION_ITEM;
        }
    }

    private static EffectContribution hullItem(SkillTypeEffect effect) {
        return new EffectContribution(new SectionItemSlot("hull_slot"), "exiledSector_hullItem_hull_slot_", List.of(effect), null, null, false, false);
    }

    private static Section findSection(ShipStatSheet sheet, StatGroup group) {
        return sheet.sections().stream().filter(section -> section.group() == group).findFirst().orElse(null);
    }

    private static Section section(ShipStatSheet sheet, StatGroup group) {
        Section section = findSection(sheet, group);
        assertTrue(section != null, "missing section " + group);
        return section;
    }

    private static ValueRow row(ShipStatSheet sheet, StatGroup group, String label) {
        return section(sheet, group).values().stream().filter(row -> row.label().equals(label)).findFirst().orElseThrow();
    }
}
