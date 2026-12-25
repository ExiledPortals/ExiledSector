package exiledsector.data;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.items.subroutine.ModspecCaches;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.items.subroutine.SubroutineNodePools;
import exiledsector.items.doctrine.DoctrineArchiveDefinition;
import exiledsector.items.doctrine.DoctrineArchives;
import exiledsector.items.doctrine.DoctrineLayer;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.doctrine.DoctrineRewrite;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.radius.NodeRadii;
import exiledsector.testkit.TestGame;
import exiledsector.ui.cargo.DoctrineIconFx;
import exiledsector.ui.cargo.DoctrineScreen;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModSubroutineDataTest {

    private static final String DOCTRINE_TYPE_PREFIX = "doctrine_";
    private static final String DOCTRINE_ARCHIVE_PREFIX = "doctrine_archive_";
    private static final String LUDDIC_DOCTRINE = "doctrine_archive_luddic";
    private static final int FEWEST_AUGMENT_MODIFIERS = 3;
    private static final long ROLL_SEED = 4471L;

    @Test
    void everyModspecCacheIsAUniqueWithNotablesToRollAndChancesAboveZero() throws Exception {
        RealSkillData.load();
        ItemFixtures.registerShippedItems();
        ModspecCaches.register(HullItemRows.shippedRows(SubroutineDefinitions.dataPath()));
        List<String> violations = new ArrayList<>();
        if (ModspecCaches.bases().isEmpty()) {
            violations.add("no modspec cache loads");
        }
        for (ModspecCaches.CacheBase base : ModspecCaches.bases()) {
            ItemDefinition definition = ItemDefinitions.get(base.definitionId());
            if (!definition.unique()) {
                violations.add(base.definitionId() + " is not unique");
            }
            if (SubroutineNodePools.candidates(definition).isEmpty()) {
                violations.add(base.definitionId() + " has no notable to roll");
            }
            if (base.dropChance() <= 0f || base.salvageChance() <= 0f) {
                violations.add(base.definitionId() + " never drops from fleets or salvage");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void uniqueSubroutineDescriptionsAndDoctrineNodeFlavourHaveNoNumbers() throws Exception {
        RealSkillData.load();
        List<String> violations = new ArrayList<>();
        for (SkillType type : SkillTree.getAllTypes().values()) {
            String flavour = type.getFlavourText();
            if (type.getId().startsWith(DOCTRINE_TYPE_PREFIX) && flavour != null && hasDigit(flavour)) {
                violations.add(type.getId() + ": " + flavour);
            }
        }
        JSONArray subroutines = HullItemRows.shippedRows(SubroutineDefinitions.dataPath());
        for (int index = 0; index < subroutines.length(); index++) {
            JSONObject row = subroutines.getJSONObject(index);
            String description = row.optString("description", "");
            if (SubroutineKind.UNIQUE.id().equals(row.optString(SubroutineDefinitions.SUBROUTINE_KIND_COLUMN))
                    && (description.isEmpty() || hasDigit(description))) {
                violations.add(row.getString("id") + ": \"" + description + "\"");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyAugmentingDoctrineHasAtLeastThreeModifiersAndTheLuddicDoctrinesSmallNodesHaveNoEffects() throws Exception {
        loadShippedDoctrines();
        List<String> violations = new ArrayList<>();
        for (DoctrineArchiveDefinition archive : DoctrineArchives.all()) {
            if (archive.augments() && archive.modifierPool().size() < FEWEST_AUGMENT_MODIFIERS) {
                violations.add(archive.definitionId() + " augments with only " + archive.modifierPool().size() + " modifiers");
            }
        }
        for (String typeId : DoctrineArchives.get(LUDDIC_DOCTRINE).smallTypeIds()) {
            if (!SkillTree.getType(typeId).getEffects().isEmpty()) {
                violations.add(LUDDIC_DOCTRINE + " small node " + typeId + " has effects");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyDoctrineRewritesNodesAroundEverySocketOfTheRealTree() throws Exception {
        loadShippedDoctrines();
        NodeRadii.register(ProjectFiles.readJson(ProjectFiles.gameFile(NodeRadii.DATA_PATH)));
        List<String> violations = new ArrayList<>();
        try (TestGame game = TestGame.openInCampaign()) {
            List<SkillNode> sockets = SkillTree.getAllNodes().values().stream().filter(node -> node.getType().getTier() == SkillTier.SOCKET).toList();
            if (sockets.isEmpty()) {
                violations.add("the tree has no sockets");
            }
            for (DoctrineArchiveDefinition archive : DoctrineArchives.all()) {
                int rewrittenNodes = 0;
                for (SkillNode socket : sockets) {
                    ShipSkillData data = new ShipSkillData();
                    ShipTrees.allocate(data, socket, 0);
                    Item doctrine = ItemStore.get().add(ItemData.rolled(ItemDefinitions.get(archive.definitionId()), ROLL_SEED));
                    data.socketItem(socket.getId(), doctrine.id());
                    DoctrineLayer layer = DoctrineOverrides.layer(data);
                    for (DoctrineRewrite rewrite : layer.rewrites().values()) {
                        violations.addAll(rewriteProblems(archive, socket, rewrite));
                    }
                    rewrittenNodes += layer.rewrites().size();
                    DoctrineOverrides.forget(data);
                }
                if (rewrittenNodes == 0) {
                    violations.add(archive.definitionId() + " rewrites no node around any socket");
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyInfestedDoctrineDropsOnlyFromItsOwnFleetsAndNoArchiveIsBornCorrupted() throws Exception {
        loadShippedDoctrines();
        List<String> violations = new ArrayList<>();
        for (DoctrineArchiveDefinition archive : DoctrineArchives.all()) {
            String definitionId = archive.definitionId();
            boolean infested = archive.infestation() != null;
            FactionFleetDrops.Source fleetDrop = FactionFleetDrops.source(definitionId);
            if (infested != DoctrineArchives.infested(definitionId)) {
                violations.add(definitionId + " infestation and infested flag disagree");
            }
            if (infested && (fleetDrop == null || fleetDrop.anyFaction() || fleetDrop.extraFactionIds().isEmpty())) {
                violations.add(definitionId + " is infested but does not drop only from its own fleets");
            }
            if (!infested && fleetDrop != null) {
                violations.add(definitionId + " is not infested but has a fleet drop of its own");
            }
            if (Item.create("archive_" + definitionId, definitionId, ROLL_SEED, List.of()).corrupted()) {
                violations.add(definitionId + " is born corrupted");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyRegularDoctrineUsesItsBakedStillAndHasAnEmblemAndScreenForItsFaction() throws Exception {
        JSONArray subroutines = HullItemRows.shippedRows(SubroutineDefinitions.dataPath());
        JSONArray archives = HullItemRows.shippedRows(DoctrineArchives.DATA_PATH);
        List<String> violations = new ArrayList<>();
        if (!Files.isRegularFile(ProjectFiles.gameFile(DoctrineIconFx.STILL_PREFIX + "frame.png"))) {
            violations.add("the doctrine still frame is missing");
        }
        for (int index = 0; index < archives.length(); index++) {
            JSONObject archive = archives.getJSONObject(index);
            String definitionId = archive.getString("id");
            String icon = iconOf(subroutines, definitionId);
            boolean infested = !archive.optString(DoctrineArchives.INFESTATION_COLUMN).isEmpty();
            if (infested) {
                if (icon.startsWith(DoctrineIconFx.STILL_PREFIX)) {
                    violations.add(definitionId + " is infested but looks like a regular doctrine archive");
                }
                continue;
            }
            String factionId = archive.getString("faction");
            String expectedIcon = DoctrineIconFx.STILL_PREFIX + definitionId.substring(DOCTRINE_ARCHIVE_PREFIX.length()) + ".png";
            if (!expectedIcon.equals(icon)) {
                violations.add(definitionId + " uses " + icon + " instead of " + expectedIcon);
            }
            if (!Files.isRegularFile(ProjectFiles.gameFile(DoctrineIconFx.EMBLEM_PREFIX + factionId + ".png"))) {
                violations.add(definitionId + " has no emblem for " + factionId);
            }
            if (DoctrineScreen.forFaction(factionId) == DoctrineScreen.READOUT) {
                violations.add(definitionId + " has no screen of its own for " + factionId);
            }
        }

        assertEquals(List.of(), violations);
    }

    private static void loadShippedDoctrines() throws Exception {
        RealSkillData.load();
        ItemFixtures.registerShippedItems();
        DoctrineArchives.register(HullItemRows.shippedRows(DoctrineArchives.DATA_PATH));
    }

    private static List<String> rewriteProblems(DoctrineArchiveDefinition archive, SkillNode socket, DoctrineRewrite rewrite) {
        List<String> problems = new ArrayList<>();
        String where = archive.definitionId() + " at " + socket.getId() + ": " + rewrite;
        if (!SkillTree.radii().nodeIdsWithin(socket.getId(), archive.radiusSize()).contains(rewrite.nodeId())) {
            problems.add(where + " is outside the radius");
        }
        if (archive.rewritesNodes()) {
            SkillTier tier = SkillTree.get(rewrite.nodeId()).getType().getTier();
            SkillType replacement = rewrite.replacementType();
            if (!archive.replacementPool(tier).contains(replacement.getId()) || replacement.getItemCost() != null
                    || !replacement.getUnlockConditions().isEmpty()) {
                problems.add(where + " replaces outside the pool or with a gated node");
            }
        } else if (rewrite.addedEffects(HullSize.CRUISER).isEmpty()) {
            problems.add(where + " adds no effects");
        }
        return problems;
    }

    private static String iconOf(JSONArray subroutines, String definitionId) throws Exception {
        for (int index = 0; index < subroutines.length(); index++) {
            if (subroutines.getJSONObject(index).getString("id").equals(definitionId)) {
                return subroutines.getJSONObject(index).getString("icon");
            }
        }
        return "";
    }

    private static boolean hasDigit(String text) {
        return text.chars().anyMatch(Character::isDigit);
    }
}
