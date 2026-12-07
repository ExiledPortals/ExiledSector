package exiledsector.data;

import exiledsector.items.HullItemRows;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.skills.tags.SkillTags;
import exiledsector.ui.cargo.AnimatedItemIcons;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModWormholeAnchorDataTest {

    private static final String BEACON_ANCHOR = "wormhole_anchor_exotech";
    private static final String BEACON_VOLUME = "exotech";
    private static final String OMEGA_ANCHOR = "wormhole_anchor_omega";
    private static final String OMEGA_VOLUME = "omega";
    private static final String BAKED_ICON_PREFIX = "graphics/exiledSector/items/anchors/wormhole_anchor_";
    // TODO bake the Explorarium, Melodic and Dustkeeper anchor icons with tools/WormholeAnchorIcons.java once their colours are approved
    private static final Map<String, String> PLACEHOLDER_ICONS = Map.of(
            "domain_drones", BAKED_ICON_PREFIX + "threat.png",
            "melodic", BAKED_ICON_PREFIX + "shrouded.png",
            "dustkeeper", BAKED_ICON_PREFIX + "shrouded.png");

    @Test
    void everyVolumeButCoreHasExactlyOneAnchor() throws Exception {
        List<ItemDefinition> anchors = shippedAnchors();
        Set<String> anchoredVolumes = new TreeSet<>();
        List<String> violations = new ArrayList<>();
        for (ItemDefinition anchor : anchors) {
            if (!anchoredVolumes.add(WormholeAnchorDefinitions.volume(anchor.id()))) {
                violations.add(anchor.id() + " leads to a volume that already has an anchor");
            }
        }
        for (String volume : SkillTags.VOLUME) {
            if (!SkillTags.CORE_VOLUME.equals(volume) && !anchoredVolumes.contains(volume)) {
                violations.add(volume + " has no anchor");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void onlyTheBeaconAnchorHasAnUnlockAndNoAnchorIsUnique() throws Exception {
        List<String> violations = new ArrayList<>();
        for (ItemDefinition anchor : shippedAnchors()) {
            boolean beacon = BEACON_ANCHOR.equals(anchor.id());
            if (beacon && (!ItemUnlock.RAT_PLAYER_EXOSHIP.id().equals(anchor.unlock()) || !AnimatedItemIcons.BEACON_PATH.equals(anchor.icon()))) {
                violations.add(anchor.id() + " should wait for the exoship and use the beacon icon");
            }
            if (!beacon && !anchor.unlock().isEmpty()) {
                violations.add(anchor.id() + " has the unlock " + anchor.unlock());
            }
            if (anchor.unique()) {
                violations.add(anchor.id() + " is unique");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyAnchorButTheBeaconHasItsOwnBakedIconAndEveryAnchorADistinctColourAndCrest() throws Exception {
        Map<Color, String> anchorsByColour = new HashMap<>();
        List<String> violations = new ArrayList<>();
        for (ItemDefinition anchor : shippedAnchors()) {
            String volume = WormholeAnchorDefinitions.volume(anchor.id());
            WormholeAnchorDefinitions.AnchorStyle style = WormholeAnchorDefinitions.style(anchor.id());
            String expectedIcon = PLACEHOLDER_ICONS.getOrDefault(volume, BAKED_ICON_PREFIX + volume.toLowerCase(Locale.ROOT) + ".png");
            if (!BEACON_VOLUME.equals(volume) && !expectedIcon.equals(anchor.icon())) {
                violations.add(anchor.id() + " uses " + anchor.icon() + " instead of " + expectedIcon);
            }
            if (WormholeAnchorDefinitions.DEFAULT_COLOR.equals(style.color())) {
                violations.add(anchor.id() + " has no colour");
            }
            if (style.crestFactionId() == null) {
                violations.add(anchor.id() + " has no crest faction");
            }
            String sameColour = anchorsByColour.putIfAbsent(style.color(), anchor.id());
            if (sameColour != null) {
                violations.add(anchor.id() + " has the colour of " + sameColour);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void onlyTheOmegaAnchorAlwaysDropsAndOnlyFromOmegaFleets() throws Exception {
        List<String> violations = new ArrayList<>();
        for (ItemDefinition anchor : shippedAnchors()) {
            FactionFleetDrops.Source fleetDrop = FactionFleetDrops.source(anchor.id());
            boolean omega = OMEGA_ANCHOR.equals(anchor.id());
            if (omega && (!fleetDrop.guaranteed() || !OMEGA_VOLUME.equals(fleetDrop.volume()) || !fleetDrop.extraFactionIds().isEmpty())) {
                violations.add(anchor.id() + " should always drop, and only from omega fleets");
            }
            if (!omega && fleetDrop.guaranteed()) {
                violations.add(anchor.id() + " always drops");
            }
        }

        assertEquals(List.of(), violations);
    }

    private static List<ItemDefinition> shippedAnchors() throws Exception {
        WormholeAnchorDefinitions.register(HullItemRows.shippedRows(WormholeAnchorDefinitions.DATA_PATH));
        return List.copyOf(ItemDefinitions.ofType(ItemType.WORMHOLE_ANCHOR));
    }
}
