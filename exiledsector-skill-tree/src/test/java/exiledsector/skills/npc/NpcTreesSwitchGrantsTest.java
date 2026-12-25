package exiledsector.skills.npc;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrantRecord;
import exiledsector.skills.npc.grant.NpcGrants;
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

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void volumeAndEliteGrantsAndTheirHullModStandDownWhileNpcTreesAreOffAndReturnWhenTheyAreOn() {
        FleetMemberAPI elite = TestMember.member("elite").variant(TestVariant.create()).build();
        FleetMemberAPI volumeShip = TestMember.member("volume").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(elite, volumeShip);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();

        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        NpcTreeConfig.reloadSettings();
        NpcGrants.writer(VOLUME).memberNodes("volume", List.of("pirate_weapon_flux_cost_1")).writeTo(fleet);
        NpcGrants.writer(NpcEliteShips.ORIGIN).memberAura("elite", TestEliteAuras.DISCIPLINE).writeTo(fleet);
        NpcGrantRecord whileOff = NpcGrants.active(fleetMemory);

        assertNull(whileOff.set(VOLUME));
        assertNull(whileOff.set(NpcEliteShips.ORIGIN));
        assertEquals(NpcEliteModifiers.NONE, NpcEliteShips.of(fleetMemory, "elite"));
        assertFalse(elite.getVariant().hasHullMod(SkillTreeHullMod.ID));
        assertFalse(volumeShip.getVariant().hasHullMod(SkillTreeHullMod.ID));

        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, true);
        NpcTreeConfig.reloadSettings();
        NpcGrantRecord whileOn = NpcGrants.active(fleetMemory);
        NpcGrants.installSkillTreeHullMod(fleet);

        assertNotNull(whileOn.set(VOLUME));
        assertNotNull(whileOn.set(NpcEliteShips.ORIGIN));
        assertEquals(List.of(TestEliteAuras.DISCIPLINE), NpcEliteShips.of(fleetMemory, "elite").auraHullItemIds());
        assertTrue(elite.getVariant().hasHullMod(SkillTreeHullMod.ID));
        assertTrue(volumeShip.getVariant().hasHullMod(SkillTreeHullMod.ID));
    }

    @Test
    void grantsFromAVolumeNoLongerKnownStandDownWithNpcTreesLikeTheKnownOnes() {
        FleetMemberAPI member = TestMember.member("renamed").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(member);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        fleetMemory.set(NpcGrants.MEMORY_KEY, "origin=skillTree,volume_renamed_volume;node@renamed=renamed_node");
        NpcGrantOrigin renamedVolume = new NpcGrantOrigin(SkillTreeDomain.ID, "volume_renamed_volume", null);

        assertNotNull(NpcGrants.active(fleetMemory).set(renamedVolume));

        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        NpcTreeConfig.reloadSettings();
        NpcGrants.installSkillTreeHullMod(fleet);

        assertNull(NpcGrants.active(fleetMemory).set(renamedVolume));
        assertFalse(member.getVariant().hasHullMod(SkillTreeHullMod.ID));
    }
}
