package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFocusLeanAutofitTest {

    private static final int SEEDS = 60;
    private static final int HULL_MOD_COST = 5;
    private static final List<String> KNOWN_HULL_MODS = List.of(HullMods.HEAVYARMOR, HullMods.REINFORCEDHULL, HullMods.FLUX_COIL,
            HullMods.FLUX_DISTRIBUTOR);
    private static final String GUN_CATEGORY = "kinetic";
    private static final String GUN_CATEGORY_TAG = GUN_CATEGORY + "1";
    private static final String MISSILE_CATEGORY = "missile";
    private static final String MISSILE_CATEGORY_TAG = MISSILE_CATEGORY + "1";
    private static final String CONTESTED_SLOT = "contested";
    private static final List<String> FOCUS_SLOTS = List.of("focus_1", "focus_2", "focus_3");

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI templateCannon = autofitWeapon(TestWeaponSpec.weapon("template_cannon").damageType(DamageType.KINETIC)
            .range(700f).damagePerShot(300f).dps(300f).fluxPerDamage(0.6f), GUN_CATEGORY_TAG);
    private final WeaponSpecAPI templateMissile = autofitWeapon(TestWeaponSpec.weapon("template_missile").type(WeaponType.MISSILE)
            .damageType(DamageType.HIGH_EXPLOSIVE).hints(AIHints.DO_NOT_AIM).range(2000f).ammo(4, 0f).damagePerShot(500f).dps(500f), MISSILE_CATEGORY_TAG);
    private final WeaponSpecAPI paletteCannon = autofitWeapon(TestWeaponSpec.weapon("palette_cannon").damageType(DamageType.KINETIC)
            .range(600f).damagePerShot(40f).dps(80f).fluxPerDamage(1f), GUN_CATEGORY_TAG);
    private final WeaponSpecAPI paletteLaser = autofitWeapon(TestWeaponSpec.weapon("palette_laser").type(WeaponType.ENERGY)
            .damageType(DamageType.ENERGY).range(600f).damagePerShot(30f).dps(60f).fluxPerDamage(1.2f), GUN_CATEGORY_TAG);
    private final WeaponSpecAPI pointDefenseLaser = autofitWeapon(TestWeaponSpec.weapon("palette_pd_laser").type(WeaponType.ENERGY)
            .damageType(DamageType.ENERGY).beam().hints(AIHints.PD).range(400f).turnRate(60f).dps(100f).fluxPerDamage(0.4f), MISSILE_CATEGORY_TAG);
    private final WeaponSpecAPI harpoon = autofitWeapon(TestWeaponSpec.weapon("palette_harpoon").type(WeaponType.MISSILE)
            .damageType(DamageType.HIGH_EXPLOSIVE).hints(AIHints.DO_NOT_AIM).range(2500f).turnRate(30f).ammo(3, 0f).damagePerShot(750f).dps(750f),
            MISSILE_CATEGORY_TAG);

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, new JSONArray("["
                + "{\"role\": \"brawler\", \"focus\": \"close_range:2\", \"fit\": \"small_hull:1\", \"job\": \"line\"},"
                + "{\"role\": \"escort\", \"focus\": \"point_defense:2\", \"fit\": \"small_hull:1\", \"job\": \"escort\"}]"));
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        NpcRoles.load();
        NpcJobs.load();
        NpcAxisTags.load();
        game.weapons(templateCannon, templateMissile, paletteCannon, paletteLaser, pointDefenseLaser, harpoon);
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        KNOWN_HULL_MODS.forEach(this::hullMod);
        ListenerManagerAPI listenerManager = mock(ListenerManagerAPI.class);
        when(game.sector().getListenerManager()).thenReturn(listenerManager);
    }

    private void hullMod(String hullModId) {
        HullModSpecAPI spec = game.hullMod(hullModId);
        when(spec.getCostFor(any())).thenReturn(HULL_MOD_COST);
        HullModEffect effect = mock(HullModEffect.class);
        when(spec.getEffect()).thenReturn(effect);
    }

    private static WeaponSpecAPI autofitWeapon(TestWeaponSpec builder, String categoryTag) {
        WeaponSpecAPI spec = builder.tags(categoryTag).build();
        String weaponId = spec.getWeaponId();
        when(spec.getAutofitCategory()).thenReturn(weaponId);
        when(spec.getAutofitCategoriesInPriorityOrder()).thenReturn(List.of(categoryTag.substring(0, categoryTag.length() - 1)));
        return spec;
    }

    private static WeaponSlotAPI slot(String slotId, WeaponType slotType, float lengthwise) {
        WeaponSlotAPI slot = TestWeaponSlot.slot(slotId).type(slotType).at(lengthwise, 0f).build();
        when(slot.weaponFits(any())).thenAnswer(call -> fits(slotType, call.<WeaponSpecAPI>getArgument(0).getType()));
        return slot;
    }

    private static boolean fits(WeaponType slotType, WeaponType weaponType) {
        return switch (slotType) {
            case UNIVERSAL -> true;
            case HYBRID -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.ENERGY;
            case COMPOSITE -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.MISSILE;
            case SYNERGY -> weaponType == WeaponType.ENERGY || weaponType == WeaponType.MISSILE;
            default -> slotType == weaponType;
        };
    }

    private FleetMemberAPI ballisticCruiser(String memberId, WeaponType contestedSlotType, WeaponSpecAPI contestedTemplateWeapon) {
        TestHullSpec hull = TestHullSpec.hullSpec().hullSize(HullSize.CRUISER).ordnancePoints(100);
        float lengthwise = 10f;
        for (String focusSlot : FOCUS_SLOTS) {
            hull.weaponSlots(slot(focusSlot, WeaponType.BALLISTIC, lengthwise));
            lengthwise += 10f;
        }
        ShipHullSpecAPI hullSpec = hull.weaponSlots(slot(CONTESTED_SLOT, contestedSlotType, lengthwise)).build();
        TestVariant template = TestVariant.variant().hullSpec(hullSpec);
        FOCUS_SLOTS.forEach(focusSlot -> template.weapon(focusSlot, templateCannon));
        template.weapon(CONTESTED_SLOT, contestedTemplateWeapon);
        return TestMember.member(memberId).shipName("ISS " + memberId).variant(template.build()).build();
    }

    private CampaignFleetAPI fleetOf(FleetMemberAPI member, String fitRoleId) {
        String memberId = member.getId();
        CampaignFleetAPI fleet = TestFleet.of(member);
        when(fleet.getId()).thenReturn("fleet-" + memberId);
        Set<String> knownHullMods = new LinkedHashSet<>(KNOWN_HULL_MODS);
        when(fleet.getFaction().getKnownHullMods()).thenReturn(knownHullMods);
        Set<String> knownWeapons = new LinkedHashSet<>(List.of(paletteCannon.getWeaponId(), paletteLaser.getWeaponId(),
                pointDefenseLaser.getWeaponId(), harpoon.getWeaponId()));
        when(fleet.getFaction().getKnownWeapons()).thenReturn(knownWeapons);
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        fleet.getMemoryWithoutUpdate().set(NpcFitRoles.MEMORY_KEY, new HashMap<>(Map.of(memberId, fitRoleId)));
        return fleet;
    }

    private static DefaultFleetInflaterParams params(long seed) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = seed;
        params.quality = 2f;
        params.persistent = true;
        return params;
    }

    private Map<String, Integer> contestedPicks(Function<DefaultFleetInflaterParams, FleetInflater> inflaterFor, WeaponType contestedSlotType,
                                                WeaponSpecAPI contestedTemplateWeapon, String fitRoleId) {
        Map<String, Integer> picks = new HashMap<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            FleetMemberAPI member = ballisticCruiser("m" + seed, contestedSlotType, contestedTemplateWeapon);
            CampaignFleetAPI fleet = fleetOf(member, fitRoleId);
            inflaterFor.apply(params(seed)).inflate(fleet);
            picks.merge(String.valueOf(member.getVariant().getWeaponId(CONTESTED_SLOT)), 1, Integer::sum);
        }
        return picks;
    }

    @Test
    void theShipsFocusFamilyWinsAContestedSlotMoreOftenThanUnderVanilla() {
        Map<String, Integer> vanilla = contestedPicks(DefaultFleetInflater::new, WeaponType.HYBRID, templateCannon, "brawler");
        Map<String, Integer> ours = contestedPicks(NpcFleetInflater::new, WeaponType.HYBRID, templateCannon, "brawler");

        int ourCannons = ours.getOrDefault(paletteCannon.getWeaponId(), 0);
        int vanillaCannons = vanilla.getOrDefault(paletteCannon.getWeaponId(), 0);
        assertEquals(SEEDS, ourCannons + ours.getOrDefault(paletteLaser.getWeaponId(), 0), ours.toString());
        assertTrue(ourCannons > vanillaCannons, "ours " + ours + " vanilla " + vanilla);
        assertTrue(ourCannons > SEEDS * 0.6f, ours.toString());
    }

    @Test
    void anEscortsOffFamilySlotLeansToPointDefenseRatherThanMissiles() {
        Map<String, Integer> vanilla = contestedPicks(DefaultFleetInflater::new, WeaponType.UNIVERSAL, templateMissile, "escort");
        Map<String, Integer> ours = contestedPicks(NpcFleetInflater::new, WeaponType.UNIVERSAL, templateMissile, "escort");

        int ourPointDefense = ours.getOrDefault(pointDefenseLaser.getWeaponId(), 0);
        int ourMissiles = ours.getOrDefault(harpoon.getWeaponId(), 0);
        assertEquals(SEEDS, ourPointDefense + ourMissiles, ours.toString());
        assertTrue(ourPointDefense > ourMissiles, ours.toString());
        assertTrue(ourPointDefense > vanilla.getOrDefault(pointDefenseLaser.getWeaponId(), 0), "ours " + ours + " vanilla " + vanilla);
    }

    @Test
    void lowQualityFleetsGetNoFocusOrGapLean() {
        FleetMemberAPI member = ballisticCruiser("m1", WeaponType.HYBRID, templateCannon);
        ShipVariantAPI template = member.getVariant();

        List<NpcPaletteBias> biases = NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(member, template, "escort", NpcBuildQuality.LOW));
        List<NpcPaletteBias> factionBiases = NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(member, template, "escort", NpcBuildQuality.FACTION));

        assertTrue(biases.stream().noneMatch(NpcFocusLean.class::isInstance), biases.toString());
        assertTrue(factionBiases.stream().anyMatch(NpcFocusLean.class::isInstance), factionBiases.toString());
        NpcPaletteBias focusLean = factionBiases.stream().filter(NpcFocusLean.class::isInstance).findFirst().orElseThrow();
        assertEquals(NpcFocusLean.FOCUS_FAMILY, focusLean.preferenceFor(paletteCannon));
        assertEquals(NpcFocusLean.GAP_FILLER, focusLean.preferenceFor(pointDefenseLaser));
        assertEquals(NpcPaletteBias.NEUTRAL, focusLean.preferenceFor(harpoon));
    }
}
