package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.StyledText;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.function.Consumer;

public record SystemSwapBacking(String systemId, Consumer<ShipAPI> onShipCreated) implements EffectBacking {

    public SystemSwapBacking(String systemId) {
        this(systemId, ship -> {
        });
    }

    public static String systemOf(SkillEffect effect) {
        return effect instanceof BackedSkillEffect backed && backed.backing() instanceof SystemSwapBacking systemSwap ? systemSwap.systemId() : null;
    }

    @Override
    public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        if (stats.getFleetMember() != null) {
            ShipSystemSwap.sync(stats.getVariant(), systemId);
        }
    }

    @Override
    public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
        onShipCreated.accept(ship);
    }

    @Override
    public boolean supportsTemporaryGating() {
        return false;
    }

    @Override
    public StyledText description(SkillEffect effect, float magnitude) {
        return EffectText.templated(effect, magnitude);
    }
}
