package exiledsector.testkit;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public final class TestWingSpec {

    private static final Pattern AUTOFIT_CATEGORY_TAG = Pattern.compile("([a-z_]+?)(\\d+)");

    private String wingId = "test_wing";
    private WingRole role = WingRole.FIGHTER;
    private float opCost;
    private int tier;
    private float rarity = 1f;
    private Float fighterMinCrew;
    private ShipVariantAPI fighterVariant;
    private int fighters = 1;
    private float refitTime;
    private float range;
    private int fleetPoints;
    private final Set<String> tags = new LinkedHashSet<>();

    private record AutofitTag(String category, int level) {
    }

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

    public TestWingSpec fighterVariant(ShipVariantAPI variant) {
        this.fighterVariant = variant;
        return this;
    }

    public TestWingSpec fighters(int fighterCount) {
        this.fighters = fighterCount;
        return this;
    }

    public TestWingSpec refitTime(float refitSeconds) {
        this.refitTime = refitSeconds;
        return this;
    }

    public TestWingSpec range(float wingRange) {
        this.range = wingRange;
        return this;
    }

    public TestWingSpec fleetPoints(int points) {
        this.fleetPoints = points;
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
        when(spec.isBomber()).thenReturn(role == WingRole.BOMBER);
        when(spec.isInterceptor()).thenReturn(role == WingRole.INTERCEPTOR);
        when(spec.isSupport()).thenReturn(role == WingRole.SUPPORT);
        when(spec.isAssault()).thenReturn(role == WingRole.ASSAULT);
        when(spec.isRegularFighter()).thenReturn(role == WingRole.FIGHTER);
        when(spec.getOpCost(any())).thenReturn(opCost);
        when(spec.getTier()).thenReturn(tier);
        when(spec.getRarity()).thenReturn(rarity);
        when(spec.getNumFighters()).thenReturn(fighters);
        when(spec.getRefitTime()).thenReturn(refitTime);
        when(spec.getRange()).thenReturn(range);
        when(spec.getFleetPoints()).thenReturn(fleetPoints);
        when(spec.getTags()).thenReturn(Collections.unmodifiableSet(new LinkedHashSet<>(tags)));
        when(spec.hasTag(anyString())).thenAnswer(call -> tags.contains(call.<String>getArgument(0)));
        List<String> autofitCategories = autofitCategoriesInPriorityOrder();
        when(spec.getAutofitCategory()).thenReturn(autofitCategories.isEmpty() ? null : autofitCategories.get(0));
        when(spec.getAutofitCategoriesInPriorityOrder()).thenReturn(autofitCategories);
        ShipVariantAPI variant = fighterVariant;
        if (variant == null && fighterMinCrew != null) {
            variant = TestVariant.of(TestHullSpec.hullSpec(wingId + "_fighter").hullSize(HullSize.FIGHTER).minCrew(fighterMinCrew).build());
        }
        if (variant != null) {
            String variantId = variant.getHullVariantId();
            when(spec.getVariant()).thenReturn(variant);
            when(spec.getVariantId()).thenReturn(variantId);
        }
        return spec;
    }

    private List<String> autofitCategoriesInPriorityOrder() {
        List<AutofitTag> autofitTags = new ArrayList<>();
        for (String tag : tags) {
            Matcher categoryTag = AUTOFIT_CATEGORY_TAG.matcher(tag);
            if (categoryTag.matches()) {
                autofitTags.add(new AutofitTag(categoryTag.group(1), Integer.parseInt(categoryTag.group(2))));
            }
        }
        autofitTags.sort(Comparator.comparingInt(AutofitTag::level).reversed());
        return autofitTags.stream().map(AutofitTag::category).distinct().toList();
    }
}
