package exiledsector.compat;

import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DerelictShipEntityPlugin;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial;
import exiledsector.skills.unlock.DefeatedHullGate;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionType;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AbyssSingularityTest {

    private static final List<UnlockCondition> ABYSS_GATE = List.of(UnlockCondition.modGate(UnlockConditionType.RAT_SINGULARITY_DEFEATED));

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SectorAPI sector;
    private MutableCharacterStatsAPI playerStats;
    private StarSystemAPI abyssSystem;

    @BeforeEach
    void setUp() {
        when(game.settings().getHullSpec(RandomAssortmentCompat.GENESIS_HULL_ID)).thenReturn(mock(ShipHullSpecAPI.class));
        game.enableMods(RandomAssortmentCompat.MOD_ID);

        playerStats = mock(MutableCharacterStatsAPI.class);
        PersonAPI player = mock(PersonAPI.class);
        when(player.getStats()).thenReturn(playerStats);
        abyssSystem = mock(StarSystemAPI.class);
        sector = game.sector();
        when(sector.getPlayerPerson()).thenReturn(player);
        when(sector.getStarSystems()).thenReturn(List.of(mock(StarSystemAPI.class), abyssSystem));
    }

    private static FleetMemberAPI shipOfHull(String hullId) {
        return TestMember.member().hullId(hullId).build();
    }

    private static EngagementResultAPI battle(boolean playerWon, List<FleetMemberAPI> destroyed, List<FleetMemberAPI> disabled) {
        EngagementResultForFleetAPI losers = mock(EngagementResultForFleetAPI.class);
        when(losers.getDestroyed()).thenReturn(destroyed);
        when(losers.getDisabled()).thenReturn(disabled);
        EngagementResultAPI result = mock(EngagementResultAPI.class);
        when(result.didPlayerWin()).thenReturn(playerWon);
        when(result.getLoserResult()).thenReturn(losers);
        return result;
    }

    private void addWreck(String variantId) {
        DerelictShipEntityPlugin plugin = mock(DerelictShipEntityPlugin.class);
        ShipRecoverySpecial.PerShipData ship = mock(ShipRecoverySpecial.PerShipData.class);
        ship.variantId = variantId;
        DerelictShipEntityPlugin.DerelictShipData data = new DerelictShipEntityPlugin.DerelictShipData(ship, false);
        when(plugin.getData()).thenReturn(data);
        CustomCampaignEntityAPI wreck = mock(CustomCampaignEntityAPI.class);
        when(wreck.hasTag(AbyssSingularity.ABYSS_WRECK_TAG)).thenReturn(true);
        when(wreck.getCustomPlugin()).thenReturn(plugin);
        when(abyssSystem.getCustomEntities()).thenReturn(List.of(wreck));
    }

    @Test
    void theAbyssStaysGatedUntilTheSingularityIsBeaten() {
        assertTrue(SkillTypeUnlockStatus.isLocked(ABYSS_GATE, null));

        DefeatedHullGate.SINGULARITY.recordBattle(sector, battle(true, List.of(shipOfHull("rat_genesis_serpent_head"), shipOfHull(RandomAssortmentCompat.GENESIS_HULL_ID)), List.of()));

        assertTrue(DefeatedHullGate.SINGULARITY.isMet(sector));
        assertFalse(SkillTypeUnlockStatus.isLocked(ABYSS_GATE, null));
    }

    @Test
    void ifRatRenamesTheGenesisHullTheAbyssUnlocksBecauseTheWinCanNoLongerBeSeen() {
        when(game.settings().getHullSpec(RandomAssortmentCompat.GENESIS_HULL_ID)).thenReturn(null);
        AbyssSingularity.clearCachedDetection();

        assertFalse(SkillTypeUnlockStatus.isLocked(ABYSS_GATE, null));
    }

    @Test
    void aDisabledGenesisCountsAsBeaten() {
        DefeatedHullGate.SINGULARITY.recordBattle(sector, battle(true, List.of(), List.of(shipOfHull(RandomAssortmentCompat.GENESIS_HULL_ID))));

        assertTrue(DefeatedHullGate.SINGULARITY.isMet(sector));
    }

    @Test
    void losingOrWinningAnotherFightDoesNotUnlockIt() {
        DefeatedHullGate.SINGULARITY.recordBattle(sector, battle(false, List.of(shipOfHull(RandomAssortmentCompat.GENESIS_HULL_ID)), List.of()));
        DefeatedHullGate.SINGULARITY.recordBattle(sector, battle(true, List.of(shipOfHull("rat_genesis_serpent_head"), shipOfHull("onslaught")), List.of()));

        assertFalse(DefeatedHullGate.SINGULARITY.isMet(sector));
    }

    @Test
    void aSaveThatAlreadyBeatTheSingularityIsRecognisedByItsRequiemSkill() {
        when(playerStats.getSkillLevel(RandomAssortmentCompat.REQUIEM_SKILL_ID)).thenReturn(2f);

        AbyssSingularity.checkSaveOnLoad(sector);

        assertTrue(DefeatedHullGate.SINGULARITY.isMet(sector));
    }

    @Test
    void aSaveThatAlreadyBeatTheSingularityIsRecognisedByTheGenesisWreck() {
        addWreck(RandomAssortmentCompat.GENESIS_WRECK_VARIANT_ID);

        AbyssSingularity.checkSaveOnLoad(sector);

        assertTrue(DefeatedHullGate.SINGULARITY.isMet(sector));
    }

    @Test
    void aSaveWithoutEitherSignStaysGated() {
        addWreck("onslaught_Hull");

        AbyssSingularity.checkSaveOnLoad(sector);

        assertFalse(DefeatedHullGate.SINGULARITY.isMet(sector));
        assertTrue(SkillTypeUnlockStatus.isLocked(ABYSS_GATE, null));
    }
}
