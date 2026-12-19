package exiledsector.items.doctrine;

import exiledsector.i18n.NumberText;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.skills.SkillTier;

import java.util.ArrayList;
import java.util.List;

public final class DoctrineText {

    private static final List<SkillTier> REWRITTEN_TIERS = List.of(SkillTier.SMALL, SkillTier.NOTABLE, SkillTier.KEYSTONE);

    private DoctrineText() {
    }

    public static StyledText revisionLine(String doctrineDefinitionId, int revision) {
        DoctrineInfestation infestation = infestationOf(doctrineDefinitionId);
        String key = infestation == null ? "socketable.doctrine.revision" : switch (infestation) {
            case THREAT -> "socketable.doctrine.fragmentPattern";
            case SHROUD -> "socketable.doctrine.frequency";
        };
        return Translation.msg(key).arg("revision", String.valueOf(revision)).styled();
    }

    public static StyledText rewrittenBy(DoctrineRewrite rewrite) {
        ItemDefinition definition = ItemDefinitions.get(rewrite.doctrineDefinitionId());
        String doctrineName = definition == null ? rewrite.doctrineDefinitionId() : definition.displayName();
        if (rewrite.rewritten() && infestationOf(rewrite.doctrineDefinitionId()) != null) {
            return Translation.msg("socketable.doctrine.convertedBy").arg("doctrine", doctrineName).styled();
        }
        String key;
        if (RadiusUniques.copiesNotables(definition)) {
            key = "socketable.chaotic.copiedBy";
        } else {
            key = rewrite.rewritten() ? "socketable.doctrine.rewrittenBy" : "socketable.doctrine.augmentedBy";
        }
        return Translation.msg(key).arg("doctrine", doctrineName).arg("revision", String.valueOf(rewrite.revision())).styled();
    }

    public static List<StyledText> effectLines(DoctrineArchiveDefinition archive) {
        if (archive.augments()) {
            return List.of(Translation.msg("socketable.doctrine.augments").count(archive.maxLines()).arg("lines", lineCountText(archive)).styled());
        }
        List<StyledText> lines = new ArrayList<>();
        for (SkillTier tier : REWRITTEN_TIERS) {
            if (archive.replacementPool(tier).isEmpty()) {
                continue;
            }
            String tierName = Translation.text("socketable.doctrine.tier." + tier.name());
            lines.add(archive.infested()
                    ? Translation.msg("socketable.doctrine.converts").arg("tier", tierName)
                    .arg("infestation", Translation.text("socketable.doctrine.infestation." + archive.infestation().name())).styled()
                    : Translation.msg("socketable.doctrine.rewrites").arg("tier", tierName).styled());
        }
        return lines;
    }

    public static String lineCountText(DoctrineArchiveDefinition archive) {
        String fewest = NumberText.format(archive.minLines());
        if (archive.minLines() == archive.maxLines()) {
            return fewest;
        }
        return Translation.msg("codex.socketables.range").arg("low", fewest).arg("high", NumberText.format(archive.maxLines())).text();
    }

    public static String rewritesCodexKey(DoctrineArchiveDefinition archive) {
        return archive.infested() ? "codex.doctrine.converts" : "codex.doctrine.rewrites";
    }

    public static StyledText limitLine() {
        int limit = HullItemType.DOCTRINE_ARCHIVE.socketLimitPerShip();
        return Translation.msg("socketable.doctrine.limit").count(limit).arg("limit", limit).styled();
    }

    private static DoctrineInfestation infestationOf(String doctrineDefinitionId) {
        DoctrineArchiveDefinition archive = DoctrineArchives.get(doctrineDefinitionId);
        return archive == null ? null : archive.infestation();
    }
}
