package exiledsector.items.subroutine;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.allocation.AllocatedSkillEffects;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.placed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmptyShellsTest {

    private static final String AXION = "axion";
    private static final String RETIRED_EVERY_AFFINITY_EFFECT = "EVERY_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE";
    private static final List<SpecialSkillEffect> EMPTY_SHELL_EFFECTS = List.of(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE,
            SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE, SpecialSkillEffect.MIDLINE_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE);
    private static final List<SpecialSkillEffect> AFFINITIES = List.of(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT,
            SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT, SpecialSkillEffect.MIDLINE_AFFINITY_FLAT);

    @RegisterExtension
    final SocketTreeFixture socketTree = new SocketTreeFixture();

    private SkillNode socket;
    private SkillNode nearNotable;
    private SkillNode nearSmall;
    private SkillNode secondNearSmall;

    @BeforeEach
    void setUp() throws Exception {
        SkillTree.registerType(type("hull_notable", SkillTier.NOTABLE));
        SkillTree.registerType(type("hull_small", SkillTier.SMALL));
        SkillTree.registerType(new SkillType.Builder("socket_type", "Socket", "a.png", SkillTier.SOCKET).build());
        socket = placed("socket", "socket_type", 0f, 0f);
        nearNotable = placed("near_notable", "hull_notable", 100f, 0f);
        nearSmall = placed("near_small", "hull_small", -100f, 0f);
        secondNearSmall = placed("second_near_small", "hull_small", 0f, 100f);
        placed("far_notable", "hull_notable", 5000f, 0f);
        TestItemRows.register(new JSONArray().put(ItemFixtures.subroutineRow(AXION, SubroutineKind.UNIQUE).put("unique", "true")
                .put("lines", "LOW_TECH_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE:1:1; HIGH_TECH_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE:1:1; "
                        + "MIDLINE_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE:1:1")
                .put(SubroutineDefinitions.MECHANIC_COLUMN, ItemDefinition.ONE_OF_MECHANIC).put("source", "faction:stargazer")));
        socketTree.loadUniqueRadii(new JSONArray().put(new JSONObject().put("id", AXION).put(UniqueSubroutineRadii.RADIUS_COLUMN, "extra_large")));
        NodeGrantLinks.install();
    }

    private static SkillType type(String id, SkillTier tier) {
        return new SkillType.Builder(id, id, "a.png", tier).effects(List.of(new SkillTypeEffect(SkillEffect.byName("HULL_MULT"), 5f))).build();
    }

    private static Item axion(long seed) {
        return ItemStore.get().add(ItemData.rolled(ItemDefinitions.get(AXION), seed));
    }

    private static SkillEffect keptEffect(Item axion) {
        List<SkillTypeEffect> effects = axion.skillEffects();
        assertEquals(1, effects.size());
        return effects.get(0).effect();
    }

    private static float total(List<SkillTypeEffect> effects, SkillEffect effect) {
        return effects.stream().filter(applied -> applied.effect() == effect).map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);
    }

    @Test
    void anEmptyShellIsBornCorruptedAndGrantsNoNodes() {
        Item axion = axion(1L);
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, socket, 0);
        ShipTrees.allocate(data, nearSmall, 0);
        data.socketItem(socket.getId(), axion.id());

        assertTrue(axion.corrupted());
        assertTrue(EmptyShells.isEmptyShell(axion));
        assertEquals(List.of(nearSmall.getId(), secondNearSmall.getId()), EmptyShells.radiusNodeIds(axion, socket.getId()));
        assertEquals(Map.of(), ShipTreeLinks.grantedNodesBySocket(data));
        assertFalse(data.isFreeNode(nearSmall.getId()));
    }

    @Test
    void eachDropKeepsOneAffinityLinePickedAtRandom() {
        Set<SkillEffect> kept = new HashSet<>();
        for (long seed = 0L; seed < 64L; seed++) {
            kept.add(keptEffect(axion(seed)));
        }

        assertEquals(new HashSet<>(EMPTY_SHELL_EFFECTS), kept);
    }

    @Test
    void allocatedSmallNodesInTheRadiusGrantNothingAndEverySmallNodeThereAddsToTheKeptAffinityOnly() {
        Item axion = axion(1L);
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, socket, 0);
        ShipTrees.allocate(data, nearNotable, 0);
        ShipTrees.allocate(data, nearSmall, 0);
        data.socketItem(socket.getId(), axion.id());
        SkillEffect keptAffinity = EmptyShells.affinityOf(keptEffect(axion));

        List<SkillTypeEffect> effects = AllocatedSkillEffects.treeEffects(data, AllocatedNode.of(data), HullSize.CRUISER);

        assertTrue(RadiusUniques.of(data).silences(nearSmall.getId()));
        assertFalse(RadiusUniques.of(data).silences(nearNotable.getId()));
        assertEquals(5f, total(effects, SkillEffect.byName("HULL_MULT")), 1e-4f);
        for (SkillEffect affinity : AFFINITIES) {
            assertEquals(affinity == keptAffinity ? 2f : 0f, total(effects, affinity), 1e-4f, affinity.name());
        }
    }

    @Test
    void aTuningNanoswarmDivinesADifferentAffinityThoughTheShellIsACorruptedUnique() {
        Item axion = axion(1L);
        SkillEffect before = keptEffect(axion);

        assertTrue(ItemCrafting.canUse(Nanoswarm.TUNING, axion, definition -> true));
        for (Nanoswarm other : EnumSet.complementOf(EnumSet.of(Nanoswarm.TUNING))) {
            assertFalse(ItemCrafting.canUse(other, axion, definition -> true), other.name());
        }
        assertSame(axion, ItemCrafting.tune(axion, new Random(7L), Set.of()));

        SkillEffect after = keptEffect(axion);
        assertNotEquals(before, after);
        assertTrue(EMPTY_SHELL_EFFECTS.contains(after));
        assertTrue(axion.corrupted());
    }

    @Test
    void aSavedShellWithTheRetiredEveryAffinityLineKeepsTheAffinityItsSeedWouldHaveRolled() {
        long seed = 42L;
        RolledModifier retired = new RolledModifier(RETIRED_EVERY_AFFINITY_EFFECT, ModifierSlot.PREFIX,
                List.of(new RolledLine(RETIRED_EVERY_AFFINITY_EFFECT, 3f)));

        Item loaded = ItemStore.get().add(new ItemData(AXION, seed, List.of(retired), null));

        assertEquals(keptEffect(axion(seed)), keptEffect(loaded));
        assertTrue(EmptyShells.isEmptyShell(loaded));
    }

    @Test
    void anUnallocatedSocketLeavesItsRadiusAlone() {
        Item axion = axion(1L);
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, nearSmall, 0);
        data.socketItem(socket.getId(), axion.id());

        assertFalse(RadiusUniques.of(data).silences(nearSmall.getId()));
    }
}
