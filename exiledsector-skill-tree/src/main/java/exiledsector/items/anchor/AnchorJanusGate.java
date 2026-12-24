package exiledsector.items.anchor;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.JanusDevice;
import exiledsector.ModSettings;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.unlock.AnchorFinds;

public final class AnchorJanusGate {

    public static final String ALLOW_BEFORE_JANUS_FIELD_ID = "exiledSector_anchorsBeforeJanus";
    public static final boolean DEFAULT_ALLOW_BEFORE_JANUS = false;

    private AnchorJanusGate() {
    }

    public static boolean open(SectorAPI sector) {
        return JanusDevice.obtained(sector) || ModSettings.booleanOr(ALLOW_BEFORE_JANUS_FIELD_ID, DEFAULT_ALLOW_BEFORE_JANUS);
    }

    public static boolean applies(String definitionId) {
        return definitionId != null && !SkillTags.JANUS_EXEMPT_VOLUMES.contains(WormholeAnchorDefinitions.volume(definitionId));
    }

    public static boolean withholds(String definitionId, SectorAPI sector) {
        return applies(definitionId) && !open(sector);
    }

    public static boolean revealsStableLocations(SectorAPI sector) {
        if (open(sector)) {
            return true;
        }
        if (sector == null) {
            return false;
        }
        return SkillTags.JANUS_EXEMPT_VOLUMES.stream().anyMatch(volume -> AnchorFinds.isFound(sector, volume))
                || ItemStore.get().owned().stream().anyMatch(AnchorJanusGate::isExemptAnchor);
    }

    private static boolean isExemptAnchor(Item item) {
        String volume = item instanceof WormholeAnchor ? WormholeAnchorDefinitions.volume(item.definitionId()) : null;
        return volume != null && SkillTags.JANUS_EXEMPT_VOLUMES.contains(volume);
    }
}
