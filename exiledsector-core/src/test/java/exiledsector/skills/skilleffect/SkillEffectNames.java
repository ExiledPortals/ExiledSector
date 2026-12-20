package exiledsector.skills.skilleffect;

import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.battle.BattleSkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.skills.skilleffect.readiness.ReadinessSkillEffect;
import exiledsector.skills.skilleffect.scar.ScarSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSkillEffect;
import exiledsector.skills.skilleffect.special.HullItemTypeEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.skilleffect.stationmodule.StationModuleSkillEffect;
import exiledsector.skills.skilleffect.weapon.ScopedWeaponEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

public final class SkillEffectNames {

    private SkillEffectNames() {
    }

    public static Set<String> all() {
        Set<String> names = new HashSet<>();
        Stream.<SkillEffect[]>of(MovementSkillEffect.values(), FluxSkillEffect.values(), DefenseSkillEffect.values(), ShieldSkillEffect.values(),
                        PhaseSkillEffect.values(), ShipSystemSkillEffect.values(), WeaponSkillEffect.values(), OnHitSkillEffect.values(),
                        FighterSkillEffect.values(), AuraSkillEffect.values(), StationModuleSkillEffect.values(), BattleSkillEffect.values(),
                        ReadinessSkillEffect.values(), LogisticsSkillEffect.values(), SpecialSkillEffect.values(), ScarSkillEffect.values())
                .flatMap(Arrays::stream)
                .forEach(effect -> names.add(effect.name()));
        ScopedWeaponEffect.all().forEach(effect -> names.add(effect.name()));
        HullItemTypeEffect.all().forEach(effect -> names.add(effect.name()));
        return Collections.unmodifiableSet(names);
    }
}
