package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class NpcBuildaroundFixture {

    private final String id;
    private List<NpcRequiredNode> nodes = List.of();
    private NpcWingRule wings = NpcWingRule.NONE;
    private NpcWeaponRules weaponRules = NpcWeaponRules.NONE;
    private Map<String, Float> weaponLean = Map.of();
    private Map<String, Float> treeFocus = Map.of();
    private Set<String> preferredHullModIds = Set.of();
    private Set<HullSize> hullSizes = Set.of();
    private NpcTechLevel root;
    private float criticalStrikeChance;
    private NpcAuraRule auraRule = NpcAuraRule.NONE;

    private NpcBuildaroundFixture(String id) {
        this.id = id;
    }

    public static NpcBuildaroundFixture buildaround(String id) {
        return new NpcBuildaroundFixture(id);
    }

    public NpcBuildaroundFixture nodes(String... nodeEntries) {
        nodes = Stream.of(nodeEntries).map(NpcRequiredNode::parse).toList();
        return this;
    }

    public NpcBuildaroundFixture wings(String... wingIds) {
        wings = new NpcWingRule(List.of(wingIds), null, null);
        return this;
    }

    public NpcBuildaroundFixture wingRole(WingRole role) {
        wings = new NpcWingRule(List.of(), null, role);
        return this;
    }

    public NpcBuildaroundFixture weaponRules(String... ruleTexts) {
        weaponRules = new NpcWeaponRules(Stream.of(ruleTexts).map(NpcWeaponRule::parse).toList());
        return this;
    }

    public NpcBuildaroundFixture weaponLean(Map<String, Float> weaponLean) {
        this.weaponLean = weaponLean;
        return this;
    }

    public NpcBuildaroundFixture treeFocus(Map<String, Float> treeFocus) {
        this.treeFocus = treeFocus;
        return this;
    }

    public NpcBuildaroundFixture preferredHullMods(String... hullModIds) {
        preferredHullModIds = Set.of(hullModIds);
        return this;
    }

    public NpcBuildaroundFixture hullSizes(HullSize... hullSizes) {
        this.hullSizes = Set.of(hullSizes);
        return this;
    }

    public NpcBuildaroundFixture root(NpcTechLevel root) {
        this.root = root;
        return this;
    }

    public NpcBuildaroundFixture criticalStrikeChance(float criticalStrikeChance) {
        this.criticalStrikeChance = criticalStrikeChance;
        return this;
    }

    public NpcBuildaroundFixture auraRule(NpcAuraRule auraRule) {
        this.auraRule = auraRule;
        return this;
    }

    public NpcBuildaround build() {
        return new NpcBuildaround(id, nodes, wings, null, weaponRules, weaponLean, treeFocus, List.of(), null, hullSizes, root,
                NpcBuildaround.ANY_D_MODS, preferredHullModIds, criticalStrikeChance, auraRule);
    }
}
