package exiledsector.testkit;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public final class TestWingSpec {

    private String wingId = "test_wing";
    private WingRole role = WingRole.FIGHTER;
    private float opCost;
    private int tier;
    private float rarity = 1f;
    private Float fighterMinCrew;
    private final Set<String> tags = new LinkedHashSet<>();

    private TestWingSpec() {
    }

    public static TestWingSpec wing(String wingId) {
        TestWingSpec builder = new TestWingSpec();
        builder.wingId = wingId;
        return builder;
    }

    public TestWingSpec role(WingRole role) {
        this.role = role;
        return this;
    }

    public TestWingSpec opCost(float opCost) {
        this.opCost = opCost;
        return this;
    }

    public TestWingSpec tier(int tier) {
        this.tier = tier;
        return this;
    }

    public TestWingSpec rarity(float rarity) {
        this.rarity = rarity;
        return this;
    }

    public TestWingSpec fighterMinCrew(float minCrew) {
        this.fighterMinCrew = minCrew;
        return this;
    }

    public TestWingSpec tags(String... wingTags) {
        tags.addAll(Arrays.asList(wingTags));
        return this;
    }

    public FighterWingSpecAPI build() {
        FighterWingSpecAPI spec = TestMocks.mock(FighterWingSpecAPI.class);
        when(spec.getId()).thenReturn(wingId);
        when(spec.getWingName()).thenReturn(wingId);
        when(spec.getRole()).thenReturn(role);
        when(spec.getOpCost(any())).thenReturn(opCost);
        when(spec.getTier()).thenReturn(tier);
        when(spec.getRarity()).thenReturn(rarity);
        when(spec.getTags()).thenReturn(Collections.unmodifiableSet(new LinkedHashSet<>(tags)));
        when(spec.hasTag(anyString())).thenAnswer(call -> tags.contains(call.<String>getArgument(0)));
        if (fighterMinCrew != null) {
            ShipVariantAPI fighterVariant = TestVariant.of(TestHullSpec.hullSpec(wingId + "_fighter").hullSize(HullSize.FIGHTER).minCrew(fighterMinCrew)
                    .build());
            when(spec.getVariant()).thenReturn(fighterVariant);
        }
        return spec;
    }
}
