package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater.AvailableWeaponImpl;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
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

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class NpcShipVarietyTest {

    private static final String SLOT_ID = "WS 001";
    private static final float WEAPON_COST = 10f;
    private static final float SPARE_ORDNANCE = 50f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI heavyBlaster = categorised(TestWeaponSpec.weapon("variety_blaster").damagePerShot(500f).dps(250f), "energy14");
    private final WeaponSpecAPI ionPulser = categorised(TestWeaponSpec.weapon("variety_pulser").damagePerShot(30f).dps(270f), "energy13");
    private final WeaponSpecAPI pulseLaser = categorised(TestWeaponSpec.weapon("variety_pulse").damagePerShot(100f).dps(260f), "energy13");
    private final WeaponSpecAPI autocannon = TestWeaponSpec.weapon("variety_autocannon").size(WeaponSize.MEDIUM).damagePerShot(40f).dps(120f).build();
    private final NpcOrdnance ordnance = new NpcOrdnance() {
        @Override
        public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
            return WEAPON_COST;
        }

        @Override
        public float spareOrdnance(ShipVariantAPI variant) {
            return SPARE_ORDNANCE;
        }

        @Override
        public void spendSpareOnFlux(ShipVariantAPI variant) {
        }
    };

    @BeforeEach
    void setUp() {
        game.weapons(heavyBlaster, ionPulser, pulseLaser, autocannon);
    }

    private static WeaponSpecAPI categorised(TestWeaponSpec builder, String categoryTag) {
        WeaponSpecAPI spec = builder.type(WeaponType.ENERGY).size(WeaponSize.MEDIUM).tags(categoryTag).build();
        String category = categoryTag.replaceAll("\\d+$", "");
        when(spec.getAutofitCategory()).thenReturn(category);
        when(spec.getAutofitCategoriesInPriorityOrder()).thenReturn(List.of(category));
        return spec;
    }

    private String variedWeaponId(WeaponSpecAPI stock, WeaponSpecAPI autofitPick, List<WeaponSpecAPI> palette, List<NpcPaletteBias> biases) {
        WeaponSlotAPI slot = TestWeaponSlot.slot(SLOT_ID).type(WeaponType.ENERGY).size(WeaponSize.MEDIUM).at(10f, 0f).build();
        when(slot.weaponFits(any())).thenReturn(true);
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec("variety_hull").ordnancePoints(100).weaponSlots(slot).build();
        ShipVariantAPI template = TestVariant.variant().hullSpec(hullSpec).weapon(SLOT_ID, stock).build();
        ShipVariantAPI fitted = TestVariant.variant().hullSpec(hullSpec).weapon(SLOT_ID, autofitPick).build();
        FleetMemberAPI member = TestMember.member("variety_ship").hullSpec(hullSpec).variant(fitted).build();
        CampaignFleetAPI fleet = TestFleet.of(member);
        List<AvailableWeapon> offered = palette.stream().<AvailableWeapon>map(weapon -> new AvailableWeaponImpl(weapon, 1000)).toList();
        NpcWeaponStep.ShipFit shipFit = new NpcWeaponStep.ShipFit(member, template, null, biases, false, false);

        new NpcShipVariety(fleet, ordnance, ship -> NpcArmamentRules.NONE).vary(List.of(shipFit), Map.of(member, offered));

        return fitted.getWeaponId(SLOT_ID);
    }

    @Test
    void aShipMovesToTheOnlyCloseWeaponItsLeansRankAbove() {
        List<NpcPaletteBias> burstLean = List.of(new NpcBurstLean(0.8f));

        assertEquals(heavyBlaster.getWeaponId(), variedWeaponId(heavyBlaster, ionPulser, List.of(ionPulser, heavyBlaster), burstLean));
    }

    @Test
    void aShipOnTheOnlyWeaponItsLeansRankHighestKeepsIt() {
        List<NpcPaletteBias> burstLean = List.of(new NpcBurstLean(0.8f));

        assertEquals(heavyBlaster.getWeaponId(), variedWeaponId(heavyBlaster, heavyBlaster, List.of(ionPulser, pulseLaser, heavyBlaster), burstLean));
    }
}
