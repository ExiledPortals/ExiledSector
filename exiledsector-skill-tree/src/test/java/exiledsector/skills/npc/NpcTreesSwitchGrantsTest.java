package exiledsector.skills.npc;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.npc.grant.NpcGrantOrigin;
import exiledsector.npc.grant.NpcGrantRecord;
import exiledsector.npc.grant.NpcGrants;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcTreesSwitchGrantsTest {

    private static final NpcGrantOrigin VOLUME = NpcVolumeGrants.originFor("pirate");
    private static final NpcGrantOrigin UNCONDITIONED = new NpcGrantOrigin(SkillTreeDomain.ID, "unconditioned", null);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void volumeAndEliteGrantsAndTheirHullModStandDownWhileNpcTreesAreOffAndReturnWhenTheyAreOn() {
        FleetMemberAPI elite = TestMember.member("elite").variant(TestVariant.create()).build();
        FleetMemberAPI volumeShip = TestMember.member("volume").variant(TestVariant.create()).build();
        FleetMemberAPI unconditionedShip = TestMember.member("unconditioned").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(elite, volumeShip, unconditionedShip);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();

        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        NpcGrants.writer(VOLUME).memberNodes("volume", List.of("pirate_weapon_flux_cost_1")).writeTo(fleet);
        NpcGrants.writer(NpcEliteShips.ORIGIN).memberAura("elite", TestEliteAuras.DISCIPLINE).writeTo(fleet);
        NpcGrants.writer(UNCONDITIONED).memberNodes("unconditioned", List.of("unconditioned_node")).writeTo(fleet);
        NpcGrantRecord whileOff = NpcGrants.active(fleetMemory);

        assertNull(whileOff.set(VOLUME));
        assertNull(whileOff.set(NpcEliteShips.ORIGIN));
        assertNotNull(whileOff.set(UNCONDITIONED));
        assertEquals(NpcEliteModifiers.NONE, NpcEliteShips.of(fleetMemory, "elite"));
        assertFalse(elite.getVariant().hasHullMod(SkillTreeHullMod.ID));
        assertFalse(volumeShip.getVariant().hasHullMod(SkillTreeHullMod.ID));
        assertTrue(unconditionedShip.getVariant().hasHullMod(SkillTreeHullMod.ID));

        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, true);
        NpcGrantRecord whileOn = NpcGrants.active(fleetMemory);
        NpcGrants.installSkillTreeHullMod(fleet);

        assertNotNull(whileOn.set(VOLUME));
        assertNotNull(whileOn.set(NpcEliteShips.ORIGIN));
        assertEquals(List.of(TestEliteAuras.DISCIPLINE), NpcEliteShips.of(fleetMemory, "elite").auraHullItemIds());
        assertTrue(elite.getVariant().hasHullMod(SkillTreeHullMod.ID));
        assertTrue(volumeShip.getVariant().hasHullMod(SkillTreeHullMod.ID));
    }
}
