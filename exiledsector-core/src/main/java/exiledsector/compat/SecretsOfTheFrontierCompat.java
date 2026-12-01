package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShieldSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.PlayerFleet;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSwap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class SecretsOfTheFrontierCompat {

    public static final String MOD_ID = "secretsofthefrontier";
    public static final List<String> TESTED_VERSIONS = List.of("0.15.1", "0.15.3a");
    public static final CompatTarget TARGET = new CompatTarget("Secrets of the Frontier", List.of(MOD_ID), TESTED_VERSIONS,
            SecretsOfTheFrontierCompat::missingFeatures);
    static final String FLASHBACK_ENCOUNTER_CLASS = "data.scripts.campaign.plugins.amemory.SotfAMemoryFEContext";
    public static final String CONCORD_SHIFT_SYSTEM_ID = "sotf_concordshift";
    public static final String SIERRA_PERSON_ID = "sotf_sierra";
    public static final String FORGESHIP_SUBMARKET = "sotf_forgeshipmarket";
    static final String WAYWARD_STAR_WON_FLAG = "$sotf_WSCombatWon";
    static final String CONCORD_SHIELD_HULL_ID = "sotf_pledge";
    static final String SIERRAS_CONCORD_HULL_MOD_ID = "sotf_sierrasconcord";
    static final String INERT_TAG = "sotf_inert";
    static final String KINDRED_KEY = "$sotf_kindred";
    static final String CAPITALISED_KINDRED_KEY = "$sotf_Kindred";
    static final List<String> PHASE_CONCORD_HULL_MOD_IDS = List.of(SIERRAS_CONCORD_HULL_MOD_ID, "sotf_eidolonsconcord", "sotf_sirensconcord");
    static final List<String> CONCORD_AUGMENT_HULL_MOD_IDS = List.of("sotf_serenity", "sotf_fervor", "sotf_wispersong", "sotf_soulbond");

    private SecretsOfTheFrontierCompat() {
    }

    public static boolean hasConcordShift(ShipHullSpecAPI hullSpec) {
        return CONCORD_SHIFT_SYSTEM_ID.equals(ShipSystemSwap.originalSystemId(hullSpec));
    }

    public static ShieldSpecAPI concordShield() {
        if (Global.getSettings() == null || !CompatTarget.specExists(() -> Global.getSettings().getHullSpec(CONCORD_SHIELD_HULL_ID))) {
            return null;
        }
        return Global.getSettings().getHullSpec(CONCORD_SHIELD_HULL_ID).getShieldSpec();
    }

    public static boolean isSierra(PersonAPI person) {
        return person != null && SIERRA_PERSON_ID.equals(person.getId());
    }

    public static boolean hasPhaseConcord(Predicate<String> hasHullMod) {
        return hasHullMod != null && PHASE_CONCORD_HULL_MOD_IDS.stream().anyMatch(hasHullMod);
    }

    public static boolean isFlashbackEncounter(Object encounterContext) {
        for (Class<?> type = encounterContext == null ? null : encounterContext.getClass(); type != null; type = type.getSuperclass()) {
            if (FLASHBACK_ENCOUNTER_CLASS.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    public static boolean inFlashbackEncounter() {
        SectorAPI sector = Global.getSector();
        CampaignUIAPI campaignUI = sector == null ? null : sector.getCampaignUI();
        InteractionDialogAPI dialog = campaignUI == null ? null : campaignUI.getCurrentInteractionDialog();
        return dialog != null && dialog.getPlugin() != null && isFlashbackEncounter(dialog.getPlugin().getContext());
    }

    public static boolean playerHasSierra() {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (playerFleet == null || playerFleet.getFleetData() == null) {
            return false;
        }
        for (FleetMemberAPI member : playerFleet.getFleetData().getMembersListCopy()) {
            ShipVariantAPI variant = member.getVariant();
            if (variant != null && variant.hasHullMod(SIERRAS_CONCORD_HULL_MOD_ID) && !variant.hasTag(INERT_TAG)) {
                return true;
            }
        }
        return false;
    }

    public static PersonAPI sierra() {
        SectorAPI sector = Global.getSector();
        return sector == null || sector.getImportantPeople() == null ? null : sector.getImportantPeople().getPerson(SIERRA_PERSON_ID);
    }

    public static String kindred(boolean capitalised, String fallback) {
        SectorAPI sector = Global.getSector();
        MemoryAPI memory = sector == null ? null : sector.getMemoryWithoutUpdate();
        Object kindred = memory == null ? null : memory.get(capitalised ? CAPITALISED_KINDRED_KEY : KINDRED_KEY);
        return kindred instanceof String name && !name.isBlank() ? name : fallback;
    }

    public static boolean wonWaywardStar() {
        SectorAPI sector = Global.getSector();
        return sector != null && sector.getMemoryWithoutUpdate().contains(WAYWARD_STAR_WON_FLAG);
    }

    static List<String> missingFeatures() {
        List<String> missing = new ArrayList<>();
        if (!CompatTarget.classExists(FLASHBACK_ENCOUNTER_CLASS)) {
            missing.add(FLASHBACK_ENCOUNTER_CLASS + ", whose scripted story fights drop none of Exiled Sector's loot");
        }
        if (!CompatTarget.specExists(() -> Global.getSettings().getShipSystemSpec(CONCORD_SHIFT_SYSTEM_ID))) {
            missing.add("the ship system " + CONCORD_SHIFT_SYSTEM_ID + ", whose ships can take phase nodes");
        }
        if (!CompatTarget.specExists(() -> Global.getSettings().getHullSpec(CONCORD_SHIELD_HULL_ID))) {
            missing.add("the hull " + CONCORD_SHIELD_HULL_ID + ", whose shield colours the Half-Remembered Song gives phase ships");
        }
        missing.addAll(CompatTarget.missingHullMods(PHASE_CONCORD_HULL_MOD_IDS));
        missing.addAll(CompatTarget.missingHullMods(CONCORD_AUGMENT_HULL_MOD_IDS));
        return missing;
    }
}
