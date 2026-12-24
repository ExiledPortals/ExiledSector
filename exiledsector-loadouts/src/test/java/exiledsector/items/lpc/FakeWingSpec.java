package exiledsector.items.lpc;

import com.fs.starfarer.api.ModSpecAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.FormationType;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FakeWingSpec implements FighterWingSpecAPI {

    private int numFighters;
    private FormationType formation;
    private WingRole role;
    private String roleDesc;
    private String variantId;
    private String id;
    private float refitTime;
    private int fleetPoints;
    private float baseValue;
    private float range;
    private float attackRunRange;
    private float attackPositionOffset;
    private float rarity;
    private float opCost;
    private Set<String> tags = new LinkedHashSet<>();
    private int tier;
    private String autofitCategory;
    private List<String> autofitPriorityCategories;
    private ModSpecAPI sourceMod;
    private Map<String, ShipVariantAPI> fighterTable = new LinkedHashMap<>();

    public FakeWingSpec() {
    }

    public static FakeWingSpec wing(String wingId, WingRole role) {
        FakeWingSpec spec = new FakeWingSpec();
        spec.id = wingId;
        spec.role = role;
        spec.numFighters = 3;
        spec.refitTime = 10f;
        spec.range = 4000f;
        spec.opCost = 10f;
        spec.baseValue = 5000f;
        spec.variantId = wingId + "_variant";
        String hullId = wingId.replace("_wing", "");
        return spec.withVariant(TestVariant.variant().hullVariantId(spec.variantId)
                .hullSpec(TestHullSpec.hullSpec(hullId).hullName(hullId).hullSize(HullSize.FIGHTER).build()).build());
    }

    public FakeWingSpec withVariant(ShipVariantAPI fighterVariant) {
        fighterTable.put(variantId, fighterVariant);
        return this;
    }

    void resolveFightersIn(Map<String, ShipVariantAPI> sharedFighterTable) {
        sharedFighterTable.putAll(fighterTable);
        fighterTable = sharedFighterTable;
    }

    public FakeWingSpec tagged(String tag) {
        tags.add(tag);
        return this;
    }

    public FakeWingSpec costing(float cost) {
        opCost = cost;
        return this;
    }

    public FakeWingSpec cachingAutofit(String category) {
        autofitCategory = category;
        autofitPriorityCategories = List.of(category);
        return this;
    }

    @Override
    public boolean isBomber() {
        return role == WingRole.BOMBER;
    }

    @Override
    public boolean isAssault() {
        return role == WingRole.ASSAULT;
    }

    @Override
    public boolean isSupport() {
        return role == WingRole.SUPPORT;
    }

    @Override
    public boolean isInterceptor() {
        return role == WingRole.INTERCEPTOR;
    }

    @Override
    public boolean isRegularFighter() {
        return role == WingRole.FIGHTER;
    }

    @Override
    public WingRole getRole() {
        return role;
    }

    @Override
    public void setRole(WingRole wingRole) {
        role = wingRole;
    }

    @Override
    public FormationType getFormation() {
        return formation;
    }

    @Override
    public void setFormation(FormationType formationType) {
        formation = formationType;
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public void setId(String wingId) {
        id = wingId;
    }

    @Override
    public int getNumFighters() {
        return numFighters;
    }

    @Override
    public void setNumFighters(int fighterCount) {
        numFighters = fighterCount;
    }

    @Override
    public String getVariantId() {
        return variantId;
    }

    @Override
    public void setVariantId(String fighterVariantId) {
        variantId = fighterVariantId;
    }

    @Override
    public float getRefitTime() {
        return refitTime;
    }

    @Override
    public void setRefitTime(float seconds) {
        refitTime = seconds;
    }

    @Override
    public int getFleetPoints() {
        return fleetPoints;
    }

    @Override
    public void setFleetPoints(int points) {
        fleetPoints = points;
    }

    @Override
    public float getBaseValue() {
        return baseValue;
    }

    @Override
    public void setBaseValue(float value) {
        baseValue = value;
    }

    @Override
    public ShipVariantAPI getVariant() {
        return fighterTable.get(variantId);
    }

    @Override
    public float getAttackRunRange() {
        return attackRunRange;
    }

    @Override
    public void setAttackRunRange(float attackRange) {
        attackRunRange = attackRange;
    }

    @Override
    public Set<String> getTags() {
        return tags;
    }

    @Override
    public void addTag(String tag) {
        tags.add(tag);
    }

    @Override
    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    @Override
    public int getTier() {
        return tier;
    }

    @Override
    public void setTier(int wingTier) {
        tier = wingTier;
    }

    @Override
    public String getRoleDesc() {
        return roleDesc;
    }

    @Override
    public void setRoleDesc(String description) {
        roleDesc = description;
    }

    @Override
    public float getRarity() {
        return rarity;
    }

    @Override
    public void setRarity(float wingRarity) {
        rarity = wingRarity;
    }

    @Override
    public String getWingName() {
        return getVariant().getHullSpec().getHullName() + " Wing";
    }

    @Override
    public String getAutofitCategory() {
        return autofitCategory;
    }

    @Override
    public List<String> getAutofitCategoriesInPriorityOrder() {
        return autofitPriorityCategories;
    }

    @Override
    public float getAttackPositionOffset() {
        return attackPositionOffset;
    }

    @Override
    public void setAttackPositionOffset(float offset) {
        attackPositionOffset = offset;
    }

    @Override
    public void setOpCost(float cost) {
        opCost = cost;
    }

    @Override
    public float getOpCost(MutableShipStatsAPI stats) {
        return Math.max(0f, Math.round(opCost));
    }

    @Override
    public void resetAutofitPriorityCategories() {
        autofitPriorityCategories = null;
    }

    @Override
    public float getRange() {
        return range;
    }

    @Override
    public void setRange(float engagementRange) {
        range = engagementRange;
    }

    @Override
    public ModSpecAPI getSourceMod() {
        return sourceMod;
    }
}
