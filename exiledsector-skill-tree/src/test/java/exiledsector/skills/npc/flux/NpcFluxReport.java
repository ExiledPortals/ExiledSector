package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSlot;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

public final class NpcFluxReport {

    private static final Path HULLS_FOLDER = VanillaWeaponData.GAME_DATA_FOLDER.resolve("hulls");
    private static final Path VARIANTS_FOLDER = VanillaWeaponData.GAME_DATA_FOLDER.resolve("variants");
    private static final Path SHIP_DATA_FILE = HULLS_FOLDER.resolve("ship_data.csv");
    private static final float DISSIPATION_PER_VENT = 10f;
    private static final float FLUX_PER_CAPACITOR = 200f;
    private static final String REPORTED_JOB = "line";
    private static final String BLUEPRINT_TAG_SUFFIX = "_bp";
    private static final List<WeaponType> UNFITTED_SLOT_TYPES = List.of(WeaponType.DECORATIVE, WeaponType.SYSTEM, WeaponType.LAUNCH_BAY,
            WeaponType.STATION_MODULE);

    private final Map<String, WeaponSpecAPI> weaponsById;
    private final Map<String, Map<String, String>> shipRowsById;
    private final Map<String, Path> variantFilesById;

    public record Measure(float fluxBefore, float fluxAfter, float mountWeightLeft, float bandLimit, List<String> changedWeapons) {

        public boolean insideBand() {
            return fluxAfter <= bandLimit + BAND_TOLERANCE;
        }
    }

    private static final float BAND_TOLERANCE = 0.005f;

    private NpcFluxReport(Map<String, WeaponSpecAPI> weaponsById, Map<String, Map<String, String>> shipRowsById, Map<String, Path> variantFilesById) {
        this.weaponsById = weaponsById;
        this.shipRowsById = shipRowsById;
        this.variantFilesById = variantFilesById;
    }

    public static NpcFluxReport load(TestGame game) throws IOException, JSONException {
        VanillaWeaponData vanilla = VanillaWeaponData.load();
        vanilla.install(game);
        Map<String, WeaponSpecAPI> weaponsById = new TreeMap<>();
        vanilla.specs().forEach(spec -> weaponsById.put(spec.getWeaponId(), spec));
        Map<String, Map<String, String>> shipRowsById = new HashMap<>();
        for (Map<String, String> row : VanillaWeaponData.csvRows(SHIP_DATA_FILE)) {
            shipRowsById.putIfAbsent(row.getOrDefault("id", ""), row);
        }
        Map<String, Path> variantFilesById = new HashMap<>();
        List<Path> variantFiles;
        try (Stream<Path> files = Files.walk(VARIANTS_FOLDER)) {
            variantFiles = files.filter(path -> path.toString().endsWith(".variant")).sorted().toList();
        }
        for (Path variantFile : variantFiles) {
            variantFilesById.putIfAbsent(variantFile.getFileName().toString().replace(".variant", ""), variantFile);
        }
        return new NpcFluxReport(weaponsById, shipRowsById, variantFilesById);
    }

    public Measure measure(String variantId, NpcBuildIdentity focus, boolean phase, NpcBuildQuality quality) throws IOException, JSONException {
        Path variantFile = variantFilesById.get(variantId);
        if (variantFile == null) {
            return null;
        }
        JSONObject variantJson = VanillaWeaponData.readLenientJson(variantFile);
        String hullId = variantJson.optString("hullId");
        Path shipFile = HULLS_FOLDER.resolve(hullId + ".ship");
        Map<String, String> shipRow = shipRowsById.get(hullId);
        if (shipRow == null || !Files.isRegularFile(shipFile)) {
            return null;
        }
        JSONObject shipJson = VanillaWeaponData.readLenientJson(shipFile);
        ShipVariantAPI variant = variantOf(variantJson, shipJson, Math.round(number(shipRow, "ordnance points")));
        MutableStat dissipation = new MutableStat(number(shipRow, "flux dissipation"));
        float hullCapacity = number(shipRow, "max flux");
        NpcFluxMeter meter = new NpcFluxMeter(dissipation, DISSIPATION_PER_VENT, 1f, NpcFluxCosts.UNCHANGED, new MutableStat(hullCapacity),
                FLUX_PER_CAPACITOR);
        boolean safetyOverrides = listOf(variantJson.optJSONArray("hullMods")).contains(HullMods.SAFETYOVERRIDES);
        NpcPhaseCloak phaseCloak = phase ? new NpcPhaseCloak(number(shipRow, "phase cost") * hullCapacity, number(shipRow, "phase upkeep") * hullCapacity)
                : null;
        NpcFluxBand band = NpcFluxBand.of(focus.frame(), phaseCloak, safetyOverrides, REPORTED_JOB, null);
        NpcFluxJudge judge = NpcFluxJudge.of(REPORTED_JOB, NpcWeaponProfiles.fittedWeaponIds(variant), focus.focusFamilies(), quality, phase);
        NpcFluxLoop.Setup setup = new NpcFluxLoop.Setup(judge, meter, band, new VariantOrdnance(variant), fieldable(), phase, 0);
        List<NpcFluxUnit> units = NpcFluxUnit.of(variant, false);
        NpcFluxLoop fluxLoop = new NpcFluxLoop(variant, units, NpcFluxUnit.builtInWeapons(variant), setup);
        float mountWeightBefore = mountWeight(variant, units);
        Map<String, String> weaponIdsBefore = weaponIdsBySlot(variant);
        float fluxBefore = fluxLoop.weaponFlux() / meter.dissipationWith(variant.getNumFluxVents());
        if (band.balances()) {
            fluxLoop.run();
        }
        float dissipationAfter = meter.dissipationWith(variant.getNumFluxVents());
        float fluxAfter = fluxLoop.weaponFlux() / dissipationAfter;
        float bandLimit = band.balances() ? band.allowedFlux(dissipationAfter, meter.capacityWith(variant.getNumFluxCapacitors())) / dissipationAfter
                : band.limit();
        return new Measure(fluxBefore, fluxAfter, mountWeightBefore <= 0f ? 1f : mountWeight(variant, units) / mountWeightBefore, bandLimit,
                changedWeapons(weaponIdsBefore, weaponIdsBySlot(variant)));
    }

    private static Map<String, String> weaponIdsBySlot(ShipVariantAPI variant) {
        Map<String, String> weaponIdsBySlot = new TreeMap<>();
        for (String slotId : variant.getFittedWeaponSlots()) {
            weaponIdsBySlot.put(slotId, variant.getWeaponId(slotId));
        }
        return weaponIdsBySlot;
    }

    private static List<String> changedWeapons(Map<String, String> weaponIdsBefore, Map<String, String> weaponIdsAfter) {
        Map<String, Integer> changeCounts = new TreeMap<>();
        weaponIdsBefore.forEach((slotId, weaponIdBefore) -> {
            String weaponIdAfter = weaponIdsAfter.get(slotId);
            if (!weaponIdBefore.equals(weaponIdAfter)) {
                changeCounts.merge(weaponIdBefore + ">" + (weaponIdAfter == null ? "empty" : weaponIdAfter), 1, Integer::sum);
            }
        });
        List<String> changes = new ArrayList<>();
        changeCounts.forEach((change, count) -> changes.add(count > 1 ? count + " " + change : change));
        return changes;
    }

    private List<WeaponSpecAPI> fieldable() {
        List<WeaponSpecAPI> fieldable = new ArrayList<>();
        for (WeaponSpecAPI weapon : weaponsById.values()) {
            if (!weapon.getAIHints().contains(AIHints.SYSTEM) && weapon.getTags().stream().anyMatch(tag -> tag.endsWith(BLUEPRINT_TAG_SUFFIX))) {
                fieldable.add(weapon);
            }
        }
        return fieldable;
    }

    private ShipVariantAPI variantOf(JSONObject variantJson, JSONObject shipJson, int ordnancePoints) throws JSONException {
        HullSize hullSize = EnumKeys.parseOr(HullSize.class, shipJson.optString("hullSize"), HullSize.DESTROYER);
        TestHullSpec hull = TestHullSpec.hullSpec(variantJson.optString("hullId")).hullSize(hullSize).ordnancePoints(ordnancePoints);
        JSONArray slots = shipJson.optJSONArray("weaponSlots");
        for (int slotIndex = 0; slots != null && slotIndex < slots.length(); slotIndex++) {
            WeaponSlotAPI slot = slotOf(slots.getJSONObject(slotIndex));
            if (slot != null) {
                hull.weaponSlots(slot);
            }
        }
        ShipHullSpecAPI hullSpec = hull.build();
        TestVariant variant = TestVariant.variant().hullSpec(hullSpec).flux(variantJson.optInt("fluxVents"), variantJson.optInt("fluxCapacitors"));
        weaponIdsBySlot(variantJson, shipJson).forEach((slotId, weaponId) -> {
            WeaponSpecAPI weapon = weaponsById.get(weaponId);
            if (weapon != null && hullSpec.getWeaponSlotAPI(slotId) != null) {
                variant.weapon(slotId, weapon);
            }
        });
        return variant.build();
    }

    private static WeaponSlotAPI slotOf(JSONObject slotJson) throws JSONException {
        WeaponType slotType = EnumKeys.parseOr(WeaponType.class, slotJson.optString("type"), WeaponType.DECORATIVE);
        JSONArray location = slotJson.optJSONArray("locations");
        if (UNFITTED_SLOT_TYPES.contains(slotType) || location == null || location.length() < 2) {
            return null;
        }
        WeaponSize slotSize = EnumKeys.parseOr(WeaponSize.class, slotJson.optString("size"), WeaponSize.SMALL);
        TestWeaponSlot builder = TestWeaponSlot.slot(slotJson.optString("id")).type(slotType).size(slotSize)
                .at((float) location.getDouble(0), (float) location.getDouble(1));
        if (slotType == WeaponType.BUILT_IN) {
            builder.builtIn();
        }
        WeaponSlotAPI slot = builder.build();
        when(slot.weaponFits(any())).thenAnswer(call -> fits(slotType, slotSize, call.getArgument(0)));
        return slot;
    }

    private static boolean fits(WeaponType slotType, WeaponSize slotSize, WeaponSpecAPI weapon) {
        WeaponType weaponType = weapon.getType();
        boolean typeFits = switch (slotType) {
            case UNIVERSAL -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.ENERGY || weaponType == WeaponType.MISSILE;
            case HYBRID -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.ENERGY;
            case COMPOSITE -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.MISSILE;
            case SYNERGY -> weaponType == WeaponType.ENERGY || weaponType == WeaponType.MISSILE;
            default -> slotType == weaponType;
        };
        int sizeGap = slotSize.ordinal() - weapon.getSize().ordinal();
        return typeFits && sizeGap >= 0 && sizeGap <= 1;
    }

    private static Map<String, String> weaponIdsBySlot(JSONObject variantJson, JSONObject shipJson) throws JSONException {
        Map<String, String> weaponIdsBySlot = new TreeMap<>();
        JSONArray weaponGroups = variantJson.optJSONArray("weaponGroups");
        for (int groupIndex = 0; weaponGroups != null && groupIndex < weaponGroups.length(); groupIndex++) {
            putAll(weaponIdsBySlot, weaponGroups.getJSONObject(groupIndex).optJSONObject("weapons"));
        }
        putAll(weaponIdsBySlot, shipJson.optJSONObject("builtInWeapons"));
        return weaponIdsBySlot;
    }

    private static void putAll(Map<String, String> weaponIdsBySlot, JSONObject weapons) throws JSONException {
        Iterator<?> slotIds = weapons == null ? List.of().iterator() : weapons.keys();
        while (slotIds.hasNext()) {
            String slotId = String.valueOf(slotIds.next());
            weaponIdsBySlot.putIfAbsent(slotId, weapons.getString(slotId));
        }
    }

    private static List<String> listOf(JSONArray array) throws JSONException {
        List<String> entries = new ArrayList<>();
        for (int index = 0; array != null && index < array.length(); index++) {
            entries.add(array.getString(index));
        }
        return entries;
    }

    private static float mountWeight(ShipVariantAPI variant, List<NpcFluxUnit> units) {
        float mountWeight = 0f;
        for (NpcFluxUnit unit : units) {
            for (WeaponSpecAPI weapon : unit.weapons(variant)) {
                mountWeight += NpcWeaponShare.mountWeight(weapon.getSize());
            }
        }
        return mountWeight;
    }

    private static float number(Map<String, String> row, String column) {
        try {
            return Float.parseFloat(row.getOrDefault(column, "").trim());
        } catch (NumberFormatException e) {
            return 0f;
        }
    }

    private static final class VariantOrdnance implements NpcOrdnance {

        private final int hullModOp;

        VariantOrdnance(ShipVariantAPI variant) {
            this.hullModOp = Math.max(0, variant.getHullSpec().getOrdnancePoints(null) - fittedOp(variant));
        }

        @Override
        public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
            return weapon.getOrdnancePointCost(null, null);
        }

        @Override
        public float spareOrdnance(ShipVariantAPI variant) {
            return variant.getHullSpec().getOrdnancePoints(null) - fittedOp(variant) - hullModOp;
        }

        @Override
        public void spendSpareOnFlux(ShipVariantAPI variant) {
            throw new UnsupportedOperationException("the report measures the flux balance's own vent and capacitor spending");
        }

        private static int fittedOp(ShipVariantAPI variant) {
            return variant.computeOPCost(null);
        }
    }
}
