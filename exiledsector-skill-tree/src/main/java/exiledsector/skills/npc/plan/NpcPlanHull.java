package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.GameSpecs;
import exiledsector.SpecTraits;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcTemplateHullMods;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public record NpcPlanHull(HullSize hullSize, boolean shielded, boolean phase, NpcHullFrame hullFrame, float maxSpeed,
                          Set<NpcWeaponFamily> templateArmedGroups, Set<String> builtInHullModIds) {

    public NpcPlanHull {
        templateArmedGroups = templateArmedGroups == null ? null : Collections.unmodifiableSet(templateArmedGroups.isEmpty()
                ? EnumSet.noneOf(NpcWeaponFamily.class) : EnumSet.copyOf(templateArmedGroups));
        builtInHullModIds = builtInHullModIds == null ? Set.of() : Set.copyOf(builtInHullModIds);
    }

    public NpcPlanHull(HullSize hullSize, boolean shielded, boolean phase, NpcHullFrame hullFrame, float maxSpeed,
                       Set<NpcWeaponFamily> templateArmedGroups) {
        this(hullSize, shielded, phase, hullFrame, maxSpeed, templateArmedGroups, Set.of());
    }

    public NpcPlanHull(HullSize hullSize, boolean shielded, boolean phase, NpcHullFrame hullFrame, float maxSpeed) {
        this(hullSize, shielded, phase, hullFrame, maxSpeed, null);
    }

    public static NpcPlanHull of(ShipHullSpecAPI hullSpec) {
        return of(hullSpec, null);
    }

    public static NpcPlanHull of(FleetMemberAPI member) {
        ShipVariantAPI template = NpcTemplateHullMods.templateOf(member);
        return of(member.getHullSpec(), template == null ? null : armedGroupsOf(template));
    }

    private static NpcPlanHull of(ShipHullSpecAPI hullSpec, Set<NpcWeaponFamily> templateArmedGroups) {
        ShieldType shieldType = hullSpec.getShieldType();
        boolean shielded = SpecTraits.hasShields(shieldType);
        NpcHullFrame hullFrame = new NpcHullFrame(NpcHullFrame.hasCarrierHint(hullSpec), false, hullSpec.getFighterBays(), false,
                NpcHullFrame.slotWeightsOf(hullSpec));
        ShipHullSpecAPI.EngineSpecAPI engineSpec = hullSpec.getEngineSpec();
        float maxSpeed = engineSpec == null ? 0f : engineSpec.getMaxSpeed();
        return new NpcPlanHull(hullSpec.getHullSize(), shielded, hullSpec.isPhase(), hullFrame, maxSpeed, templateArmedGroups,
                hullSpec.getBuiltInMods() == null ? Set.of() : Set.copyOf(hullSpec.getBuiltInMods()));
    }

    private static Set<NpcWeaponFamily> armedGroupsOf(ShipVariantAPI template) {
        Set<NpcWeaponFamily> armedGroups = EnumSet.noneOf(NpcWeaponFamily.class);
        for (String weaponId : NpcWeaponProfiles.fittedWeaponIds(template)) {
            WeaponSpecAPI weaponSpec = GameSpecs.weaponOrNull(weaponId);
            NpcWeaponFamily family = weaponSpec == null || SpecTraits.isPointDefense(weaponSpec) ? null : familyOf(weaponSpec);
            if (family != null) {
                armedGroups.add(family);
            }
        }
        if (template.getWings() != null && template.getWings().stream().anyMatch(wingId -> wingId != null && !wingId.isEmpty())) {
            armedGroups.add(NpcWeaponFamily.STRIKECRAFT);
        }
        return armedGroups.isEmpty() ? null : armedGroups;
    }

    private static NpcWeaponFamily familyOf(WeaponSpecAPI weaponSpec) {
        NpcWeaponFamily profiledFamily = NpcWeaponProfiles.familyOf(weaponSpec.getWeaponId());
        if (profiledFamily != null) {
            return profiledFamily;
        }
        return NpcWeaponFamily.of(weaponSpec.getType(), weaponSpec.isBeam(), weaponSpec.getType() == WeaponType.MISSILE, weaponSpec.getDamageType());
    }

    public int fighterBays() {
        return hullFrame.fighterBays();
    }

    public float slotWeight(NpcWeaponFamily family) {
        return family.slotWeightIn(hullFrame);
    }

    public float mountShare(NpcWeaponFamily family) {
        if (templateArmedGroups != null && !templateArmedGroups.contains(family)) {
            return 0f;
        }
        if (family == NpcWeaponFamily.STRIKECRAFT) {
            return fighterBays() > 0 ? 1f : 0f;
        }
        float hullMountWeight = hullFrame.hullMountWeight();
        return hullMountWeight <= 0f ? 0f : slotWeight(family) / hullMountWeight;
    }
}
