package exiledsector.skills.tags;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WithSourceMod;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.FittedShipProfile;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipSystemCharges;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSwap;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public record ShipProfile(HullSize hullSize, ShieldAPI.ShieldType shieldType, int fighterBays,
                          Set<WeaponKind> weaponKinds, boolean flagship, float baseArmor, boolean phaseHull,
                          boolean limitedSystemCharges, boolean onlyBuiltInWings, boolean station, boolean automated,
                          boolean scriptedHull, boolean concordShift) {

    public ShipProfile {
        weaponKinds = weaponKinds == null ? Set.of() : Set.copyOf(weaponKinds);
    }

    public ShipProfile(HullSize hullSize, ShieldAPI.ShieldType shieldType, int fighterBays, Set<WeaponKind> weaponKinds,
                       boolean flagship, float baseArmor, boolean phaseHull, boolean limitedSystemCharges, boolean onlyBuiltInWings,
                       boolean station, boolean automated, boolean scriptedHull) {
        this(hullSize, shieldType, fighterBays, weaponKinds, flagship, baseArmor, phaseHull, limitedSystemCharges, onlyBuiltInWings, station,
                automated, scriptedHull, false);
    }

    public ShipProfile(HullSize hullSize, ShieldAPI.ShieldType shieldType, int fighterBays, Set<WeaponKind> weaponKinds,
                       boolean flagship, float baseArmor, boolean phaseHull) {
        this(hullSize, shieldType, fighterBays, weaponKinds, flagship, baseArmor, phaseHull, false);
    }

    public ShipProfile(HullSize hullSize, ShieldAPI.ShieldType shieldType, int fighterBays, Set<WeaponKind> weaponKinds,
                       boolean flagship, float baseArmor, boolean phaseHull, boolean limitedSystemCharges) {
        this(hullSize, shieldType, fighterBays, weaponKinds, flagship, baseArmor, phaseHull, limitedSystemCharges, false);
    }

    public ShipProfile(HullSize hullSize, ShieldAPI.ShieldType shieldType, int fighterBays, Set<WeaponKind> weaponKinds,
                       boolean flagship, float baseArmor, boolean phaseHull, boolean limitedSystemCharges, boolean onlyBuiltInWings) {
        this(hullSize, shieldType, fighterBays, weaponKinds, flagship, baseArmor, phaseHull, limitedSystemCharges, onlyBuiltInWings, false);
    }

    public ShipProfile(HullSize hullSize, ShieldAPI.ShieldType shieldType, int fighterBays, Set<WeaponKind> weaponKinds,
                       boolean flagship, float baseArmor, boolean phaseHull, boolean limitedSystemCharges, boolean onlyBuiltInWings,
                       boolean station) {
        this(hullSize, shieldType, fighterBays, weaponKinds, flagship, baseArmor, phaseHull, limitedSystemCharges, onlyBuiltInWings, station, false);
    }

    public ShipProfile(HullSize hullSize, ShieldAPI.ShieldType shieldType, int fighterBays, Set<WeaponKind> weaponKinds,
                       boolean flagship, float baseArmor, boolean phaseHull, boolean limitedSystemCharges, boolean onlyBuiltInWings,
                       boolean station, boolean automated) {
        this(hullSize, shieldType, fighterBays, weaponKinds, flagship, baseArmor, phaseHull, limitedSystemCharges, onlyBuiltInWings, station,
                automated, false);
    }

    public static ShipProfile of(FleetMemberAPI member) {
        ShipHullSpecAPI hullSpec = member.getHullSpec();
        return new ShipProfile(hullSpec.getHullSize(), FittedShipProfile.fittedShieldType(hullSpec.getShieldType(), member.getVariant()),
                fighterBays(member, hullSpec),
                fittedWeaponKinds(member.getVariant()), member.isFlagship(), hullSpec.getArmorRating(),
                hullSpec.isPhase(), ShipSystemCharges.limited(hullSpec), ShipFacts.onlyBuiltInWings(hullSpec), member.isStation(),
                automated(member.getVariant()), scriptedHull(hullSpec), SecretsOfTheFrontierCompat.hasConcordShift(hullSpec));
    }

    public boolean allowsPhaseNodes() {
        return phaseHull || concordShift;
    }

    public static boolean automated(ShipVariantAPI variant) {
        return variant != null && (variant.hasHullMod(HullMods.AUTOMATED) || variant.hasTag(Tags.AUTOMATED)
                || (variant.getHullSpec() != null && variant.getHullSpec().hasTag(Tags.AUTOMATED)));
    }

    public static boolean scriptedHull(ShipHullSpecAPI hullSpec) {
        SettingsAPI settings = Global.getSettings();
        if (hullSpec == null || settings == null) {
            return false;
        }
        try {
            List<String> builtInMods = hullSpec.getBuiltInMods();
            if (builtInMods != null && builtInMods.stream().map(settings::getHullModSpec).anyMatch(ShipProfile::fromMod)) {
                return true;
            }
            String systemId = ShipSystemSwap.originalSystemId(hullSpec);
            return systemId != null && !systemId.isEmpty() && fromMod(settings.getShipSystemSpec(systemId));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean fromMod(WithSourceMod spec) {
        return spec != null && spec.getSourceMod() != null;
    }

    public ShipFacts facts(Predicate<String> hasHullMod) {
        return facts(hasHullMod, null);
    }

    public ShipFacts facts(Predicate<String> hasHullMod, String hullId) {
        return facts(hasHullMod, hullId, hasHullMod);
    }

    public ShipFacts facts(Predicate<String> hasHullMod, String hullId, Predicate<String> hasFixedHullMod) {
        return new ShipFacts(hullSize, shieldType, phaseHull, baseArmor, limitedSystemCharges, hasHullMod, onlyBuiltInWings, hullId,
                hasFixedHullMod, ShipFacts.hasModuleSlots(hullId), concordShift);
    }

    private static int fighterBays(FleetMemberAPI member, ShipHullSpecAPI hullSpec) {
        int ownBays = member.getStats() != null ? member.getNumFlightDecks() : hullSpec.getFighterBays();
        return member.isStation() ? ownBays + moduleFighterBays(member.getVariant()) : ownBays;
    }

    private static int moduleFighterBays(ShipVariantAPI variant) {
        if (variant == null || variant.getModuleSlots() == null) {
            return 0;
        }
        int moduleBays = 0;
        for (String slotId : variant.getModuleSlots()) {
            ShipVariantAPI moduleVariant = variant.getModuleVariant(slotId);
            if (moduleVariant != null && moduleVariant.getHullSpec() != null) {
                moduleBays += moduleVariant.getHullSpec().getFighterBays();
            }
        }
        return moduleBays;
    }

    private static Set<WeaponKind> fittedWeaponKinds(ShipVariantAPI variant) {
        Set<WeaponKind> fittedKinds = EnumSet.noneOf(WeaponKind.class);
        if (variant == null) {
            return fittedKinds;
        }
        for (String slotId : variant.getFittedWeaponSlots()) {
            WeaponSpecAPI weaponSpec = variant.getWeaponSpec(slotId);
            if (weaponSpec != null) {
                addKinds(fittedKinds, weaponSpec);
            }
        }
        return fittedKinds;
    }

    private static void addKinds(Set<WeaponKind> fittedKinds, WeaponSpecAPI weaponSpec) {
        WeaponType weaponType = weaponSpec.getType();
        if (weaponType != WeaponType.BALLISTIC && weaponType != WeaponType.MISSILE && weaponType != WeaponType.ENERGY) {
            return;
        }
        boolean isBeam = weaponSpec.isBeam();
        if (weaponType == WeaponType.BALLISTIC) {
            fittedKinds.add(WeaponKind.BALLISTIC);
        } else if (weaponType == WeaponType.MISSILE) {
            fittedKinds.add(WeaponKind.MISSILE);
        } else {
            fittedKinds.add(WeaponKind.ENERGY);
            if (!isBeam) {
                fittedKinds.add(WeaponKind.NON_BEAM_ENERGY);
            }
        }
        if (isBeam) {
            fittedKinds.add(WeaponKind.BEAM);
            if (!isPointDefense(weaponSpec)) {
                fittedKinds.add(WeaponKind.OFFENSIVE_BEAM);
            }
        }
    }

    private static boolean isPointDefense(WeaponSpecAPI weaponSpec) {
        Set<AIHints> aiHints = weaponSpec.getAIHints();
        return aiHints != null && (aiHints.contains(AIHints.PD) || aiHints.contains(AIHints.PD_ONLY));
    }
}
