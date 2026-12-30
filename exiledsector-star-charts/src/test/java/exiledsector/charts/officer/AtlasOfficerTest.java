package exiledsector.charts.officer;

import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.officer.reward.CarriedItem;
import exiledsector.charts.officer.reward.RewardKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AtlasOfficerTest {

    private static final AtlasCell CENTRE = new AtlasCell(4, -7);

    private static AtlasOfficer waiting() {
        return AtlasOfficer.waiting(7, "hegemony", "commander", "steady", new AtlasOfficer.OfficerSeeds(-11L, 22L, 33L, Long.MIN_VALUE),
                new FlagshipCatalogue.Flagship("onslaught", "onslaught_Elite"));
    }

    @Test
    void aSavedOfficerRecordDecodesAndEncodesUnchanged() {
        String saved = "o5|tritachyon|z|-10|admiral|21474836473|reckless|paragon|paragon_Elite|3|-4|degraded_engines,faulty_grid|scar_a=2,scar_b=1"
                + "|hull_item:1:bridge_relay:abyssal_rift,crafting_item:4:kernel|3|1|ACTIVE|1|arrived:1,moved:1:2|40|1|5"
                + "|graphics/portraits/portrait_mercenary01.png|degraded_engines=scar_b,faulty_grid=scar_a";
        AtlasOfficer officer = new AtlasOfficer(12, "tritachyon", 35L, -36L, "admiral", CENTRE, "reckless", "paragon", "paragon_Elite", 3L, -4L,
                List.of("degraded_engines", "faulty_grid"), Map.of("scar_b", 1, "scar_a", 2),
                List.of("hull_item:1:bridge_relay:abyssal_rift", "crafting_item:4:kernel"), 3, true,
                AtlasOfficer.Status.ACTIVE, true, List.of("arrived:1", "moved:1:2"), 40, true, 5,
                "graphics/portraits/portrait_mercenary01.png", Map.of("faulty_grid", "scar_a", "degraded_engines", "scar_b"));

        assertEquals(officer, AtlasOfficer.decode(12, saved));
        assertEquals(saved, officer.encode());
    }

    @Test
    void aSavedOfficerWithAMalformedScarOrPairEntryIsDropped() {
        String[] fields = waiting().encode().split("\\|", -1);

        fields[12] = "scar_a=2,scar_b";
        assertNull(AtlasOfficer.decode(1, String.join("|", fields)));
        fields[12] = "scar_a=many";
        assertNull(AtlasOfficer.decode(1, String.join("|", fields)));
        fields[12] = "odd=name=2";
        assertEquals(Map.of("odd=name", 2), AtlasOfficer.decode(1, String.join("|", fields)).scars());
        fields[23] = "=scar_a";
        assertNull(AtlasOfficer.decode(1, String.join("|", fields)));
        fields[23] = "faulty_grid=scar=a";
        assertEquals(Map.of("faulty_grid", "scar=a"), AtlasOfficer.decode(1, String.join("|", fields)).dmodScars());
    }

    @Test
    void carriedRewardsOfAnUnknownKindAreSkippedWhenDecoding() {
        AtlasOfficer officer = new AtlasOfficer(12, "tritachyon", 1L, -2L, "admiral", CENTRE, "reckless", "paragon", "paragon_Elite", 3L, -4L,
                List.of(), Map.of(), List.of("crafting_item:7:kernel", "subroutine:1:old_subroutine", "hull_item:2:bridge"), 0, false, AtlasOfficer.Status.ACTIVE, true, List.of(), 40, true, 5,
                "graphics/portraits/portrait_mercenary01.png", Map.of());

        AtlasOfficer decoded = AtlasOfficer.decode(12, officer.encode());

        assertEquals(List.of(new CarriedItem(RewardKind.CRAFTING_ITEM, "kernel", null, 7), new CarriedItem(RewardKind.HULL_ITEM, "bridge", null, 2)),
                decoded.carried());
    }

    @Test
    void eachScarDModRemembersItsScarUntilTheDModIsLost() {
        AtlasOfficer scarred = waiting().withScarDMod("faulty_grid", "humbled").withScarDMod("comp_armor", "rammed");

        assertEquals(List.of("faulty_grid", "comp_armor"), scarred.dmodIds());
        assertEquals(Map.of("faulty_grid", "humbled", "comp_armor", "rammed"), scarred.dmodScars());
        assertEquals(scarred, AtlasOfficer.decode(scarred.recordId(), scarred.encode()));
        assertEquals(scarred, scarred.withScarDMod("faulty_grid", "rammed"));
        assertEquals(Map.of("faulty_grid", "humbled"),
                scarred.flying(new FlagshipCatalogue.Flagship("eagle", "eagle_Assault"), List.of("faulty_grid")).dmodScars());
    }
}
