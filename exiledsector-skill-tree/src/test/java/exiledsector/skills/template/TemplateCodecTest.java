package exiledsector.skills.template;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TemplateCodecTest {

    private static final SkillTreeTemplate TEMPLATE = new SkillTreeTemplate("id-1", "Brawler \"v2\", =final= 装甲", "root_low_tech_1",
            HullSize.CRUISER, List.of(new TemplateStep("armor_1", null), new TemplateStep("slot_3", "low_tech_affinity"), new TemplateStep("flux_2", null)), Map.of(), Set.of());

    @Test
    void aTemplateSurvivesARoundTripWithItsNameOrderAndOptions() {
        assertEquals(TEMPLATE, TemplateCodec.decode(TemplateCodec.toJson(TEMPLATE).toString()));
    }

    @Test
    void aTemplateWithNoHullSizeRoundTripsWithoutOne() {
        SkillTreeTemplate noHull = new SkillTreeTemplate("id-2", "Any", "root_midline_1", null, List.of(), Map.of(), Set.of());

        assertEquals(noHull, TemplateCodec.decode(TemplateCodec.toJson(noHull).toString()));
    }

    @Test
    void malformedTextOrMissingIdentityDecodesToNothing() {
        assertNull(TemplateCodec.decode(null));
        assertNull(TemplateCodec.decode("not json"));
        assertNull(TemplateCodec.decode("{\"v\":1,\"name\":\"x\",\"root\":\"r\",\"steps\":[]}"));
        assertNull(TemplateCodec.decode("{\"v\":1,\"id\":\"a\",\"root\":\"r\",\"steps\":[]}"));
        assertNull(TemplateCodec.decode("{\"v\":1,\"id\":\"a\",\"name\":\"  \",\"root\":\"r\"}"));
    }

    @Test
    void anUnknownHullSizeFutureFieldsAndBlankStepsAreTolerated() {
        SkillTreeTemplate decoded = TemplateCodec.decode("{\"v\":2,\"id\":\"a\",\"name\":\"n\",\"root\":\"r\",\"hull\":\"TITAN\","
                + "\"extra\":true,\"steps\":[\"unknown_node\",\" \",\"=orphan\",\"slot=\"]}");

        assertNull(decoded.hullSize());
        assertEquals(List.of(new TemplateStep("unknown_node", null), new TemplateStep("slot", null)), decoded.steps());
    }

    @Test
    void theAnchorEachSocketHeldSurvivesARoundTrip() {
        SkillTreeTemplate withAnchor = new SkillTreeTemplate("id-3", "Abyss", "root_midline_1", null, List.of(new TemplateStep("socket_1", null)),
                Map.of("socket_1", "wormhole_anchor_abyss"), Set.of());

        assertEquals(withAnchor, TemplateCodec.decode(TemplateCodec.toJson(withAnchor).toString()));
        assertEquals(Map.of(), TemplateCodec.decode(TemplateCodec.toJson(TEMPLATE).toString()).anchorsBySocket());
    }

    @Test
    void anAnchorPlannedForASubroutineSocketIsDroppedWhileOneForAStableLocationStays() {
        TestTrees.node("socket_1", SkillTier.SOCKET);
        TestTrees.node("stable_1", SkillTier.STABLE_LOCATION);
        SkillTreeTemplate planned = new SkillTreeTemplate("id-4", "Old", "root_midline_1", null,
                List.of(new TemplateStep("socket_1", null), new TemplateStep("stable_1", null)),
                Map.of("socket_1", "wormhole_anchor_abyss", "stable_1", "wormhole_anchor_hegemony"), Set.of());

        assertEquals(Map.of("stable_1", "wormhole_anchor_hegemony"), TemplateCodec.decode(TemplateCodec.toJson(planned).toString()).anchorsBySocket());
    }

    @Test
    void integrationMarksSurviveARoundTripAndOnlyMarksOnStepsAreKept() {
        SkillTreeTemplate marked = new SkillTreeTemplate("id-4", "Marked", "root_midline_1", null,
                List.of(new TemplateStep("armor_1", null), new TemplateStep("flux_2", null)), Map.of(), Set.of("flux_2", "not_a_step"));

        assertEquals(Set.of("flux_2"), marked.integrationMarks());
        assertEquals(marked, TemplateCodec.decode(TemplateCodec.toJson(marked).toString()));
        assertEquals(Set.of(), TemplateCodec.decode(TemplateCodec.toJson(TEMPLATE).toString()).integrationMarks());
    }

    @Test
    void nodeIdsAreTheRootPlusEveryStep() {
        assertEquals(Set.of("root_low_tech_1", "armor_1", "slot_3", "flux_2"), TEMPLATE.nodeIds(null));
    }

    @Test
    void nodeIdsUseTheShipsRootInPlaceOfTheTemplatesOwn() {
        assertEquals(Set.of("root_high_tech_1", "armor_1", "slot_3", "flux_2"), TEMPLATE.nodeIds("root_high_tech_1"));
    }
}
