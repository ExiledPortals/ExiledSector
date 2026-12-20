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
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Arrays;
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

    private static final int SEEDS = 150;
    private static final int HULL_MOD_COST = 5;
    private static final List<String> KNOWN_HULL_MODS = List.of(HullMods.HEAVYARMOR, HullMods.REINFORCEDHULL, HullMods.FLUX_COIL,
            HullMods.FLUX_DISTRIBUTOR);
    private static final String CONTESTED_SLOT = "contested";
    private static final List<String> FOCUS_SLOTS = List.of("focus_1", "focus_2", "focus_3");

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI heavyAutocannon = autofitWeapon(TestWeaponSpec.weapon("heavyac").size(WeaponSize.MEDIUM).range(800f)
            .damagePerShot(40f).dps(120f).burst(80f, 0.1f).fluxPerDamage(0.9f), "kinetic14");
    private final WeaponSpecAPI arbalest = autofitWeapon(TestWeaponSpec.weapon("arbalest").size(WeaponSize.MEDIUM).range(700f)
            .damagePerShot(200f).dps(133f).fluxPerDamage(0.875f), "kinetic12");
    private final WeaponSpecAPI heavyMachineGun = autofitWeapon(TestWeaponSpec.weapon("heavymg").size(WeaponSize.MEDIUM)
            .hints(AIHints.PD, AIHints.PD_ALSO).range(450f).turnRate(50f).damagePerShot(20f).dps(160f).fluxPerDamage(0.6f), "kinetic11", "pd10");
    private final WeaponSpecAPI gravitonBeam = autofitWeapon(TestWeaponSpec.weapon("gravitonbeam").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY)
            .beam().range(1000f).turnRate(15f).dps(100f).fluxPerDamage(0.75f), "beam12", "kinetic11");
    private final WeaponSpecAPI lightDualMachineGun = autofitWeapon(TestWeaponSpec.weapon("lightdualmg").hints(AIHints.PD).range(300f).turnRate(60f)
            .damagePerShot(10f).dps(100f).fluxPerDamage(0.6f), "pd7", "kinetic4");
    private final WeaponSpecAPI vulcan = autofitWeapon(TestWeaponSpec.weapon("vulcan").damageType(DamageType.FRAGMENTATION).hints(AIHints.PD)
            .range(250f).turnRate(75f).damagePerShot(25f).dps(500f).fluxPerDamage(0.04f), "pd7");
    private final WeaponSpecAPI pointDefenseLaser = autofitWeapon(TestWeaponSpec.weapon("pdlaser").type(WeaponType.ENERGY)
            .damageType(DamageType.ENERGY).beam().hints(AIHints.PD).range(400f).turnRate(60f).dps(100f).fluxPerDamage(0.4f), "pd7", "beam7");
    private final WeaponSpecAPI harpoon = autofitWeapon(TestWeaponSpec.weapon("harpoon").type(WeaponType.MISSILE)
            .damageType(DamageType.HIGH_EXPLOSIVE).hints(AIHints.DO_NOT_AIM).range(2500f).turnRate(30f).ammo(3, 0f).damagePerShot(750f).dps(750f),
            "missile8", "strike3");

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        NpcRoles.load();
        NpcJobs.load();
        NpcAxisTags.load();
        game.weapons(heavyAutocannon, arbalest, heavyMachineGun, gravitonBeam, lightDualMachineGun, vulcan, pointDefenseLaser, harpoon);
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

    private static WeaponSpecAPI autofitWeapon(TestWeaponSpec builder, String... vanillaCategoryTags) {
        WeaponSpecAPI spec = builder.tags(vanillaCategoryTags).build();
        List<String> categories = Arrays.stream(vanillaCategoryTags).map(tag -> tag.replaceAll("\\d+$", "")).toList();
        String primaryCategory = categories.get(0);
        when(spec.getAutofitCategory()).thenReturn(primaryCategory);
        when(spec.getAutofitCategoriesInPriorityOrder()).thenReturn(categories);
        return spec;
    }

    private static WeaponSlotAPI slot(String slotId, WeaponType slotType, WeaponSize slotSize, float lengthwise) {
        WeaponSlotAPI slot = TestWeaponSlot.slot(slotId).type(slotType).size(slotSize).at(lengthwise, 0f).build();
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

    private FleetMemberAPI ballisticShip(String memberId, HullSize hullSize, boolean flagship, WeaponSpecAPI contestedTemplateWeapon) {
        TestHullSpec hull = TestHullSpec.hullSpec().hullSize(hullSize).ordnancePoints(100);
        float lengthwise = 10f;
        for (String focusSlot : FOCUS_SLOTS) {
            hull.weaponSlots(slot(focusSlot, WeaponType.BALLISTIC, WeaponSize.MEDIUM, lengthwise));
            lengthwise += 10f;
        }
        ShipHullSpecAPI hullSpec = hull.weaponSlots(slot(CONTESTED_SLOT, WeaponType.HYBRID, contestedTemplateWeapon.getSize(), lengthwise)).build();
        TestVariant template = TestVariant.variant().hullSpec(hullSpec);
        FOCUS_SLOTS.forEach(focusSlot -> template.weapon(focusSlot, heavyAutocannon));
        template.weapon(CONTESTED_SLOT, contestedTemplateWeapon);
        TestMember member = TestMember.member(memberId).shipName("ISS " + memberId).hullSize(hullSize).hullSpec(hullSpec).variant(template.build());
        return flagship ? member.flagship().build() : member.build();
    }

    private CampaignFleetAPI fleetOf(String fleetId, List<WeaponSpecAPI> palette, FleetMemberAPI... members) {
        CampaignFleetAPI fleet = TestFleet.of(members);
        when(fleet.getId()).thenReturn(fleetId);
        Set<String> knownHullMods = new LinkedHashSet<>(KNOWN_HULL_MODS);
        when(fleet.getFaction().getKnownHullMods()).thenReturn(knownHullMods);
        Set<String> knownWeapons = new LinkedHashSet<>(palette.stream().map(WeaponSpecAPI::getWeaponId).toList());
        when(fleet.getFaction().getKnownWeapons()).thenReturn(knownWeapons);
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        return fleet;
    }

    private static DefaultFleetInflaterParams params(long seed) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = seed;
        params.quality = 2f;
        params.persistent = true;
        return params;
    }

    private Map<String, Integer> contestedPicks(Function<DefaultFleetInflaterParams, FleetInflater> inflaterFor, List<WeaponSpecAPI> palette,
                                                WeaponSpecAPI contestedTemplateWeapon, boolean escortedByACruiser) {
        Map<String, Integer> picks = new HashMap<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            FleetMemberAPI subject = ballisticShip("m" + seed, HullSize.DESTROYER, !escortedByACruiser, contestedTemplateWeapon);
            CampaignFleetAPI fleet = escortedByACruiser
                    ? fleetOf("fleet-" + seed, palette, ballisticShip("flag" + seed, HullSize.CRUISER, true, contestedTemplateWeapon), subject)
                    : fleetOf("fleet-" + seed, palette, subject);
            inflaterFor.apply(params(seed)).inflate(fleet);
            picks.merge(String.valueOf(subject.getVariant().getWeaponId(CONTESTED_SLOT)), 1, Integer::sum);
        }
        return picks;
    }

    @Test
    void aBallisticShipsKineticSlotGoesToItsOwnFamilyMoreOftenThanUnderVanilla() {
        List<WeaponSpecAPI> palette = List.of(heavyMachineGun, gravitonBeam);
        Map<String, Integer> vanilla = contestedPicks(DefaultFleetInflater::new, palette, heavyAutocannon, false);
        Map<String, Integer> ours = contestedPicks(NpcFleetInflater::new, palette, heavyAutocannon, false);

        int ourBallistics = ours.getOrDefault(heavyMachineGun.getWeaponId(), 0);
        assertEquals(SEEDS, ourBallistics + ours.getOrDefault(gravitonBeam.getWeaponId(), 0), ours.toString());
        assertTrue(ourBallistics > vanilla.getOrDefault(heavyMachineGun.getWeaponId(), 0), "ours " + ours + " vanilla " + vanilla);
        assertTrue(ourBallistics > SEEDS * 0.6f, ours.toString());
    }

    @Test
    void aBallisticDestroyerEscortingACruiserTakesAnEnergyPointDefenseLaserMoreOftenThanWhenItLeadsItsOwnFleet() {
        List<WeaponSpecAPI> palette = List.of(vulcan, pointDefenseLaser);
        Map<String, Integer> escort = contestedPicks(NpcFleetInflater::new, palette, lightDualMachineGun, true);
        Map<String, Integer> anchor = contestedPicks(NpcFleetInflater::new, palette, lightDualMachineGun, false);

        int escortLasers = escort.getOrDefault(pointDefenseLaser.getWeaponId(), 0);
        assertEquals(SEEDS, escortLasers + escort.getOrDefault(vulcan.getWeaponId(), 0), escort.toString());
        assertTrue(escortLasers > anchor.getOrDefault(pointDefenseLaser.getWeaponId(), 0), "escort " + escort + " anchor " + anchor);
    }

    @Test
    void theJobComesFromTheShipsPlaceInTheFleet() {
        FleetMemberAPI flagship = ballisticShip("flag", HullSize.CRUISER, true, heavyAutocannon);
        FleetMemberAPI escort = ballisticShip("escort", HullSize.DESTROYER, false, heavyAutocannon);
        CampaignFleetAPI fleet = fleetOf("fleet-jobs", List.of(arbalest), flagship, escort);

        new NpcFleetInflater(params(1L)).inflate(fleet);

        assertEquals(NpcShipJobs.ANCHOR, NpcShipJobs.stored(fleet.getMemoryWithoutUpdate(), flagship));
        assertEquals(NpcShipJobs.ESCORT, NpcShipJobs.stored(fleet.getMemoryWithoutUpdate(), escort));
    }

    @Test
    void lowQualityFleetsGetNoFocusOrGapLean() {
        FleetMemberAPI member = ballisticShip("m1", HullSize.DESTROYER, false, heavyAutocannon);
        ShipVariantAPI template = member.getVariant();

        List<NpcPaletteBias> biases = NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(member, template, NpcShipJobs.ESCORT, NpcBuildQuality.LOW, null));
        List<NpcPaletteBias> factionBiases = NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(member, template, NpcShipJobs.ESCORT,
                NpcBuildQuality.FACTION, null));

        assertTrue(biases.stream().noneMatch(NpcFocusLean.class::isInstance), biases.toString());
        assertTrue(factionBiases.stream().anyMatch(NpcFocusLean.class::isInstance), factionBiases.toString());
        NpcPaletteBias focusLean = factionBiases.stream().filter(NpcFocusLean.class::isInstance).findFirst().orElseThrow();
        assertEquals(NpcFocusLean.FOCUS_FAMILY, focusLean.preferenceFor(arbalest));
        assertEquals(NpcFocusLean.GAP_FILLER, focusLean.preferenceFor(pointDefenseLaser));
        assertEquals(NpcPaletteBias.NEUTRAL, focusLean.preferenceFor(harpoon));
    }
}
