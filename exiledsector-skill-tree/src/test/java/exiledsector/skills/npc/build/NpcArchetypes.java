package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static exiledsector.skills.tags.WeaponKind.BALLISTIC;
import static exiledsector.skills.tags.WeaponKind.BEAM;
import static exiledsector.skills.tags.WeaponKind.ENERGY;
import static exiledsector.skills.tags.WeaponKind.MISSILE;
import static exiledsector.skills.tags.WeaponKind.NON_BEAM_ENERGY;
import static exiledsector.skills.tags.WeaponKind.OFFENSIVE_BEAM;

public final class NpcArchetypes {

    public record Archetype(String name, ShipProfile profile, NpcWeaponShare weaponShare) {

        public NpcBuildRequest fitted(NpcBuildRequest request) {
            return request.withFleetBuild(weaponShare, null);
        }
    }

    public static final List<Archetype> ALL = List.of(
            archetype("frigate_energy_shielded", HullSize.FRIGATE, ShieldType.FRONT, 0, 0f,
                    damage(0.15f, 0f, 0.25f, 0.75f), ENERGY, 0.75, NON_BEAM_ENERGY, 0.6, MISSILE, 0.25),
            archetype("frigate_ballistic", HullSize.FRIGATE, ShieldType.FRONT, 0, 0f,
                    damage(0.1f, 0.4f, 0.45f, 0f), BALLISTIC, 0.8, MISSILE, 0.2),
            archetype("frigate_phase", HullSize.FRIGATE, ShieldType.PHASE, 0, 0f,
                    damage(0f, 0f, 0f, 1f), ENERGY, 1, NON_BEAM_ENERGY, 1),
            archetype("frigate_phase_ballistic", HullSize.FRIGATE, ShieldType.PHASE, 0, 0f,
                    damage(0f, 0.5f, 0.5f, 0f), BALLISTIC, 0.7, MISSILE, 0.3),
            archetype("destroyer_lowtech", HullSize.DESTROYER, ShieldType.FRONT, 0, 0f,
                    damage(0.1f, 0.4f, 0.4f, 0f), BALLISTIC, 0.8, MISSILE, 0.2),
            archetype("destroyer_shieldless", HullSize.DESTROYER, ShieldType.NONE, 0, 0f,
                    damage(0.1f, 0.4f, 0.45f, 0f), BALLISTIC, 0.8, MISSILE, 0.2),
            archetype("destroyer_carrier", HullSize.DESTROYER, ShieldType.FRONT, 2, 0f,
                    damage(0.2f, 0.4f, 0.3f, 0f), BALLISTIC, 0.6, MISSILE, 0.4),
            archetype("cruiser_midline", HullSize.CRUISER, ShieldType.FRONT, 0, 0f,
                    damage(0.1f, 0.35f, 0.25f, 0.3f), BALLISTIC, 0.6, ENERGY, 0.3, NON_BEAM_ENERGY, 0.3, MISSILE, 0.1),
            archetype("cruiser_hightech_beam", HullSize.CRUISER, ShieldType.OMNI, 0, 0f,
                    damage(0.15f, 0f, 0.1f, 0.9f), ENERGY, 0.9, BEAM, 0.5, OFFENSIVE_BEAM, 0.4, NON_BEAM_ENERGY, 0.4, MISSILE, 0.1),
            archetype("cruiser_missile", HullSize.CRUISER, ShieldType.FRONT, 0, 0f,
                    damage(0.1f, 0.2f, 0.7f, 0f), MISSILE, 0.7, BALLISTIC, 0.3),
            archetype("cruiser_phase", HullSize.CRUISER, ShieldType.PHASE, 0, 0f,
                    damage(0.1f, 0f, 0.3f, 0.7f), ENERGY, 0.7, NON_BEAM_ENERGY, 0.6, MISSILE, 0.3),
            archetype("cruiser_carrier", HullSize.CRUISER, ShieldType.FRONT, 3, 0f,
                    damage(0.2f, 0f, 0.4f, 0.6f), ENERGY, 0.6, NON_BEAM_ENERGY, 0.5, MISSILE, 0.4),
            archetype("capital_battleship", HullSize.CAPITAL_SHIP, ShieldType.FRONT, 0, 0f,
                    damage(0.1f, 0.4f, 0.35f, 0.15f), BALLISTIC, 0.75, ENERGY, 0.15, BEAM, 0.1, MISSILE, 0.1),
            archetype("capital_carrier", HullSize.CAPITAL_SHIP, ShieldType.FRONT, 6, 0.5f,
                    damage(0.4f, 0f, 0.3f, 0.7f), ENERGY, 0.7, NON_BEAM_ENERGY, 0.4, MISSILE, 0.3),
            archetype("capital_battlecarrier", HullSize.CAPITAL_SHIP, ShieldType.FRONT, 4, 0.25f,
                    damage(0.1f, 0.4f, 0.4f, 0.1f), BALLISTIC, 0.75, ENERGY, 0.1, NON_BEAM_ENERGY, 0.1, MISSILE, 0.15));

    private NpcArchetypes() {
    }

    private record Damage(float pointDefense, float kinetic, float highExplosive, float energy) {
    }

    private static Damage damage(float pointDefense, float kinetic, float highExplosive, float energy) {
        return new Damage(pointDefense, kinetic, highExplosive, energy);
    }

    private static Archetype archetype(String name, HullSize hullSize, ShieldType shieldType, int fighterBays, float bomberWingShare,
                                       Damage damage, Object... shareByKind) {
        Map<WeaponKind, Float> kindShares = new EnumMap<>(WeaponKind.class);
        for (int i = 0; i < shareByKind.length; i += 2) {
            kindShares.put((WeaponKind) shareByKind[i], ((Number) shareByKind[i + 1]).floatValue());
        }
        Map<DamageType, Float> damageShares = new EnumMap<>(DamageType.class);
        damageShares.put(DamageType.KINETIC, damage.kinetic());
        damageShares.put(DamageType.HIGH_EXPLOSIVE, damage.highExplosive());
        damageShares.put(DamageType.ENERGY, damage.energy());
        ShipProfile profile = ShipProfileFixture.of(hullSize, shieldType).fighterBays(fighterBays).weaponKinds(EnumSet.copyOf(kindShares.keySet()))
                .phaseHull(shieldType == ShieldType.PHASE).build();
        return new Archetype(name, profile, new NpcWeaponShare(kindShares, damage.pointDefense(), damageShares, bomberWingShare, 0f));
    }
}
