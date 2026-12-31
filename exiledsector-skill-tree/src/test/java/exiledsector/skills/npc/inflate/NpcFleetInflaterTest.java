package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.TestCsv;
import exiledsector.compat.VariantsLibCompat;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcPlanRows;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static exiledsector.skills.npc.inflate.NpcTestWeapons.LONG_RANGE;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.SHORT_RANGE;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.available;
import static exiledsector.skills.npc.inflate.NpcTestWeapons.weapon;
import static exiledsector.testkit.TestWeaponSlot.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcFleetInflaterTest {

    private static final String FLUX_COIL_ADJUNCT = "fluxcoil";
    private static final String MODULE_MOD = "module_mod";
    private static final int MIRRORED_HULL_OP = 100;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI cheapGun = weapon("cheap_gun", SHORT_RANGE, 4);
    private final WeaponSpecAPI longGun = weapon("long_gun", LONG_RANGE, 9);
    private final List<AvailableWeapon> vanillaPalette = List.of(available(cheapGun), available(longGun));

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, new JSONArray("["
                + "{\"role\": \"brawler\", \"focus\": \"close_range:2\", \"fit\": \"small_hull:1\"},"
                + "{\"role\": \"artillery\", \"focus\": \"long_range:2\", \"fit\": \"small_hull:1\"}]"));
        NpcRoles.load();
    }

    private static final class FittedShip {
        private List<String> offeredHullMods;
        private boolean playerCampaignRefit;
        private boolean mayAddOfferedMod;
        private boolean mayAddFluxCoil;
        private boolean moduleMayAddModuleMod;
        private boolean mainHullMayAddModuleMod;
        private List<AvailableWeapon> palette;
        private boolean safetyOverrides;
        private boolean eliteModifiersPicked;
    }

    private final class AutofittingInflater extends NpcFleetInflater {

        private final Function<FleetMemberAPI, ShipVariantAPI> autofit;
        private final Map<String, FittedShip> fittedShips = new HashMap<>();

        AutofittingInflater(Function<FleetMemberAPI, ShipVariantAPI> autofit) {
            super(new DefaultFleetInflaterParams());
            this.autofit = autofit;
        }

        @Override
        protected void fitMembers(CampaignFleetAPI fleet) {
            for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
                currMember = member;
                currVariant = TestVariant.variant().hullSpec(member.getHullSpec()).build();
                weapons = vanillaPalette;
                FittedShip fittedShip = new FittedShip();
                fittedShip.offeredHullMods = getAvailableHullmods();
                fittedShip.playerCampaignRefit = isPlayerCampaignRefit();
                fittedShip.moduleMayAddModuleMod = canAddRemoveHullmodInPlayerCampaignRefit(MODULE_MOD);
                syncUIWithVariant(currVariant);
                fittedShip.safetyOverrides = currVariant.hasHullMod(HullMods.SAFETYOVERRIDES);
                fittedShip.eliteModifiersPicked = NpcEliteShips.of(fleet.getMemoryWithoutUpdate(), member.getId()) != NpcEliteModifiers.NONE;
                fittedShip.mainHullMayAddModuleMod = canAddRemoveHullmodInPlayerCampaignRefit(MODULE_MOD);
                fittedShip.mayAddOfferedMod = canAddRemoveHullmodInPlayerCampaignRefit(HullMods.HEAVYARMOR);
                fittedShip.mayAddFluxCoil = canAddRemoveHullmodInPlayerCampaignRefit(FLUX_COIL_ADJUNCT);
                fittedShip.palette = getAvailableWeapons();
                fittedShips.put(member.getId(), fittedShip);
                member.setVariant(autofit.apply(member), false, true);
            }
            currMember = null;
            currVariant = null;
        }

        FittedShip fitOf(String memberId) {
            return fittedShips.get(memberId);
        }
    }

    private static ShipHullSpecAPI mirroredHull() {
        return TestHullSpec.hullSpec().ordnancePoints(MIRRORED_HULL_OP).builtInMods("built_in_mod")
                .weaponSlots(slot("left").at(0f, 20f).build(), slot("right").at(0f, -20f).build()).build();
    }

    private ShipVariantAPI template(ShipHullSpecAPI hull) {
        ShipVariantAPI template = TestVariant.variant().hullSpec(hull).mods(HullMods.HEAVYARMOR, "modded_unmapped", SkillTreeHullMod.ID)
                .weapon("left", cheapGun).weapon("right", cheapGun).build();
        template.addPermaMod("perma_mod", false);
        template.addPermaMod("s_mod", true);
        return template;
    }

    private ShipVariantAPI unevenFit(ShipHullSpecAPI hull) {
        return TestVariant.variant().hullSpec(hull).weapon("left", longGun).weapon("right", cheapGun).build();
    }

    private static FleetMemberAPI member(String memberId, ShipVariantAPI variant) {
        return TestMember.member(memberId).variant(variant).build();
    }

    @Test
    void autofitIsOfferedOnlyTheTemplatesOwnRemovableHullMods() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(TestFleet.of(member));

        FittedShip fittedShip = inflater.fitOf("m1");
        assertEquals(List.of(HullMods.HEAVYARMOR, "modded_unmapped", "s_mod"), fittedShip.offeredHullMods);
        assertTrue(fittedShip.playerCampaignRefit);
        assertTrue(fittedShip.mayAddOfferedMod);
        assertFalse(fittedShip.mayAddFluxCoil);
    }

    @Test
    void aFitWithoutTemplateHullModsOffersNothing() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", TestVariant.variant().hullSpec(hull).build());
        AutofittingInflater inflater = new AutofittingInflater(fitted -> TestVariant.variant().hullSpec(hull).build());

        inflater.inflate(TestFleet.of(member));

        assertEquals(List.of(), inflater.fitOf("m1").offeredHullMods);
        assertFalse(inflater.fitOf("m1").mayAddFluxCoil);
    }

    @Test
    void theTemplatesPermanentModsComeBackAfterTheFitButItsSModsAreLeftToAutofitsSModBudget() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(TestFleet.of(member));

        ShipVariantAPI fitted = member.getVariant();
        assertTrue(fitted.getPermaMods().contains("perma_mod"));
        assertFalse(fitted.getSMods().contains("perma_mod"));
        assertFalse(fitted.getSMods().contains("s_mod"));
        assertTrue(fitted.hasHullMod("built_in_mod"));
        assertFalse(fitted.getPermaMods().contains("built_in_mod"));
    }

    @Test
    void aTemplateDModIsLeftToVanillaRatherThanRestored() {
        game.dMods("damaged_mod");
        ShipHullSpecAPI hull = mirroredHull();
        ShipVariantAPI template = template(hull);
        template.addPermaMod("damaged_mod", false);
        FleetMemberAPI member = member("m1", template);

        new AutofittingInflater(fitted -> unevenFit(hull)).inflate(TestFleet.of(member));

        assertFalse(member.getVariant().getPermaMods().contains("damaged_mod"));
        assertTrue(member.getVariant().getPermaMods().contains("perma_mod"));
    }

    @Test
    void moduleHullModsAreOfferedOnlyWhileFittingModulesAndModulePermanentModsRestored() {
        ShipHullSpecAPI hull = mirroredHull();
        ShipVariantAPI moduleTemplate = TestVariant.variant().mods(MODULE_MOD).build();
        moduleTemplate.addPermaMod("module_perma", false);
        ShipVariantAPI template = TestVariant.variant().hullSpec(hull).module("MODULE_1", moduleTemplate).build();
        FleetMemberAPI member = member("m1", template);
        AutofittingInflater inflater = new AutofittingInflater(fitted -> TestVariant.variant().hullSpec(hull)
                .module("MODULE_1", TestVariant.create()).build());

        inflater.inflate(TestFleet.of(member));

        assertEquals(List.of(MODULE_MOD), inflater.fitOf("m1").offeredHullMods);
        assertTrue(inflater.fitOf("m1").moduleMayAddModuleMod);
        assertFalse(inflater.fitOf("m1").mainHullMayAddModuleMod);
        assertTrue(member.getVariant().getModuleVariant("MODULE_1").getPermaMods().contains("module_perma"));
    }

    @Test
    void mirroredSlotsTheTemplateFittedAlikeEndUpAlike() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(TestFleet.of(member));

        assertEquals("cheap_gun", member.getVariant().getWeaponId("left"));
        assertEquals("cheap_gun", member.getVariant().getWeaponId("right"));
    }

    @Test
    void pirateShipsKeepTheirUnevenFit() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(TestFleet.fleet().faction(Factions.PIRATES).members(member).build());

        assertEquals("long_gun", member.getVariant().getWeaponId("left"));
        assertEquals("cheap_gun", member.getVariant().getWeaponId("right"));
    }

    @Test
    void thePaletteFollowsTheStoredJobAndAddsNoWeapon() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        CampaignFleetAPI fleet = TestFleet.of(member);
        Map<String, String> jobs = new HashMap<>(Map.of("m1", "artillery"));
        fleet.getMemoryWithoutUpdate().set(NpcShipJobs.MEMORY_KEY, jobs);
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(fleet);

        List<AvailableWeapon> palette = inflater.fitOf("m1").palette;
        assertSame(longGun, palette.get(0).getSpec());
        assertTrue(vanillaPalette.containsAll(palette));
    }

    @Test
    void eachShipsFitRoleAndJobAreStoredForItsTree() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        CampaignFleetAPI fleet = TestFleet.of(member);

        new AutofittingInflater(fitted -> unevenFit(hull)).inflate(fleet);

        String fitRole = NpcFitRoles.stored(fleet.getMemoryWithoutUpdate(), member);
        assertTrue(List.of("brawler", "artillery").contains(fitRole));
        assertTrue(List.of(NpcShipJobs.LINE, NpcShipJobs.ANCHOR).contains(NpcShipJobs.stored(fleet.getMemoryWithoutUpdate(), member)));
    }

    @Test
    void playerFactionFleetsInflateExactlyLikeVanilla() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        CampaignFleetAPI fleet = TestFleet.fleet().faction(Factions.PLAYER).members(member).build();
        when(fleet.getFaction().isPlayerFaction()).thenReturn(true);
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(fleet);

        FittedShip fittedShip = inflater.fitOf("m1");
        assertNull(fittedShip.offeredHullMods);
        assertFalse(fittedShip.playerCampaignRefit);
        assertTrue(fittedShip.mayAddFluxCoil);
        assertSame(vanillaPalette, fittedShip.palette);
        assertEquals("long_gun", member.getVariant().getWeaponId("left"));
        assertFalse(member.getVariant().getPermaMods().contains("perma_mod"));
    }

    @Test
    void variantsLibNeverAutofitFleetsInflateExactlyLikeVanilla() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        CampaignFleetAPI fleet = TestFleet.of(member);
        fleet.getMemoryWithoutUpdate().set(VariantsLibCompat.NO_AUTOFIT_APPLIED_KEY, true);
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(fleet);

        assertNull(inflater.fitOf("m1").offeredHullMods);
    }

    @Test
    void theInflaterForgetsItsFitStateOnceTheFleetIsInflated() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(TestFleet.of(member));

        assertFalse(inflater.isPlayerCampaignRefit());
        assertTrue(inflater.canAddRemoveHullmodInPlayerCampaignRefit(FLUX_COIL_ADJUNCT));
        assertNull(inflater.getAvailableHullmods());
    }

    @Test
    void aPlannedFleetsShipTakesItsShipBuildsRoleAndJobAndItsBuildaroundsSafetyOverridesAndKeepsTheSlotOnItsFit() throws Exception {
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, new JSONArray("[{\"job\": \"line\", \"burst\": \"0.25\"}]"));
        NpcJobs.load();
        TestTrees.root("root_1", "Root");
        TestTrees.node("safety_overrides_1", TestTrees.registered(TestTrees.type(NpcSafetyOverrides.TYPE_ID, SkillTier.KEYSTONE).build()), "root_1");
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"brawler\", \"main\": \"ballistic\", \"range\": \"close\", \"role\": \"brawler\","
                + " \"job\": \"line\"}]"));
        NpcBuildarounds.register(new JSONArray("[{\"buildaround\": \"overrides\", \"nodes\": \"safety_overrides\","
                + " \"critical_strike_chance\": \"25\"}]"));
        NpcPlanRows.register("[{\"plan\": \"planned_line\", \"slot\": \"brawlers\", \"share\": \"rest\", \"builds\": \"brawler\","
                + " \"buildaround\": \"overrides\"}]");
        TestCsv.serve(game.settings(), NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH, new JSONArray("[{\"plan\": \"planned_line\", \"tech\": \"50\"}]"));
        NpcElitePlans.load();
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));
        CampaignFleetAPI fleet = TestFleet.fleet().faction("planned").members(member).build();
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, "planned_line");
        AutofittingInflater inflater = new AutofittingInflater(fitted -> unevenFit(hull));

        inflater.inflate(fleet);

        assertEquals("brawler", NpcFitRoles.stored(fleet.getMemoryWithoutUpdate(), member));
        assertEquals(NpcShipJobs.LINE, NpcShipJobs.stored(fleet.getMemoryWithoutUpdate(), member));
        assertTrue(inflater.fitOf("m1").safetyOverrides);
        assertTrue(inflater.fitOf("m1").eliteModifiersPicked);
        assertEquals("brawlers", NpcShipSlot.of(member).slotId());
        assertEquals("brawler", NpcShipSlot.of(member).buildId());
        assertEquals("planned_line", NpcShipSlot.planIdOf(member.getVariant()));
    }

    @Test
    void aFleetWithoutAPlanLeavesItsShipsUnslotted() {
        ShipHullSpecAPI hull = mirroredHull();
        FleetMemberAPI member = member("m1", template(hull));

        new AutofittingInflater(fitted -> unevenFit(hull)).inflate(TestFleet.of(member));

        assertNull(NpcShipSlot.of(member));
    }
}
