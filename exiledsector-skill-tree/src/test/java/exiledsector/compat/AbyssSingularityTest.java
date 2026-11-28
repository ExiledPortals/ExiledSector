package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModManagerAPI;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DerelictShipEntityPlugin;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial;
import exiledsector.MockSector;
import exiledsector.MockShips;
import exiledsector.skills.unlock.DefeatedHullGate;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionType;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AbyssSingularityTest {

    private static final List<UnlockCondition> ABYSS_GATE = List.of(UnlockCondition.modGate(UnlockConditionType.RAT_SINGULARITY_DEFEATED));

    private MockedStatic<LunaSettings> lunaSettingsMock;
    private MockSector mockSector;
    private SectorAPI sector;
    private MutableCharacterStatsAPI playerStats;
    private StarSystemAPI abyssSystem;

    @BeforeEach
    void setUp() {
        lunaSettingsMock = Mockito.mockStatic(LunaSettings.class);
        lunaSettingsMock.when(() -> LunaSettings.getBoolean(anyString(), anyString())).thenReturn(null);
        SettingsAPI settings = mock(SettingsAPI.class);
        ModManagerAPI modManager = mock(ModManagerAPI.class);
        when(settings.getModManager()).thenReturn(modManager);
        when(settings.getHullSpec(RandomAssortmentCompat.GENESIS_HULL_ID)).thenReturn(mock(ShipHullSpecAPI.class));
        AbyssSingularity.clearCachedDetection();
        when(modManager.isModEnabled(RandomAssortmentCompat.MOD_ID)).thenReturn(true);

        Map<String, Object> memoryValues = new HashMap<>();
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.getBoolean(anyString())).thenAnswer(invocation -> Boolean.TRUE.equals(memoryValues.get(invocation.getArgument(0))));
        doAnswer(invocation -> memoryValues.put(invocation.getArgument(0), invocation.getArgument(1))).when(memory).set(anyString(), any());
        playerStats = mock(MutableCharacterStatsAPI.class);
        PersonAPI player = mock(PersonAPI.class);
        when(player.getStats()).thenReturn(playerStats);
        abyssSystem = mock(StarSystemAPI.class);
        mockSector = new MockSector();
        sector = mockSector.sector;
        when(sector.getMemoryWithoutUpdate()).thenReturn(memory);
        when(sector.getPlayerPerson()).thenReturn(player);
        when(sector.getStarSystems()).thenReturn(List.of(mock(StarSystemAPI.class), abyssSystem));

        mockSector.global.when(Global::getSettings).thenReturn(settings);
    }

    @AfterEach
    void tearDown() {
        AbyssSingularity.clearCachedDetection();
        mockSector.close();
        lunaSettingsMock.close();
    }

    private static FleetMemberAPI shipOfHull(String hullId) {
        MockShips.MemberBuilder member = MockShips.member();
        when(member.hullSpec().getHullId()).thenReturn(hullId);
        when(member.hullSpec().getBaseHullId()).thenReturn(hullId);
        return member.build();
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
        when(Global.getSettings().getHullSpec(RandomAssortmentCompat.GENESIS_HULL_ID)).thenReturn(null);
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
