package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.shiptree.ShipSkillData;

public record ShipEffectContext(ShipSkillData shipData, FleetMemberAPI member, ShipVariantAPI variant, HullSize hullSize) {
}
