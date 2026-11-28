package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.DerelictShipEntityPlugin;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial;
import exiledsector.HullIds;
import exiledsector.skills.unlock.DefeatedHullGate;
import org.apache.log4j.Logger;

public final class AbyssSingularity {

    static final String ABYSS_WRECK_TAG = "rat_abyss_wreck";
    private static final Logger LOG = Logger.getLogger(AbyssSingularity.class);
    private static volatile Boolean genesisHullKnown;

    private AbyssSingularity() {
    }

    public static boolean isGateOpen(SectorAPI sector) {
        return DefeatedHullGate.SINGULARITY.isMet(sector) || !canDetectDefeat();
    }

    static boolean canDetectDefeat() {
        Boolean known = genesisHullKnown;
        if (known == null) {
            known = CompatTarget.specExists(() -> Global.getSettings().getHullSpec(RandomAssortmentCompat.GENESIS_HULL_ID));
            genesisHullKnown = known;
            if (!known) {
                LOG.warn("[ExiledSector] Random Assortment of Things has no " + RandomAssortmentCompat.GENESIS_HULL_ID
                        + " hull, so the Singularity win can't be detected; the Abyss unlocks so its volume stays usable.");
            }
        }
        return known;
    }

    static void clearCachedDetection() {
        genesisHullKnown = null;
    }

    public static void checkSaveOnLoad(SectorAPI sector) {
        if (sector == null || DefeatedHullGate.SINGULARITY.isMet(sector)) {
            return;
        }
        if (playerHasRequiem(sector)) {
            DefeatedHullGate.SINGULARITY.open(sector, "the player already has the Abyssal Requiem skill RAT grants for beating the Singularity");
        } else if (genesisWreckExists(sector)) {
            DefeatedHullGate.SINGULARITY.open(sector, "the Genesis-class wreck RAT leaves after the Singularity battle is in the sector");
        }
    }

    private static boolean playerHasRequiem(SectorAPI sector) {
        PersonAPI player = sector.getPlayerPerson();
        return player != null && player.getStats() != null && player.getStats().getSkillLevel(RandomAssortmentCompat.REQUIEM_SKILL_ID) > 0f;
    }

    private static boolean genesisWreckExists(SectorAPI sector) {
        for (StarSystemAPI system : sector.getStarSystems()) {
            for (CustomCampaignEntityAPI entity : system.getCustomEntities()) {
                if (entity.hasTag(ABYSS_WRECK_TAG) && isGenesisWreck(entity)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isGenesisWreck(CustomCampaignEntityAPI entity) {
        if (!(entity.getCustomPlugin() instanceof DerelictShipEntityPlugin derelict) || derelict.getData() == null
                || derelict.getData().ship == null) {
            return false;
        }
        ShipRecoverySpecial.PerShipData ship = derelict.getData().ship;
        if (RandomAssortmentCompat.GENESIS_WRECK_VARIANT_ID.equals(ship.variantId)) {
            return true;
        }
        try {
            ShipVariantAPI variant = ship.getVariant();
            return variant != null && HullIds.isOrDerivesFrom(variant.getHullSpec(), RandomAssortmentCompat.GENESIS_HULL_ID);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
