package exiledsector.skills.npc.identity;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.tags.ShipProfile;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class NpcConvertedHangar {

    public static final String TYPE_ID = "converted_hangar";
    public static final String VARIANT_TAG = "exiledSector_npcConvertedHangar";
    public static final String DATA_PATH = ExiledSector.configPath("npc_converted_hangar.csv");
    public static final String HULL_SIZE_COLUMN = "hull_size";
    public static final String STRIKECRAFT_TAG = "strikecraft";
    static final float NO_LEAN = 1f;
    static final float VANILLA_MAX_CR_TO_DEPLOY = 70f;
    private static final String WING_OP_CAP_COLUMN = "wing_op_cap";
    private static final String CHANCE_PER_LEAN_COLUMN = "chance_per_lean";
    private static final Logger LOG = Logger.getLogger(NpcConvertedHangar.class);
    public static final NpcSupplements.Supplement STRIKECRAFT_SUPPLEMENT = new NpcSupplements.Supplement(NpcWeaponFamily.STRIKECRAFT, Set.of(),
            Set.of(TYPE_ID), Set.of(STRIKECRAFT_TAG));
    private static final CsvTable<Map<HullSize, HullSizeRule>> RULES_BY_HULL_SIZE = new CsvTable<>(DATA_PATH, HULL_SIZE_COLUMN, LOG, Map.of(),
            NpcConvertedHangar::parseTable);

    public record HullSizeRule(float wingOpCap, float chancePerLean) {

        static final HullSizeRule NONE = new HullSizeRule(0f, 0f);
    }

    private NpcConvertedHangar() {
    }

    public static void load() {
        RULES_BY_HULL_SIZE.load();
    }

    private static Map<HullSize, HullSizeRule> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<HullSize, HullSizeRule> rulesByHullSize = new EnumMap<>(HullSize.class);
        CsvRows.forEachIdRow(rows, HULL_SIZE_COLUMN, (hullSizeId, row) -> {
            HullSize hullSize = hullSizeOf(hullSizeId);
            if (hullSize == null) {
                csv.skipRow(hullSizeId, "unknown hull size");
                return;
            }
            float wingOpCap = csv.number(row, WING_OP_CAP_COLUMN, 0f, hullSizeId);
            float chancePerLean = CsvRows.chance(ModCsv.text(row, CHANCE_PER_LEAN_COLUMN), hullSizeId, CHANCE_PER_LEAN_COLUMN, DATA_PATH, LOG);
            rulesByHullSize.put(hullSize, new HullSizeRule(Math.max(0f, wingOpCap), chancePerLean));
        });
        return Collections.unmodifiableMap(rulesByHullSize);
    }

    private static HullSize hullSizeOf(String hullSizeId) {
        for (HullSize hullSize : HullSize.values()) {
            if (hullSize.name().equals(hullSizeId)) {
                return hullSize;
            }
        }
        return null;
    }

    public static HullSizeRule ruleFor(HullSize hullSize) {
        return hullSize == null ? HullSizeRule.NONE : RULES_BY_HULL_SIZE.get().getOrDefault(hullSize, HullSizeRule.NONE);
    }

    public static float strikecraftLean(Map<String, Float> factionFocus, Map<String, Float> elitePlanFocus) {
        return Math.max(factionFocus.getOrDefault(STRIKECRAFT_TAG, NO_LEAN), elitePlanFocus.getOrDefault(STRIKECRAFT_TAG, NO_LEAN));
    }

    public static float chance(HullSize hullSize, float strikecraftLean) {
        return Math.min(1f, Math.max(0f, ruleFor(hullSize).chancePerLean() * (strikecraftLean - NO_LEAN)));
    }

    public static boolean rolls(FleetMemberAPI member, ShipVariantAPI template, float strikecraftLean, Random random) {
        return rollsAt(chance(member.getHullSpec() == null ? null : member.getHullSpec().getHullSize(), strikecraftLean), member, template, random);
    }

    public static boolean rollsAt(float chance, FleetMemberAPI member, ShipVariantAPI template, Random random) {
        return chance > 0f && possibleOn(member, template) && random.nextFloat() < chance;
    }

    public static boolean possibleOn(FleetMemberAPI member, ShipVariantAPI template) {
        ShipHullSpecAPI hullSpec = member.getHullSpec();
        if (hullSpec == null || template == null || member.isStation() || member.isCivilian() || ShipProfile.automated(template)) {
            return false;
        }
        return possibleOnHull(hullSpec) && !template.hasHullMod(HullMods.CONVERTED_BAY) && template.getStationModules().isEmpty()
                && !template.hasHullMod(HullMods.CONVERTED_HANGAR) && !safetyOverridesBuild(hullSpec, template) && !conflictsWithFittedHullMods(hullSpec, template);
    }

    public static boolean possibleOnHull(ShipHullSpecAPI hullSpec) {
        HullSize hullSize = hullSpec.getHullSize();
        boolean automated = hullSpec.hasTag(Tags.AUTOMATED) || hullSpec.getBuiltInMods().contains(HullMods.AUTOMATED);
        return (hullSize == HullSize.DESTROYER || hullSize == HullSize.CRUISER || hullSize == HullSize.CAPITAL_SHIP) && !automated
                && hullSpec.getFighterBays() <= 0 && !hullSpec.isPhase() && hullSpec.getCRToDeploy() <= VANILLA_MAX_CR_TO_DEPLOY
                && !ShipFacts.hasModuleSlots(hullSpec) && (hullSpec.getHints() == null || !hullSpec.getHints().contains(ShipTypeHints.STATION))
                && !hullSpec.getBuiltInMods().contains(HullMods.CONVERTED_HANGAR) && !NpcHullFrame.stockVariantsMostlyCarrySafetyOverrides(hullSpec);
    }

    private static boolean safetyOverridesBuild(ShipHullSpecAPI hullSpec, ShipVariantAPI template) {
        return template.hasHullMod(HullMods.SAFETYOVERRIDES) || NpcHullFrame.stockVariantsMostlyCarrySafetyOverrides(hullSpec);
    }

    private static boolean conflictsWithFittedHullMods(ShipHullSpecAPI hullSpec, ShipVariantAPI template) {
        SkillType convertedHangar = SkillTree.getType(TYPE_ID);
        if (convertedHangar == null) {
            return false;
        }
        Set<String> conflicting = new HashSet<>(convertedHangar.getExclusiveAndOwnHullModIds());
        conflicting.removeAll(convertedHangar.getOwnHullModIds());
        Set<String> fitted = new HashSet<>(template.getHullMods());
        fitted.addAll(hullSpec.getBuiltInMods());
        return !Collections.disjoint(conflicting, fitted);
    }

    public static boolean carries(ShipVariantAPI variant) {
        return variant != null && variant.hasTag(VARIANT_TAG);
    }

    public static int convertedBayIndex(ShipVariantAPI variant) {
        return variant.getHullSpec().getFighterBays();
    }

    public static boolean isConvertedBay(ShipVariantAPI variant, int bayIndex) {
        return carries(variant) && bayIndex >= convertedBayIndex(variant);
    }

    public static float wingCost(FighterWingSpecAPI wing) {
        return wing.getOpCost(null);
    }

    public static boolean withinWingCap(FighterWingSpecAPI wing, HullSize hullSize) {
        return wing != null && wingCost(wing) <= ruleFor(hullSize).wingOpCap();
    }
}
