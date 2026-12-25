package exiledsector.items.lpc;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.Description;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.items.unlocked.spec.GameSpecTable;
import exiledsector.items.unlocked.spec.OwnDescriptions;
import exiledsector.items.unlocked.spec.SpecRegistry;
import exiledsector.ui.refit.InjectionGuard;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;

final class PrivateFighters {

    static final String ID_PREFIX = "exiledSector_fighter_";
    static final List<String> HIDING_TAGS = List.of(Tags.NO_DROP, Tags.NO_BP_DROP, Tags.NO_SELL, Tags.RESTRICTED, Tags.NO_SIM,
            Tags.HIDE_IN_CODEX, Tags.INVISIBLE_IN_CODEX, UnlockedLpcSpecs.MARKER_TAG);

    @FunctionalInterface
    interface HullCopier {
        ShipHullSpecAPI copy(ShipHullSpecAPI baseHull) throws Throwable;
    }

    private static volatile SpecRegistry<ShipVariantAPI> fighterTable = new GameSpecTable<>(ShipVariantAPI.class, PrivateFighters::anchorFighter,
            ShipVariantAPI::getHullVariantId);
    private static volatile HullCopier hullCopier = PrivateFighters::cloneHull;
    private static final InjectionGuard GUARD = new InjectionGuard(PrivateFighters.class,
            ExiledSector.LOG_PREFIX + "DRM-unlocked LPCs fly their base fighters under the base name until the game restarts");

    private PrivateFighters() {
    }

    static void useFighterTable(SpecRegistry<ShipVariantAPI> replacement) {
        fighterTable = replacement;
    }

    static void useHullCopier(HullCopier replacement) {
        hullCopier = replacement;
    }

    static String idFor(String privateWingId) {
        String lpcUid = UnlockedLpcSpecs.uidOf(privateWingId);
        if (lpcUid == null) {
            throw new IllegalArgumentException("wing " + privateWingId + " is not a private wing");
        }
        return ID_PREFIX + lpcUid;
    }

    static boolean isPrivate(ShipVariantAPI fighter) {
        return fighter != null && fighter.getHullVariantId() != null && fighter.getHullVariantId().startsWith(ID_PREFIX);
    }

    // java:S1181: the fighter copy reaches into the game's variant table and hull classes; any failure keeps the base fighter instead of breaking the LPC
    @SuppressWarnings("java:S1181")
    static String variantIdFor(FighterWingSpecAPI baseWing, String privateWingId) {
        if (GUARD.failed()) return baseWing.getVariantId();
        try {
            return register(baseWing.getVariant(), idFor(privateWingId)).getHullVariantId();
        } catch (Throwable e) {
            GUARD.disable(e);
            return baseWing.getVariantId();
        }
    }

    static ShipVariantAPI register(ShipVariantAPI baseFighter, String fighterId) throws Throwable {
        if (baseFighter == null || baseFighter.getHullSpec() == null) {
            throw new IllegalStateException("fighter " + fighterId + " has no base fighter to copy");
        }
        ShipHullSpecAPI hullCopy = hullCopier.copy(baseFighter.getHullSpec());
        if (hullCopy == null || hullCopy == baseFighter.getHullSpec()) {
            throw new IllegalStateException("the hull of fighter " + baseFighter.getHullVariantId() + " was not copied");
        }
        ShipVariantAPI fighterCopy = baseFighter.clone();
        fighterCopy.setHullSpecAPI(hullCopy);
        fighterCopy.setHullVariantId(fighterId);
        for (String tag : HIDING_TAGS) {
            fighterCopy.addTag(tag);
            hullCopy.addTag(tag);
        }
        hullCopy.getHints().add(ShipTypeHints.HIDE_IN_CODEX);
        fighterTable.put(fighterId, fighterCopy);
        return fighterCopy;
    }

    static void name(FighterWingSpecAPI privateWing, FighterWingSpecAPI baseWing, String itemTitle) {
        ShipVariantAPI privateFighter = privateWing.getVariant();
        if (baseWing != null && isPrivate(privateFighter)) {
            privateFighter.getHullSpec().setHullName(hullNameFor(itemTitle, baseWing));
        }
    }

    static void describe(FighterWingSpecAPI privateWing, String descriptionText) {
        ShipVariantAPI privateFighter = privateWing.getVariant();
        if (isPrivate(privateFighter)) {
            String descriptionId = privateFighter.getHullVariantId();
            OwnDescriptions.write(descriptionId, Description.Type.SHIP, descriptionText);
            privateFighter.getHullSpec().setDescriptionId(descriptionId);
        }
    }

    static String hullNameFor(String itemTitle, FighterWingSpecAPI baseWing) {
        String wingSuffix = wingSuffix(baseWing);
        return !wingSuffix.isEmpty() && itemTitle.endsWith(wingSuffix) ? itemTitle.substring(0, itemTitle.length() - wingSuffix.length()) : itemTitle;
    }

    private static String wingSuffix(FighterWingSpecAPI baseWing) {
        String baseHullName = baseWing.getVariant().getHullSpec().getHullName();
        String baseWingName = baseWing.getWingName();
        return baseWingName.startsWith(baseHullName) ? baseWingName.substring(baseHullName.length()) : "";
    }

    private static ShipHullSpecAPI cloneHull(ShipHullSpecAPI baseHull) throws Throwable {
        Object copied = MethodHandles.publicLookup().findVirtual(baseHull.getClass(), "clone", MethodType.methodType(Object.class)).invoke(baseHull);
        return copied instanceof ShipHullSpecAPI hullCopy ? hullCopy : null;
    }

    private static List<ShipVariantAPI> anchorFighter() {
        for (FighterWingSpecAPI wing : Global.getSettings().getAllFighterWingSpecs()) {
            ShipVariantAPI fighter = wing.getVariant();
            if (fighter != null) {
                return List.of(fighter);
            }
        }
        return List.of();
    }
}
