package exiledsector.effects;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.compat.MagicLibCompat;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.InstalledHullMods;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.magiclib.util.MagicIncompatibleHullmods;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PhantomConflictWatchTest {

    private static final String SAFETY_OVERRIDES = "safetyoverrides";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        game.settings();
    }

    @AfterEach
    void tearDown() {
        MagicIncompatibleHullmods.clearData();
    }

    private static ShipVariantAPI variant(String hullId, List<String> hullMods, Set<String> builtIns) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getHullId()).thenReturn(hullId);
        when(hullSpec.isBuiltInMod(anyString())).thenAnswer(invocation -> builtIns.contains(invocation.<String>getArgument(0)));
        when(variant.getHullSpec()).thenReturn(hullSpec);
        when(variant.getHullMods()).thenAnswer(invocation -> new LinkedHashSet<>(hullMods));
        when(variant.hasHullMod(anyString())).thenAnswer(invocation -> hullMods.contains(invocation.<String>getArgument(0)));
        when(variant.getPermaMods()).thenReturn(new LinkedHashSet<>());
        when(variant.getSMods()).thenReturn(new LinkedHashSet<>());
        when(variant.hasTag(InstalledHullMods.tag(SAFETY_OVERRIDES))).thenReturn(true);
        return variant;
    }

    private static ShipVariantAPI attemptedRemoval(String hullId, String cause, boolean causeBuiltIn) {
        List<String> hullMods = new ArrayList<>(List.of(SAFETY_OVERRIDES, cause, MagicLibCompat.WARNING_HULLMOD_ID));
        ShipVariantAPI variant = variant(hullId, hullMods, causeBuiltIn ? Set.of(cause) : Set.of());
        MagicIncompatibleHullmods.removeHullmodWithWarning(variant, SAFETY_OVERRIDES, cause);
        return variant;
    }

    private static FleetMemberAPI member(String memberId) {
        return TestMember.member(memberId).build();
    }

    private ShipSkillData treeWithOverrides(String memberId) {
        return treeWith(memberId, TestTrees.type("safety_overrides", "Safety Overrides", SkillTier.NOTABLE).effects(List.of())
                .phantomHullModIds(List.of(SAFETY_OVERRIDES)).build());
    }

    private ShipSkillData treeWith(String memberId, SkillType overridesType) {
        SkillType rootType = TestTrees.registered(TestTrees.type("root", "Root", SkillTier.ROOT).effects(List.of()).build());
        SkillType plainType = TestTrees.registered(TestTrees.type("plain", "Plain", SkillTier.SMALL).effects(List.of()).build());
        TestTrees.registered(overridesType);
        SkillNode root = TestTrees.node("root_1", rootType, "overrides_1");
        SkillNode overrides = TestTrees.node("overrides_1", overridesType, "root_1", "beyond_1");
        SkillNode beyond = TestTrees.node("beyond_1", plainType, "overrides_1");
        ShipSkillData data = ShipSkillDataManager.get(memberId);
        ShipTrees.chooseStartingRoot(data, root);
        ShipTrees.allocate(data, overrides, 3);
        ShipTrees.allocate(data, beyond, 3);
        return data;
    }

    private void playerFleetHolds(FleetMemberAPI... members) {
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(members));
    }

    private static FleetMemberAPI fittedMember(String memberId, ShipVariantAPI variant) {
        return TestMember.member(memberId).variant(variant).build();
    }

    @Test
    void aQueuedRevertRemovesTheProvidingNodeAndWhatDependedOnIt() {
        ShipSkillData data = treeWithOverrides("ship-a");
        ShipVariantAPI variant = attemptedRemoval("cetan", "csp_cetanframe", true);
        playerFleetHolds(fittedMember("ship-a", variant));
        PhantomConflictWatch.inspect(member("ship-a"), variant, Set.of(SAFETY_OVERRIDES), true);

        try (MockedStatic<ShipTreeSync> sync = Mockito.mockStatic(ShipTreeSync.class)) {
            assertTrue(PhantomConflictWatch.applyPendingReverts("ship-a"));
        }

        assertTrue(data.isAllocated("root_1"));
        assertFalse(data.isAllocated("overrides_1"));
        assertFalse(data.isAllocated("beyond_1"));
        assertFalse(PhantomConflictWatch.hasPendingReverts());
    }
}
