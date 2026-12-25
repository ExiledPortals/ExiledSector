package exiledsector.effectsource.phantom;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI.CoreUITradeMode;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import exiledsector.effectsource.CampaignAdvancingHullModEffect;
import exiledsector.effectsource.RecordingFleetHullModEffect;
import exiledsector.effectsource.RecordingHullModEffect;
import exiledsector.effectsource.WrappingHullModEffect;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class PhantomHullModsTest {

    private static final String HULL_MOD = "safetyoverrides";

    @RegisterExtension
    final TestGame game = new TestGame();

    private SettingsAPI settings;
    private HullModSpecAPI spec;
    private String effectClass;
    private HullModEffect createdEffect;

    @BeforeEach
    void setUp() {
        RecordingHullModEffect.CALLS.clear();
        settings = game.settings();
        spec = game.hullMod(HULL_MOD);
        effectClass = RecordingHullModEffect.class.getName();
        when(spec.getEffectClass()).thenAnswer(invocation -> effectClass);
        doAnswer(invocation -> {
            effectClass = invocation.getArgument(0);
            return null;
        }).when(spec).setEffectClass(anyString());
    }

    private void engineCreatesEffectsLazily() {
        when(spec.getEffect()).thenAnswer(invocation -> {
            if (createdEffect == null) {
                createdEffect = effectClass.equals(PhantomHullModEffect.class.getName())
                        ? new PhantomHullModEffect() : new RecordingHullModEffect();
                createdEffect.init(spec);
            }
            return createdEffect;
        });
    }

    private static ShipAPI shipWith(boolean phantom) {
        TestVariant variant = TestVariant.variant();
        if (phantom) {
            variant.tags("exiledSector_installed_" + HULL_MOD);
        }
        return TestShip.ship().variant(variant.build()).build();
    }

    @Test
    void aHullModWhoseEffectTheGameHasNotCreatedYetBecomesAPhantomWrappingTheVanillaEffect() {
        engineCreatesEffectsLazily();

        PhantomHullMods.install(List.of(HULL_MOD));

        assertTrue(PhantomHullMods.isActive(HULL_MOD));
        assertInstanceOf(PhantomHullModEffect.class, createdEffect);
    }

    @Test
    void aHullModWhoseEffectAlreadyExistsIsLeftAloneAndNodesWillNotPlaceIt() {
        createdEffect = new RecordingHullModEffect();
        when(spec.getEffect()).thenReturn(createdEffect);

        PhantomHullMods.install(List.of(HULL_MOD));

        assertFalse(PhantomHullMods.isActive(HULL_MOD));
        assertEquals(RecordingHullModEffect.class.getName(), effectClass);
    }

    @Test
    void aWrapperThatCouldNotRecreateTheVanillaEffectIsNeverTreatedAsActive() {
        when(spec.getEffect()).thenReturn(new PhantomHullModEffect());

        PhantomHullMods.install(List.of(HULL_MOD));

        assertFalse(PhantomHullMods.isActive(HULL_MOD));
    }

    @Test
    void aFailureWhileTheGameCreatesTheEffectRevertsToTheVanillaClass() {
        when(spec.getEffect()).thenThrow(new IllegalStateException("script failed"));

        PhantomHullMods.install(List.of(HULL_MOD));

        assertFalse(PhantomHullMods.isActive(HULL_MOD));
        assertEquals(RecordingHullModEffect.class.getName(), effectClass);
    }

    @Test
    void aHullModWithAFleetEffectIsNeverSwappedBecauseTheGameCreatesThatEffectSeparately() {
        effectClass = RecordingFleetHullModEffect.class.getName();

        PhantomHullMods.install(List.of(HULL_MOD));

        assertFalse(PhantomHullMods.isActive(HULL_MOD));
        assertEquals(RecordingFleetHullModEffect.class.getName(), effectClass);
        verify(spec, never()).getEffect();
    }

    @Test
    void passthroughNodesReachTheVanillaEffectBehindTheWrapper() {
        engineCreatesEffectsLazily();
        PhantomHullMods.install(List.of(HULL_MOD));

        assertInstanceOf(RecordingHullModEffect.class, WrappingHullModEffect.unwrapped(createdEffect));
        HullModEffect plain = new RecordingHullModEffect();
        assertEquals(plain, WrappingHullModEffect.unwrapped(plain));
    }

    @Test
    void anyHullModListRebuiltWithThisHullModAsksForTheRefitHidePass() {
        engineCreatesEffectsLazily();
        PhantomHullMods.install(List.of(HULL_MOD));
        SectorAPI sector = game.sector();
        game.global().when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);

        createdEffect.getDisplayCategoryIndex();

        verify(sector).addTransientScript(any());
    }

    @Test
    void aMissingHullModOrEffectClassIsNeverSwapped() {
        when(settings.getHullModSpec(HULL_MOD)).thenReturn(null);
        PhantomHullMods.install(List.of(HULL_MOD));
        assertFalse(PhantomHullMods.isActive(HULL_MOD));

        when(settings.getHullModSpec(HULL_MOD)).thenReturn(spec);
        effectClass = "no.such.EffectClass";
        PhantomHullMods.install(List.of(HULL_MOD));
        assertFalse(PhantomHullMods.isActive(HULL_MOD));
        verify(spec, never()).getEffect();
    }

    @Test
    void realCopiesKeepEveryVanillaBehaviour() {
        engineCreatesEffectsLazily();
        PhantomHullMods.install(List.of(HULL_MOD));
        ShipAPI ship = shipWith(false);

        createdEffect.applyEffectsBeforeShipCreation(HullSize.CRUISER, ship.getMutableStats(), HULL_MOD);
        createdEffect.advanceInCombat(ship, 0.1f);

        assertEquals(List.of("before:" + HULL_MOD, "advance"), RecordingHullModEffect.CALLS);
        assertFalse(createdEffect.isApplicableToShip(ship));
        assertTrue(createdEffect.shouldAddDescriptionToTooltip(HullSize.CRUISER, ship, false));
    }

    @Test
    void campaignAdvanceSkipsTheVariantCheckWhenTheVanillaEffectHasNoCampaignAdvance() {
        engineCreatesEffectsLazily();
        PhantomHullMods.install(List.of(HULL_MOD));
        FleetMemberAPI member = TestMember.create();

        createdEffect.advanceInCampaign(member, 0.1f);

        verify(member, never()).getVariant();
    }

    @Test
    void campaignAdvanceReachesAVanillaEffectThatHasOneOnlyOnRealCopies() {
        effectClass = CampaignAdvancingHullModEffect.class.getName();
        engineCreatesEffectsLazily();
        PhantomHullMods.install(List.of(HULL_MOD));
        FleetMemberAPI realCopy = TestMember.member().variant(shipWith(false).getVariant()).build();
        FleetMemberAPI phantomCopy = TestMember.member().variant(shipWith(true).getVariant()).build();

        createdEffect.advanceInCampaign(realCopy, 0.1f);
        createdEffect.advanceInCampaign(phantomCopy, 0.1f);

        assertEquals(List.of("campaignAdvance"), RecordingHullModEffect.CALLS);
    }

    @Test
    void phantomCopiesPlacedByTheSkillTreeDoNothingAndCannotBeRemoved() {
        engineCreatesEffectsLazily();
        PhantomHullMods.install(List.of(HULL_MOD));
        ShipAPI ship = shipWith(true);
        MutableShipStatsAPI stats = ship.getMutableStats();
        ShipVariantAPI variant = ship.getVariant();
        FleetMemberAPI member = TestMember.create();
        when(stats.getFleetMember()).thenReturn(member);

        createdEffect.applyEffectsBeforeShipCreation(HullSize.CRUISER, stats, HULL_MOD);
        createdEffect.advanceInCombat(ship, 0.1f);

        assertTrue(RecordingHullModEffect.CALLS.isEmpty());
        verify(variant, never()).addPermaMod(HULL_MOD);
        assertTrue(createdEffect.isApplicableToShip(ship));
        assertFalse(createdEffect.shouldAddDescriptionToTooltip(HullSize.CRUISER, ship, false));
        assertFalse(createdEffect.canBeAddedOrRemovedNow(ship, null, CoreUITradeMode.OPEN));
        assertFalse(createdEffect.hasSModEffectSection(HullSize.CRUISER, ship, false));
    }

    @Test
    void theGamesOpCostPassNeverEditsTheVariantBecauseItWouldResetTheGamesOpCostCache() {
        engineCreatesEffectsLazily();
        PhantomHullMods.install(List.of(HULL_MOD));
        ShipAPI ship = shipWith(true);

        createdEffect.applyEffectsBeforeShipCreation(HullSize.CRUISER, ship.getMutableStats(), HULL_MOD);

        verify(ship.getVariant(), never()).addPermaMod(anyString());
    }
}
