package exiledsector.testkit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KitCarrierAutofitTest {

    private static final float NO_D_MODS_QUALITY = 2f;
    private static final int CARRIER_BAYS = 2;
    private static final int CARRIER_ORDNANCE = 100;
    private static final int HULL_MOD_COST = 5;
    private static final List<String> AUTOFIT_HULL_MODS = List.of(HullMods.REINFORCEDHULL, HullMods.BLAST_DOORS, HullMods.HARDENED_SUBSYSTEMS,
            HullMods.FLUX_COIL, HullMods.FLUX_DISTRIBUTOR);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private FighterWingSpecAPI talon;
    private FighterWingSpecAPI dagger;
    private FighterWingSpecAPI piranha;
    private FighterWingSpecAPI broadsword;

    @BeforeEach
    void setUp() {
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        ListenerManagerAPI listenerManager = mock(ListenerManagerAPI.class);
        when(game.sector().getListenerManager()).thenReturn(listenerManager);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        for (String hullModId : AUTOFIT_HULL_MODS) {
            HullModSpecAPI spec = game.hullMod(hullModId);
            when(spec.getCostFor(any())).thenReturn(HULL_MOD_COST);
            when(spec.getEffect()).thenReturn(mock(HullModEffect.class));
        }
        talon = TestWingSpec.wing("talon_wing").role(WingRole.INTERCEPTOR).opCost(5f).tags("interceptor1", "fighter", "lowtech_bp").build();
        dagger = TestWingSpec.wing("dagger_wing").role(WingRole.BOMBER).opCost(10f).tags("bomber4", "fighter", "hightech_bp").build();
        piranha = TestWingSpec.wing("piranha_wing").role(WingRole.BOMBER).opCost(8f).tags("bomber3", "fighter", "lowtech_bp").build();
        broadsword = TestWingSpec.wing("broadsword_wing").role(WingRole.FIGHTER).opCost(8f).tags("fighter4", "fighter", "lowtech_bp").build();
        game.fighterWings(talon, dagger, piranha, broadsword);
    }

    @Test
    void aKitWingTakesItsAutofitCategoriesFromItsCategoryTags() {
        FighterWingSpecAPI escort = TestWingSpec.wing("escort_wing").tags("fighter", "support2", "bomber3").build();

        assertEquals("bomber", escort.getAutofitCategory());
        assertEquals(List.of("bomber", "support"), escort.getAutofitCategoriesInPriorityOrder());
    }

    @Test
    void aCarrierFillsEachBayWithAKnownWingOfItsStockWingsCategory() {
        FleetMemberAPI carrier = carrier(talon, dagger);

        inflate(carrier, talon, piranha);

        assertEquals(List.of(talon.getId(), piranha.getId()), carrier.getVariant().getFittedWings());
    }

    @Test
    void aBayWhoseCategoryTheFactionLacksFallsBackToAnotherKnownCategory() {
        FleetMemberAPI carrier = carrier(dagger, dagger);

        inflate(carrier, talon);

        assertEquals(List.of(talon.getId(), talon.getId()), carrier.getVariant().getFittedWings());
    }

    @Test
    void aCarrierOfAFactionThatKnowsNoFightersKeepsItsBaysEmpty() {
        FleetMemberAPI carrier = carrier(broadsword, dagger);

        inflate(carrier);

        assertTrue(carrier.getVariant().getFittedWings().isEmpty(), carrier.getVariant().getFittedWings().toString());
    }

    private FleetMemberAPI carrier(FighterWingSpecAPI... stockWings) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec("test_carrier").hullSize(HullSize.CRUISER).fighterBays(CARRIER_BAYS)
                .ordnancePoints(CARRIER_ORDNANCE).build();
        ShipVariantAPI stock = TestVariant.variant().hullSpec(hullSpec).hullVariantId("test_carrier_Stock")
                .wings(List.of(stockWings).stream().map(FighterWingSpecAPI::getId).toArray(String[]::new)).build();
        return TestMember.member("carrier").shipName("ISS Carrier").hullSize(HullSize.CRUISER).hullSpec(hullSpec).variant(stock).build();
    }

    private static void inflate(FleetMemberAPI carrier, FighterWingSpecAPI... knownWings) {
        CampaignFleetAPI fleet = TestFleet.of(carrier);
        when(fleet.getId()).thenReturn("carrier_fleet");
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        Set<String> knownWingIds = List.of(knownWings).stream().map(FighterWingSpecAPI::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        when(fleet.getFaction().getKnownFighters()).thenReturn(knownWingIds);
        when(fleet.getFaction().isFighterKnownAt(anyString(), any())).thenAnswer(call -> knownWingIds.contains(call.<String>getArgument(0)));
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = 1L;
        params.quality = NO_D_MODS_QUALITY;
        params.persistent = true;
        new DefaultFleetInflater(params).inflate(fleet);
    }
}
