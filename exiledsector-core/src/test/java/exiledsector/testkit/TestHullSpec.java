package exiledsector.testkit;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShieldSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.loading.WeaponSlotAPI;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

public final class TestHullSpec {

    private String hullId = "test_hull";
    private String baseHullId;
    private boolean baseHullIdSet;
    private String shipSystemId;
    private float minCrew;
    private float suppliesToRecover;
    private float fluxDissipation;
    private String hullName = "Test";
    private HullSize hullSize = HullSize.FRIGATE;
    private ShieldType shieldType = ShieldType.NONE;
    private float shieldArc;
    private final List<String> builtInMods = new ArrayList<>();
    private final List<String> builtInWings = new ArrayList<>();
    private final LinkedHashMap<String, String> builtInWeaponIdsBySlot = new LinkedHashMap<>();
    private final Set<String> tags = new LinkedHashSet<>();
    private final EnumSet<ShipTypeHints> hints = EnumSet.noneOf(ShipTypeHints.class);
    private String designation = "";
    private String manufacturer = "";
    private int ordnancePoints;
    private int fleetPoints;
    private int fighterBays;
    private boolean dHull;
    private Float maxSpeed;
    private final List<WeaponSlotAPI> weaponSlots = new ArrayList<>();

    private TestHullSpec() {
    }

    public static TestHullSpec hullSpec() {
        return new TestHullSpec();
    }

    public static TestHullSpec hullSpec(String hullId) {
        return new TestHullSpec().hullId(hullId);
    }

    public static ShipHullSpecAPI of(HullSize hullSize) {
        return hullSpec().hullSize(hullSize).build();
    }

    public TestHullSpec hullId(String hullId) {
        this.hullId = hullId;
        return this;
    }

    public TestHullSpec baseHullId(String baseHullId) {
        this.baseHullId = baseHullId;
        this.baseHullIdSet = true;
        return this;
    }

    public TestHullSpec hullName(String hullName) {
        this.hullName = hullName;
        return this;
    }

    public TestHullSpec hullSize(HullSize hullSize) {
        this.hullSize = hullSize;
        return this;
    }

    public TestHullSpec shieldType(ShieldType shieldType) {
        this.shieldType = shieldType;
        return this;
    }

    public TestHullSpec frontShield(float arc) {
        this.shieldType = ShieldType.FRONT;
        this.shieldArc = arc;
        return this;
    }

    public TestHullSpec phase() {
        this.shieldType = ShieldType.PHASE;
        return this;
    }

    public TestHullSpec builtInMods(String... hullModIds) {
        builtInMods.addAll(Arrays.asList(hullModIds));
        return this;
    }

    public TestHullSpec builtInWings(String... wingIds) {
        builtInWings.addAll(Arrays.asList(wingIds));
        return this;
    }

    public TestHullSpec builtInWeapon(String slotId, String weaponId) {
        builtInWeaponIdsBySlot.put(slotId, weaponId);
        return this;
    }

    public TestHullSpec tags(String... hullTags) {
        tags.addAll(Arrays.asList(hullTags));
        return this;
    }

    public TestHullSpec hints(ShipTypeHints... typeHints) {
        hints.addAll(Arrays.asList(typeHints));
        return this;
    }

    public TestHullSpec designation(String designation) {
        this.designation = designation;
        return this;
    }

    public TestHullSpec manufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
        return this;
    }

    public TestHullSpec ordnancePoints(int ordnancePoints) {
        this.ordnancePoints = ordnancePoints;
        return this;
    }

    public TestHullSpec fighterBays(int fighterBays) {
        this.fighterBays = fighterBays;
        return this;
    }

    public TestHullSpec fleetPoints(int fleetPoints) {
        this.fleetPoints = fleetPoints;
        return this;
    }

    public TestHullSpec shipSystemId(String shipSystemId) {
        this.shipSystemId = shipSystemId;
        return this;
    }

    public TestHullSpec minCrew(float minCrew) {
        this.minCrew = minCrew;
        return this;
    }

    public TestHullSpec suppliesToRecover(float suppliesToRecover) {
        this.suppliesToRecover = suppliesToRecover;
        return this;
    }

    public TestHullSpec weaponSlots(WeaponSlotAPI... slots) {
        weaponSlots.addAll(Arrays.asList(slots));
        return this;
    }

    public TestHullSpec fluxDissipation(float fluxDissipation) {
        this.fluxDissipation = fluxDissipation;
        return this;
    }

    public TestHullSpec dHull() {
        this.dHull = true;
        return this;
    }

    public TestHullSpec maxSpeed(float maxSpeed) {
        this.maxSpeed = maxSpeed;
        return this;
    }

    public HullSize hullSize() {
        return hullSize;
    }

    public ShipHullSpecAPI build() {
        ShipHullSpecAPI spec = TestMocks.mock(ShipHullSpecAPI.class);
        when(spec.getHullId()).thenReturn(hullId);
        when(spec.getBaseHullId()).thenReturn(baseHullIdSet ? baseHullId : hullId);
        AtomicReference<String> currentHullName = new AtomicReference<>(hullName);
        when(spec.getHullName()).thenAnswer(call -> currentHullName.get());
        when(spec.hasHullName()).thenAnswer(call -> !currentHullName.get().isEmpty());
        when(spec.getHullNameWithDashClass()).thenAnswer(call -> currentHullName.get() + "-class");
        doAnswer(call -> {
            currentHullName.set(call.getArgument(0));
            return null;
        }).when(spec).setHullName(anyString());
        when(spec.getHullSize()).thenReturn(hullSize);
        when(spec.getShieldType()).thenReturn(shieldType);
        when(spec.getDefenseType()).thenReturn(shieldType);
        when(spec.isPhase()).thenReturn(shieldType == ShieldType.PHASE);
        if (shieldArc > 0f) {
            ShieldSpecAPI shield = TestMocks.mock(ShieldSpecAPI.class);
            when(shield.getType()).thenReturn(shieldType);
            when(shield.getArc()).thenReturn(shieldArc);
            when(spec.getShieldSpec()).thenReturn(shield);
        }
        when(spec.getBuiltInMods()).thenReturn(builtInMods);
        when(spec.isBuiltInMod(anyString())).thenAnswer(call -> builtInMods.contains(call.<String>getArgument(0)));
        doAnswer(call -> builtInMods.add(call.getArgument(0))).when(spec).addBuiltInMod(anyString());
        when(spec.getBuiltInWings()).thenReturn(builtInWings);
        when(spec.isBuiltInWing(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) < builtInWings.size());
        when(spec.getBuiltInWeapons()).thenReturn(builtInWeaponIdsBySlot);
        when(spec.getTags()).thenReturn(tags);
        when(spec.hasTag(anyString())).thenAnswer(call -> tags.contains(call.<String>getArgument(0)));
        doAnswer(call -> tags.add(call.getArgument(0))).when(spec).addTag(anyString());
        when(spec.getHints()).thenReturn(hints);
        when(spec.getDesignation()).thenReturn(designation);
        when(spec.hasDesignation()).thenReturn(designation != null && !designation.isEmpty());
        when(spec.getManufacturer()).thenReturn(manufacturer);
        when(spec.getOrdnancePoints(any())).thenReturn(ordnancePoints);
        when(spec.getFighterBays()).thenReturn(fighterBays);
        when(spec.getFleetPoints()).thenReturn(fleetPoints);
        when(spec.isDHull()).thenReturn(dHull);
        when(spec.getShipSystemId()).thenReturn(shipSystemId);
        when(spec.getMinCrew()).thenReturn(minCrew);
        when(spec.getAllWeaponSlotsCopy()).thenAnswer(call -> new ArrayList<>(weaponSlots));
        Map<String, WeaponSlotAPI> weaponSlotsById = new HashMap<>();
        weaponSlots.forEach(slot -> weaponSlotsById.putIfAbsent(slot.getId(), slot));
        when(spec.getWeaponSlotAPI(anyString())).thenAnswer(call -> weaponSlotsById.get(call.<String>getArgument(0)));
        when(spec.getSuppliesToRecover()).thenReturn(suppliesToRecover);
        when(spec.getFluxDissipation()).thenReturn(fluxDissipation);
        if (maxSpeed != null) {
            ShipHullSpecAPI.EngineSpecAPI engineSpec = TestMocks.mock(ShipHullSpecAPI.EngineSpecAPI.class);
            when(engineSpec.getMaxSpeed()).thenReturn(maxSpeed);
            when(spec.getEngineSpec()).thenReturn(engineSpec);
        }
        return spec;
    }
}
