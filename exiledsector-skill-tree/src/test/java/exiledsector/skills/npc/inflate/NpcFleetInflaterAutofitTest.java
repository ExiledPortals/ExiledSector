package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.record.NpcIntegratedNodes;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWingSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetInflaterAutofitTest {

    private static final int HULL_MOD_COST = 5;
    private static final float NO_D_MODS_QUALITY = 2f;
    private static final int SEEDS = 12;
    private static final String MODULE_SLOT = "MODULE_1";
    private static final List<String> KNOWN_HULL_MODS = List.of(HullMods.HEAVYARMOR, HullMods.REINFORCEDHULL, HullMods.BLAST_DOORS,
            HullMods.HARDENED_SUBSYSTEMS, HullMods.FLUX_COIL, HullMods.FLUX_DISTRIBUTOR, HullMods.ARMOREDWEAPONS);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, new JSONArray("["
                + "{\"role\": \"brawler\", \"focus\": \"close_range:2\", \"fit\": \"small_hull:1\"}]"));
        NpcRoles.load();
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

    private static ShipHullSpecAPI cruiserHull() {
        return TestHullSpec.hullSpec().hullSize(HullSize.CRUISER).ordnancePoints(100).build();
    }

    private static ShipVariantAPI sModdedTemplate() {
        ShipVariantAPI template = TestVariant.variant().hullSpec(cruiserHull()).mods(HullMods.HEAVYARMOR, HullMods.REINFORCEDHULL).build();
        template.addPermaMod(HullMods.HARDENED_SUBSYSTEMS, true);
        return template;
    }

    private static DefaultFleetInflaterParams params(long seed, int averageSMods) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = seed;
        params.quality = NO_D_MODS_QUALITY;
        params.averageSMods = averageSMods;
        params.persistent = true;
        return params;
    }

    private static CampaignFleetAPI fleetOf(FleetMemberAPI... members) {
        CampaignFleetAPI fleet = TestFleet.of(members);
        when(fleet.getId()).thenReturn("fleet-1");
        Set<String> knownHullMods = new LinkedHashSet<>(KNOWN_HULL_MODS);
        when(fleet.getFaction().getKnownHullMods()).thenReturn(knownHullMods);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        return fleet;
    }

    private static FleetMemberAPI member(String memberId, ShipVariantAPI template) {
        return TestMember.member(memberId).shipName("ISS " + memberId).variant(template).build();
    }

    private static int sModsAfterInflating(Function<DefaultFleetInflaterParams, FleetInflater> inflaterFor, long seed) {
        FleetMemberAPI member = member("m" + seed, sModdedTemplate());
        inflaterFor.apply(params(seed, 1)).inflate(fleetOf(member));
        return member.getVariant().getSMods().size();
    }

    @Test
    void theTemplatesSModsCountAgainstTheSameSModBudgetAsVanillas() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            int vanillaSMods = sModsAfterInflating(DefaultFleetInflater::new, seed);
            int ourSMods = sModsAfterInflating(NpcFleetInflater::new, seed);

            assertEquals(vanillaSMods, ourSMods, "seed " + seed);
        }
    }

    @Test
    void aModulesHullModsStayOffTheMainHull() {
        ShipVariantAPI moduleTemplate = TestVariant.variant().hullSpec(cruiserHull()).mods(HullMods.REINFORCEDHULL).build();
        ShipVariantAPI template = TestVariant.variant().hullSpec(cruiserHull()).mods(HullMods.HEAVYARMOR).module(MODULE_SLOT, moduleTemplate).build();
        FleetMemberAPI member = member("m1", template);

        new NpcFleetInflater(params(1L, 0)).inflate(fleetOf(member));

        ShipVariantAPI fitted = member.getVariant();
        assertTrue(fitted.hasHullMod(HullMods.HEAVYARMOR));
        assertFalse(fitted.hasHullMod(HullMods.REINFORCEDHULL));
        assertFalse(fitted.hasHullMod(HullMods.BLAST_DOORS));
    }

    @Test
    void vanillasOwnFitOfTheSameTemplateDoesAddOtherHullMods() {
        ShipVariantAPI template = TestVariant.variant().hullSpec(cruiserHull()).mods(HullMods.HEAVYARMOR).build();
        FleetMemberAPI member = member("m1", template);

        new DefaultFleetInflater(params(1L, 0)).inflate(fleetOf(member));

        assertTrue(member.getVariant().hasHullMod(HullMods.REINFORCEDHULL));
    }

    @Test
    void theRolledSModAverageStillReachesTheTreeOnceTheFleetIsInflated() {
        FleetMemberAPI member = member("m1", sModdedTemplate());
        CampaignFleetAPI fleet = fleetOf(member);
        TestFleet.inflatesThrough(fleet, new NpcFleetInflater(params(1L, 3)));

        fleet.inflateIfNeeded();

        assertTrue(fleet.isInflated());
        assertEquals(3, NpcIntegratedNodes.rolledAverageSMods(fleet));
        Random random = new Random(5L);
        int expected = Math.max(member.getVariant().getSMods().size(), DefaultFleetInflater.getMaxSMods(member.getVariant(), 3, new Random(5L)));
        assertEquals(expected, NpcIntegratedNodes.count(member, NpcIntegratedNodes.rolledAverageSMods(fleet), random));
    }

    @Test
    void fittingOneMemberAtATimeEndsWithTheSameShipsAsFittingTheFleetAtOnce() {
        List<FleetMemberAPI> atOnce = members();
        CampaignFleetAPI wholeFleet = fleetOf(atOnce.toArray(new FleetMemberAPI[0]));
        TestFleet.inflatesThrough(wholeFleet, new NpcFleetInflater(params(7L, 1)));
        wholeFleet.inflateIfNeeded();

        List<FleetMemberAPI> oneByOne = members();
        CampaignFleetAPI batchedFleet = fleetOf(oneByOne.toArray(new FleetMemberAPI[0]));
        NpcFleetInflater inflater = new NpcFleetInflater(params(7L, 1));
        TestFleet.inflatesThrough(batchedFleet, inflater);

        assertFalse(inflater.fitNextMember(batchedFleet));
        assertFalse(batchedFleet.isInflated());
        assertEquals(2, inflater.membersAwaitingFit(batchedFleet).size());
        assertFalse(inflater.fitNextMember(batchedFleet));
        assertTrue(inflater.fitNextMember(batchedFleet));

        assertTrue(batchedFleet.isInflated());
        assertEquals(fits(atOnce), fits(oneByOne));
        oneByOne.forEach(member -> assertFalse(member.getVariant().hasTag(NpcFleetInflater.FITTED_TAG)));
    }

    @Test
    void vanillaInflatingABatchedFleetMidwayFitsOnlyTheMembersStillWaiting() {
        List<FleetMemberAPI> members = members();
        CampaignFleetAPI fleet = fleetOf(members.toArray(new FleetMemberAPI[0]));
        NpcFleetInflater inflater = new NpcFleetInflater(params(7L, 1));
        TestFleet.inflatesThrough(fleet, inflater);
        inflater.fitNextMember(fleet);
        ShipVariantAPI firstFit = members.get(0).getVariant();

        fleet.inflateIfNeeded();

        assertTrue(fleet.isInflated());
        assertSame(firstFit, members.get(0).getVariant());
        members.forEach(member -> assertTrue(member.getVariant().hasHullMod(HullMods.HEAVYARMOR)));
    }

    private static List<FleetMemberAPI> members() {
        List<FleetMemberAPI> members = new ArrayList<>();
        for (int index = 1; index <= 3; index++) {
            members.add(member("m" + index, sModdedTemplate()));
        }
        return members;
    }

    private static List<String> fits(List<FleetMemberAPI> members) {
        List<String> fits = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            ShipVariantAPI variant = member.getVariant();
            fits.add(variant.getHullVariantId() + " " + new ArrayList<>(variant.getHullMods()) + " " + new ArrayList<>(variant.getSMods()));
        }
        return fits;
    }
    @Test
    void aConvertedHangarDecidedBeforeTheFitHoldsACheapWingThroughTheAutofit() throws Exception {
        ShipHullSpecAPI destroyerHull = TestHullSpec.hullSpec().hullSize(HullSize.DESTROYER).ordnancePoints(60).build();
        FleetMemberAPI member = TestMember.member("m1").shipName("ISS m1").hullSize(HullSize.DESTROYER).hullSpec(destroyerHull)
                .variant(TestVariant.variant().hullSpec(destroyerHull).build()).build();
        CampaignFleetAPI fleet = fleetOf(member);
        FighterWingSpecAPI talon = TestWingSpec.wing("talon_wing").role(WingRole.INTERCEPTOR).opCost(2f).tier(0).build();
        FighterWingSpecAPI dagger = TestWingSpec.wing("dagger_wing").role(WingRole.BOMBER).opCost(18f).tier(2).build();
        game.fighterWings(talon, dagger);
        Set<String> knownWingIds = new LinkedHashSet<>(List.of(talon.getId(), dagger.getId()));
        when(fleet.getFaction().getKnownFighters()).thenReturn(knownWingIds);
        hullMod(HullMods.CONVERTED_HANGAR);
        TestCsv.serve(game.settings(), "faction", NpcFocus.FACTION_PATH, new JSONArray().put(new JSONObject()
                .put("faction", fleet.getFaction().getId()).put("focus", "strikecraft:2")));
        NpcFocus.load();
        TestCsv.serve(game.settings(), NpcConvertedHangar.HULL_SIZE_COLUMN, NpcConvertedHangar.DATA_PATH, new JSONArray().put(new JSONObject()
                .put(NpcConvertedHangar.HULL_SIZE_COLUMN, "DESTROYER").put("wing_op_cap", "6").put("chance_per_lean", "1")));
        NpcConvertedHangar.load();

        new NpcFleetInflater(params(1L, 0)).inflate(fleet);

        ShipVariantAPI fitted = member.getVariant();
        assertTrue(fitted.hasHullMod(HullMods.CONVERTED_HANGAR), fitted.getHullMods().toString());
        assertTrue(NpcConvertedHangar.carries(fitted));
        assertEquals(talon.getId(), fitted.getWingId(0));
    }
}
