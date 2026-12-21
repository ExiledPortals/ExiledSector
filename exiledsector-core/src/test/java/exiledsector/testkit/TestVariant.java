package exiledsector.testkit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.effects.ModuleHullMod;
import exiledsector.effects.ModuleLinks;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;

public final class TestVariant {

    private ShipHullSpecAPI hullSpec;
    private final TestHullSpec hullSpecBuilder = TestHullSpec.hullSpec();
    private VariantSource source = VariantSource.REFIT;
    private String hullVariantId = "test_variant";
    private final List<String> hullMods = new ArrayList<>();
    private final List<String> permaMods = new ArrayList<>();
    private final List<String> sMods = new ArrayList<>();
    private final List<String> tags = new ArrayList<>();
    private final List<String> wings = new ArrayList<>();
    private final Map<String, ShipVariantAPI> modulesBySlot = new LinkedHashMap<>();
    private final Map<String, WeaponSpecAPI> weaponsBySlot = new LinkedHashMap<>();
    private int fluxVents;
    private int fluxCapacitors;
    private String originalVariantId;
    private boolean cachesOpCostStats;

    private TestVariant() {
    }

    public static TestVariant variant() {
        return new TestVariant();
    }

    public static ShipVariantAPI create() {
        return variant().build();
    }

    public static ShipVariantAPI of(HullSize hullSize) {
        return variant().hullSize(hullSize).build();
    }

    public static ShipVariantAPI of(ShipHullSpecAPI hullSpec) {
        return variant().hullSpec(hullSpec).build();
    }

    public static ShipVariantAPI linkedModule(String parentMemberId) {
        return variant().hullSize(HullSize.CRUISER).tags(ModuleLinks.PARENT_TAG_PREFIX + parentMemberId).permaMods(ModuleHullMod.ID).build();
    }

    public TestVariant hullSpec(ShipHullSpecAPI hullSpec) {
        this.hullSpec = hullSpec;
        return this;
    }

    public TestVariant hullSize(HullSize hullSize) {
        hullSpecBuilder.hullSize(hullSize);
        return this;
    }

    public TestVariant hullId(String hullId) {
        hullSpecBuilder.hullId(hullId);
        return this;
    }

    public TestVariant builtInMods(String... hullModIds) {
        hullSpecBuilder.builtInMods(hullModIds);
        return this;
    }

    public TestVariant source(VariantSource source) {
        this.source = source;
        return this;
    }

    public TestVariant hullVariantId(String hullVariantId) {
        this.hullVariantId = hullVariantId;
        return this;
    }

    public TestVariant mods(String... hullModIds) {
        hullMods.addAll(Arrays.asList(hullModIds));
        return this;
    }

    public TestVariant permaMods(String... hullModIds) {
        permaMods.addAll(Arrays.asList(hullModIds));
        return this;
    }

    public TestVariant sMods(String... hullModIds) {
        sMods.addAll(Arrays.asList(hullModIds));
        return this;
    }

    public TestVariant tags(String... variantTags) {
        tags.addAll(Arrays.asList(variantTags));
        return this;
    }

    public TestVariant wings(String... wingIds) {
        wings.addAll(Arrays.asList(wingIds));
        return this;
    }

    public TestVariant weapon(String slotId, WeaponSpecAPI weaponSpec) {
        weaponsBySlot.put(slotId, weaponSpec);
        return this;
    }

    public TestVariant flux(int vents, int capacitors) {
        this.fluxVents = vents;
        this.fluxCapacitors = capacitors;
        return this;
    }

    public TestVariant originalVariant(String originalVariantId) {
        this.originalVariantId = originalVariantId;
        return this;
    }

    public TestVariant fluxVents(int ventCount) {
        this.fluxVents = ventCount;
        return this;
    }

    public TestVariant cachesOpCostStats() {
        this.cachesOpCostStats = true;
        return this;
    }

    public TestVariant module(String slotId, ShipVariantAPI moduleVariant) {
        modulesBySlot.put(slotId, moduleVariant);
        return this;
    }

    public ShipVariantAPI build() {
        VariantState state = new VariantState(hullSpec == null ? hullSpecBuilder.build() : hullSpec, source, hullVariantId);
        ShipVariantAPI variant = mock(ShipVariantAPI.class, TestMocks.settings().defaultAnswer(state));
        state.hullSpec.getBuiltInMods().forEach(state::addMod);
        hullMods.forEach(state::addMod);
        permaMods.forEach(hullModId -> state.addPermaMod(hullModId, false));
        sMods.forEach(hullModId -> state.addPermaMod(hullModId, true));
        state.tags.addAll(tags);
        state.fittedWings.addAll(wings);
        modulesBySlot.forEach(state::setModuleVariant);
        weaponsBySlot.forEach(state::fitWeapon);
        state.originalVariantId = originalVariantId;
        state.fluxVents = fluxVents;
        state.fluxCapacitors = fluxCapacitors;
        state.opCostStats = cachesOpCostStats ? new OpCostStatsCache() : null;
        return variant;
    }

    private static final class VariantState implements Answer<Object> {

        private ShipHullSpecAPI hullSpec;
        private VariantSource source;
        private String hullVariantId;
        private String displayName = "";
        private final Set<String> hullMods = new LinkedHashSet<>();
        private final Set<String> permaMods = new LinkedHashSet<>();
        private final LinkedHashSet<String> sMods = new LinkedHashSet<>();
        private final LinkedHashSet<String> sModdedBuiltIns = new LinkedHashSet<>();
        private final Set<String> suppressedMods = new LinkedHashSet<>();
        private final Set<String> tags = new LinkedHashSet<>();
        private final List<String> fittedWings = new ArrayList<>();
        private final Map<String, String> stationModules = new LinkedHashMap<>();
        private final Map<String, ShipVariantAPI> moduleVariants = new LinkedHashMap<>();
        private final Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
        private final Map<String, WeaponSpecAPI> knownWeaponsById = new LinkedHashMap<>();
        private String originalVariantId;
        private int fluxVents;
        private int fluxCapacitors;
        private OpCostStatsCache opCostStats;

        private VariantState(ShipHullSpecAPI hullSpec, VariantSource source, String hullVariantId) {
            this.hullSpec = hullSpec;
            this.source = source;
            this.hullVariantId = hullVariantId;
        }

        @Override
        public Object answer(InvocationOnMock invocation) throws Throwable {
            Object[] arguments = invocation.getArguments();
            switch (invocation.getMethod().getName()) {
                case "getHullSpec":
                    return hullSpec;
                case "setHullSpecAPI":
                    hullSpec = (ShipHullSpecAPI) arguments[0];
                    invalidateOpCostStats();
                    return null;
                case "getHullSize":
                    return hullSpec.getHullSize();
                case "getHints":
                    return hullSpec.getHints() == null ? EnumSet.noneOf(ShipHullSpecAPI.ShipTypeHints.class) : hullSpec.getHints();
                case "getSource":
                    return source;
                case "setSource":
                    source = (VariantSource) arguments[0];
                    return null;
                case "getHullVariantId":
                    return hullVariantId;
                case "setHullVariantId":
                    hullVariantId = (String) arguments[0];
                    return null;
                case "getDisplayName":
                    return displayName;
                case "setVariantDisplayName":
                    displayName = (String) arguments[0];
                    return null;
                case "getHullMods":
                    return hullMods;
                case "hasHullMod":
                    return hullMods.contains((String) arguments[0]);
                case "addMod":
                    addMod((String) arguments[0]);
                    return null;
                case "removeMod":
                    removeMod((String) arguments[0]);
                    return null;
                case "clearHullMods":
                    hullMods.clear();
                    hullSpec.getBuiltInMods().forEach(this::addMod);
                    permaMods.forEach(this::addMod);
                    return null;
                case "getSortedMods":
                    return new ArrayList<>(hullMods);
                case "getNonBuiltInHullmods":
                    return hullMods.stream().filter(hullModId -> !hullSpec.isBuiltInMod(hullModId) && !permaMods.contains(hullModId)).toList();
                case "getPermaMods":
                    return permaMods;
                case "addPermaMod":
                    addPermaMod((String) arguments[0], arguments.length > 1 && (Boolean) arguments[1]);
                    return null;
                case "removePermaMod":
                    removePermaMod((String) arguments[0]);
                    return null;
                case "clearPermaMods":
                    new ArrayList<>(permaMods).forEach(this::removePermaMod);
                    return null;
                case "getSMods":
                    return sMods;
                case "getSModdedBuiltIns":
                    return sModdedBuiltIns;
                case "getSuppressedMods":
                    return suppressedMods;
                case "addSuppressedMod":
                    suppressedMods.add((String) arguments[0]);
                    return null;
                case "removeSuppressedMod":
                    suppressedMods.remove((String) arguments[0]);
                    return null;
                case "clearSuppressedMods":
                    suppressedMods.clear();
                    return null;
                case "getTags":
                    return tags;
                case "hasTag":
                    return tags.contains((String) arguments[0]);
                case "addTag":
                    tags.add((String) arguments[0]);
                    return null;
                case "removeTag":
                    tags.remove((String) arguments[0]);
                    return null;
                case "clearTags":
                    tags.clear();
                    return null;
                case "getWings":
                    return allWings();
                case "getFittedWings":
                case "getNonBuiltInWings":
                    return fittedWings.stream().filter(wingId -> wingId != null && !wingId.isEmpty()).collect(Collectors.toCollection(ArrayList::new));
                case "getWingId":
                    int wingIndex = (Integer) arguments[0];
                    List<String> wingIds = allWings();
                    String wingId = wingIndex >= 0 && wingIndex < wingIds.size() ? wingIds.get(wingIndex) : null;
                    return wingId == null || wingId.isEmpty() ? null : wingId;
                case "setWingId":
                    setWingId((Integer) arguments[0], (String) arguments[1]);
                    return null;
                case "clearWings":
                    fittedWings.clear();
                    return null;
                case "getStationModules":
                    return stationModules;
                case "getModuleSlots":
                    return new ArrayList<>(stationModules.keySet());
                case "getModuleVariant":
                    return moduleVariants.get((String) arguments[0]);
                case "setModuleVariant":
                    setModuleVariant((String) arguments[0], (ShipVariantAPI) arguments[1]);
                    return null;
                case "getOriginalVariant":
                    return originalVariantId;
                case "setOriginalVariant":
                    originalVariantId = (String) arguments[0];
                    return null;
                case "getNumFluxVents":
                    return fluxVents;
                case "setNumFluxVents":
                    fluxVents = (Integer) arguments[0];
                    return null;
                case "getNumFluxCapacitors":
                    return fluxCapacitors;
                case "setNumFluxCapacitors":
                    fluxCapacitors = (Integer) arguments[0];
                    return null;
                case "computeOPCost":
                    return opCost((MutableCharacterStatsAPI) arguments[0], statsForOpCosts((ShipVariantAPI) invocation.getMock()));
                case "getStatsForOpCosts":
                    return statsForOpCosts((ShipVariantAPI) invocation.getMock());
                case "getWeaponId":
                    return weaponIdsBySlot.get((String) arguments[0]);
                case "getWeaponSpec":
                    return weaponSpec(weaponIdsBySlot.get((String) arguments[0]));
                case "addWeapon":
                    weaponIdsBySlot.put((String) arguments[0], (String) arguments[1]);
                    return null;
                case "clearSlot":
                    weaponIdsBySlot.remove((String) arguments[0]);
                    return null;
                case "clearWeapons":
                    weaponIdsBySlot.clear();
                    return null;
                case "getSlot":
                    return hullSpec.getWeaponSlotAPI((String) arguments[0]);
                case "getFittedWeaponSlots":
                case "getNonBuiltInWeaponSlots":
                    return new ArrayList<>(weaponIdsBySlot.keySet());
                case "clone":
                    return copy();
                default:
                    return RETURNS_DEFAULTS.answer(invocation);
            }
        }

        private void setWingId(int wingIndex, String wingId) {
            int builtInCount = builtInWings().size();
            if (wingIndex < builtInCount) {
                return;
            }
            int fittedIndex = wingIndex - builtInCount;
            while (fittedWings.size() <= fittedIndex) {
                fittedWings.add("");
            }
            fittedWings.set(fittedIndex, wingId == null ? "" : wingId);
        }

        private List<String> builtInWings() {
            return hullSpec.getBuiltInWings() == null ? List.of() : hullSpec.getBuiltInWings();
        }

        private List<String> allWings() {
            List<String> wingIds = new ArrayList<>(builtInWings());
            wingIds.addAll(fittedWings);
            return wingIds;
        }

        private void setWingId(int bayIndex, String wingId) {
            int fittedIndex = bayIndex - (hullSpec.getBuiltInWings() == null ? 0 : hullSpec.getBuiltInWings().size());
            if (fittedIndex < 0) {
                return;
            }
            while (fittedWings.size() <= fittedIndex) {
                fittedWings.add(null);
            }
            fittedWings.set(fittedIndex, wingId);
        }

        private MutableShipStatsAPI statsForOpCosts(ShipVariantAPI variant) {
            if (opCostStats == null) {
                return TestStats.forVariant(variant);
            }
            if (!opCostStats.built) {
                opCostStats.stats = TestStats.forVariant(variant);
                boolean opAffectingMods = false;
                for (String hullModId : new ArrayList<>(hullMods)) {
                    HullModSpecAPI hullModSpec = Global.getSettings() == null ? null : Global.getSettings().getHullModSpec(hullModId);
                    HullModEffect effect = hullModSpec == null ? null : hullModSpec.getEffect();
                    if (effect != null && effect.affectsOPCosts()) {
                        opAffectingMods = true;
                        effect.applyEffectsBeforeShipCreation(hullSpec.getHullSize(), opCostStats.stats, hullModId);
                    }
                }
                if (!opAffectingMods) {
                    opCostStats.stats = null;
                }
                opCostStats.built = true;
            }
            return opCostStats.stats;
        }

        private void invalidateOpCostStats() {
            if (opCostStats != null) {
                opCostStats = new OpCostStatsCache();
            }
        }

        private void addMod(String hullModId) {
            if (!suppressedMods.contains(hullModId) && hullMods.add(hullModId)) {
                invalidateOpCostStats();
            }
        }

        private void removeMod(String hullModId) {
            if (!suppressedMods.contains(hullModId) && (hullSpec.isBuiltInMod(hullModId) || permaMods.contains(hullModId))) {
                return;
            }
            if (hullMods.remove(hullModId)) {
                invalidateOpCostStats();
            }
        }

        private void addPermaMod(String hullModId, boolean sMod) {
            permaMods.add(hullModId);
            if (sMod) {
                sMods.add(hullModId);
            }
            addMod(hullModId);
            invalidateOpCostStats();
        }

        private void removePermaMod(String hullModId) {
            permaMods.remove(hullModId);
            sMods.remove(hullModId);
            removeMod(hullModId);
        }

        private void fitWeapon(String slotId, WeaponSpecAPI weaponSpec) {
            knownWeaponsById.put(weaponSpec.getWeaponId(), weaponSpec);
            weaponIdsBySlot.put(slotId, weaponSpec.getWeaponId());
        }

        private int opCost(MutableCharacterStatsAPI characterStats, MutableShipStatsAPI statsForOpCosts) {
            float opCost = fluxVents + fluxCapacitors;
            for (Map.Entry<String, String> fittedWeapon : weaponIdsBySlot.entrySet()) {
                WeaponSlotAPI slot = hullSpec.getWeaponSlotAPI(fittedWeapon.getKey());
                WeaponSpecAPI weaponSpec = weaponSpec(fittedWeapon.getValue());
                if (weaponSpec != null && (slot == null || !slot.isBuiltIn())) {
                    opCost += weaponSpec.getOrdnancePointCost(characterStats, statsForOpCosts);
                }
            }
            for (String hullModId : hullMods) {
                HullModSpecAPI hullModSpec = Global.getSettings() == null ? null : Global.getSettings().getHullModSpec(hullModId);
                if (hullModSpec != null && !hullSpec.isBuiltInMod(hullModId) && !permaMods.contains(hullModId)) {
                    opCost += hullModSpec.getCostFor(hullSpec.getHullSize());
                }
            }
            for (String wingId : fittedWings) {
                FighterWingSpecAPI wingSpec = wingId == null || Global.getSettings() == null ? null : Global.getSettings().getFighterWingSpec(wingId);
                if (wingSpec != null) {
                    opCost += wingSpec.getOpCost(statsForOpCosts);
                }
            }
            return Math.round(opCost);
        }

        private WeaponSpecAPI weaponSpec(String weaponId) {
            if (weaponId == null) {
                return null;
            }
            WeaponSpecAPI known = knownWeaponsById.get(weaponId);
            return known != null || Global.getSettings() == null ? known : Global.getSettings().getWeaponSpec(weaponId);
        }

        private void setModuleVariant(String slotId, ShipVariantAPI moduleVariant) {
            moduleVariants.put(slotId, moduleVariant);
            stationModules.putIfAbsent(slotId, moduleVariant == null ? slotId + "_variant" : moduleVariant.getHullVariantId());
        }

        private ShipVariantAPI copy() {
            TestVariant copy = variant().hullSpec(hullSpec).source(source).hullVariantId(hullVariantId).wings(fittedWings.toArray(String[]::new))
                    .originalVariant(originalVariantId).fluxVents(fluxVents);
            weaponIdsBySlot.forEach((slotId, weaponId) -> {
                WeaponSpecAPI weaponSpec = weaponSpec(weaponId);
                if (weaponSpec != null) {
                    copy.weapon(slotId, weaponSpec);
                }
            });
            ShipVariantAPI copied = copy.build();
            weaponIdsBySlot.forEach((slotId, weaponId) -> {
                if (weaponSpec(weaponId) == null) {
                    copied.addWeapon(slotId, weaponId);
                }
            });
            copied.clearHullMods();
            hullMods.forEach(copied::addMod);
            permaMods.forEach(hullModId -> copied.addPermaMod(hullModId, sMods.contains(hullModId)));
            suppressedMods.forEach(copied::addSuppressedMod);
            tags.forEach(copied::addTag);
            copied.getSModdedBuiltIns().addAll(sModdedBuiltIns);
            moduleVariants.forEach((slotId, moduleVariant) -> copied.setModuleVariant(slotId, moduleVariant == null ? null : moduleVariant.clone()));
            copied.setVariantDisplayName(displayName);
            copied.setNumFluxVents(fluxVents);
            copied.setNumFluxCapacitors(fluxCapacitors);
            if (opCostStats != null) {
                ((VariantState) mockingDetails(copied).getMockCreationSettings().getDefaultAnswer()).opCostStats = opCostStats.copy();
            }
            return copied;
        }
    }

    private static final class OpCostStatsCache {
        private boolean built;
        private MutableShipStatsAPI stats;

        private OpCostStatsCache copy() {
            OpCostStatsCache copied = new OpCostStatsCache();
            copied.built = built;
            copied.stats = stats;
            return copied;
        }
    }
}
