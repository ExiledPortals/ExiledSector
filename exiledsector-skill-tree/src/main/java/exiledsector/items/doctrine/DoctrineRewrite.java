package exiledsector.items.doctrine;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ModifierEffect;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.items.modifier.ScaleContext;
import exiledsector.items.modifier.TierRange;
import exiledsector.skills.SkillType;

import java.util.ArrayList;
import java.util.List;

public record DoctrineRewrite(String nodeId, String doctrineDefinitionId, int revision, SkillType originalType, SkillType replacementType,
                              List<DoctrineRewriter.AugmentLine> augmentLines) {

    public DoctrineRewrite {
        augmentLines = List.copyOf(augmentLines);
    }

    public boolean rewritten() {
        return replacementType != null;
    }

    public List<SkillTypeEffect> addedEffects(HullSize hullSize) {
        if (augmentLines.isEmpty()) {
            return List.of();
        }
        ScaleContext context = ScaleContext.of(hullSize, TierRange.NO_TIER);
        List<SkillTypeEffect> effects = new ArrayList<>(augmentLines.size());
        for (DoctrineRewriter.AugmentLine augmentLine : augmentLines) {
            ModifierEffect effect = ItemEffects.forType(ItemType.HULL_ITEM).byName(augmentLine.line().effectName());
            if (effect instanceof SkillEffect skillEffect) {
                effects.add(new SkillTypeEffect(skillEffect, augmentLine.line().valueFor(augmentLine.rolledMagnitude(), context)));
            }
        }
        return effects;
    }
}
