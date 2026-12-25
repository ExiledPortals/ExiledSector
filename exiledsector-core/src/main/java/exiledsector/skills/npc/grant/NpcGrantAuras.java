package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ExiledSector;
import exiledsector.i18n.StyledText;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

public final class NpcGrantAuras {

    private static final Logger LOG = Logger.getLogger(NpcGrantAuras.class);

    private NpcGrantAuras() {
    }

    public static boolean available(String hullItemId) {
        return ItemDefinitions.get(hullItemId) != null;
    }

    public static List<SkillTypeEffect> effects(String hullItemId, HullSize hullSize) {
        ItemDefinition definition = hullItemId == null ? null : ItemDefinitions.get(hullItemId);
        if (definition == null) {
            return List.of();
        }
        List<SkillTypeEffect> effects = new ArrayList<>();
        for (PoolEntry entry : definition.pool()) {
            for (ModifierLine line : entry.modifier().lines()) {
                SkillEffect effect = effectNamed(hullItemId, line.effectName());
                if (effect != null) {
                    effects.add(new SkillTypeEffect(effect, line.valueFor((line.min() + line.max()) / 2f, hullSize)));
                }
            }
        }
        return effects;
    }

    public static List<StyledText> descriptionLines(String hullItemId) {
        List<StyledText> lines = new ArrayList<>();
        for (SkillTypeEffect effect : effects(hullItemId, null)) {
            lines.add(effect.effect().description(effect.magnitude()));
        }
        return lines;
    }

    public static String displayName(String hullItemId) {
        ItemDefinition definition = ItemDefinitions.get(hullItemId);
        return definition == null ? hullItemId : definition.displayName();
    }

    private static SkillEffect effectNamed(String hullItemId, String effectName) {
        try {
            return SkillEffect.byName(effectName);
        } catch (IllegalArgumentException e) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Skipping the unknown effect " + effectName + " on the NPC aura from " + hullItemId);
            return null;
        }
    }
}
