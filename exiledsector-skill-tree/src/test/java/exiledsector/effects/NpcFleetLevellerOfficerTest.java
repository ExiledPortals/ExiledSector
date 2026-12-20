package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.impl.campaign.ids.Skills;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.officer.NpcOfficerFit;
import exiledsector.skills.npc.officer.NpcOfficerFits;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestPerson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetLevellerOfficerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        TestTrees.root("root_1", "Root");
        TestTrees.small("a_1", "root_1");
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(15);
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(game.sector().getSeedString()).thenReturn("SEED-1");
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, 100);
    }

    private static ShipVariantAPI statefulVariant() {
        Set<String> hullMods = new LinkedHashSet<>();
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getHullSize()).thenReturn(HullSize.DESTROYER);
        when(hullSpec.getShieldType()).thenReturn(ShieldType.FRONT);
        when(variant.getHullSpec()).thenReturn(hullSpec);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        when(variant.getHullMods()).thenAnswer(invocation -> new LinkedHashSet<>(hullMods));
        when(variant.hasHullMod(anyString())).thenAnswer(invocation -> hullMods.contains((String) invocation.getArgument(0)));
        doAnswer(invocation -> hullMods.add(invocation.getArgument(0))).when(variant).addMod(anyString());
        doAnswer(invocation -> hullMods.remove((String) invocation.getArgument(0))).when(variant).removeMod(anyString());
        when(variant.getTags()).thenAnswer(invocation -> new ArrayList<>(tags));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(variant).addTag(anyString());
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(variant).removeTag(anyString());
        return variant;
    }

    private static FleetMemberAPI destroyer(PersonAPI captain) {
        ShipVariantAPI variant = statefulVariant();
        return TestMember.member("destroyer").hullSpec(variant.getHullSpec()).variant(variant).captain(captain).build();
    }

    private static CampaignFleetAPI fleetOf(FleetMemberAPI member) {
        CampaignFleetAPI fleet = TestFleet.fleet().members(member).build();
        when(fleet.getId()).thenReturn("fleet-1");
        LocationAPI location = mock(LocationAPI.class);
        when(fleet.getContainingLocation()).thenReturn(location);
        when(fleet.getLocation()).thenReturn(new Vector2f(100f, 0f));
        return fleet;
    }

    private static PersonAPI energyOfficer() {
        return TestPerson.officer().id("officer-1").personality(Personalities.CAUTIOUS).level(5)
                .skill(Skills.ENERGY_WEAPON_MASTERY, 2f)
                .skill(Skills.MISSILE_SPECIALIZATION, 1f)
                .skill(Skills.SYSTEMS_EXPERTISE, 1f)
                .skill(Skills.HELMSMANSHIP, 1f)
                .skill(Skills.POINT_DEFENSE, 1f)
                .build();
    }

    @Test
    void aShipLevelledWithoutAnOfficerFightsWithItsBuildsPersonality() {
        FleetMemberAPI member = destroyer(TestPerson.defaultCaptain());
        CampaignFleetAPI fleet = fleetOf(member);

        NpcFleetLeveller.ensure(fleet);

        NpcOfficerFit fit = NpcOfficerFits.stored(fleet.getMemoryWithoutUpdate(), member);
        assertNotNull(fit);
        assertNotNull(member.getPersonalityOverride());
        assertEquals(fit.personalityId(), member.getPersonalityOverride());
    }

    @Test
    void aLoadedFleetGetsTheSavedPersonalityBackBeforeItsNextBattle() {
        FleetMemberAPI member = destroyer(TestPerson.defaultCaptain());
        CampaignFleetAPI fleet = fleetOf(member);
        NpcFleetLeveller.ensure(fleet);
        String fitted = member.getPersonalityOverride();

        member.setPersonalityOverride(null);
        NpcFleetLeveller.ensure(fleet);

        assertNotNull(fitted);
        assertEquals(fitted, member.getPersonalityOverride());
    }

    @Test
    void anEliteFleetsOfficerAssignedAfterTheTreeIsFittedToTheBuildOnce() {
        FleetMemberAPI member = destroyer(TestPerson.defaultCaptain());
        CampaignFleetAPI fleet = fleetOf(member);
        fleet.getMemoryWithoutUpdate().set(NpcBuildQuality.MEMORY_KEY, NpcBuildQuality.ELITE.name());
        NpcFleetLeveller.ensure(fleet);
        PersonAPI officer = energyOfficer();

        member.setCaptain(officer);
        NpcFleetLeveller.ensure(fleet);

        assertEquals(0f, officer.getStats().getSkillLevel(Skills.ENERGY_WEAPON_MASTERY));
        assertEquals(0f, officer.getStats().getSkillLevel(Skills.MISSILE_SPECIALIZATION));
        assertEquals(5, NpcOfficerSkills.heldBy(officer.getStats()).skillIds().size());
        assertEquals(Personalities.CAUTIOUS, officer.getPersonalityAPI().getId());

        officer.getStats().setSkillLevel(Skills.ENERGY_WEAPON_MASTERY, 2f);
        NpcFleetLeveller.ensure(fleet);

        assertEquals(2f, officer.getStats().getSkillLevel(Skills.ENERGY_WEAPON_MASTERY));
    }

    @Test
    void aShipThatBecameThePlayersForgetsItsNpcPersonality() {
        FleetMemberAPI member = destroyer(TestPerson.defaultCaptain());
        CampaignFleetAPI fleet = fleetOf(member);
        NpcFleetLeveller.ensure(fleet);

        ShipSkillDataManager.get(member.getId()).addXp(10f);
        NpcFleetLeveller.ensure(fleet);

        assertNull(member.getPersonalityOverride());
        assertNull(NpcOfficerFits.stored(fleet.getMemoryWithoutUpdate(), member));
    }
}
