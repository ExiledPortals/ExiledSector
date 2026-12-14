package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.ship.NpcFitFacts;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.npc.ship.NpcWeaponShare.WingShares;
import exiledsector.skills.npc.weapon.NpcFitFactSurvey;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class NpcArchetypes {

    private static final Map<String, FittedWeapon> VANILLA_WEAPONS = Map.ofEntries(
            Map.entry("amblaster", weapon(WeaponType.ENERGY, WeaponSize.SMALL, false, false, DamageType.ENERGY)),
            Map.entry("annihilatorpod", weapon(WeaponType.MISSILE, WeaponSize.MEDIUM, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("atropos", weapon(WeaponType.MISSILE, WeaponSize.SMALL, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("autopulse", weapon(WeaponType.ENERGY, WeaponSize.LARGE, false, false, DamageType.ENERGY)),
            Map.entry("devastator", weapon(WeaponType.BALLISTIC, WeaponSize.LARGE, false, true, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("dualflak", weapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, true, DamageType.FRAGMENTATION)),
            Map.entry("flak", weapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, true, DamageType.FRAGMENTATION)),
            Map.entry("gravitonbeam", weapon(WeaponType.ENERGY, WeaponSize.MEDIUM, true, false, DamageType.KINETIC)),
            Map.entry("harpoon", weapon(WeaponType.MISSILE, WeaponSize.SMALL, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("jackhammer", weapon(WeaponType.MISSILE, WeaponSize.MEDIUM, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("heavyac", weapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC)),
            Map.entry("heavyblaster", weapon(WeaponType.ENERGY, WeaponSize.MEDIUM, false, false, DamageType.ENERGY)),
            Map.entry("heavyburst", weapon(WeaponType.ENERGY, WeaponSize.MEDIUM, true, true, DamageType.ENERGY)),
            Map.entry("heavymg", weapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, true, DamageType.KINETIC)),
            Map.entry("heavymortar", weapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("heavyneedler", weapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC)),
            Map.entry("hil", weapon(WeaponType.ENERGY, WeaponSize.LARGE, true, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("hurricane", weapon(WeaponType.MISSILE, WeaponSize.LARGE, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("hveldriver", weapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC)),
            Map.entry("ionbeam", weapon(WeaponType.ENERGY, WeaponSize.MEDIUM, true, false, DamageType.ENERGY)),
            Map.entry("ioncannon", weapon(WeaponType.ENERGY, WeaponSize.SMALL, false, false, DamageType.ENERGY)),
            Map.entry("lightac", weapon(WeaponType.BALLISTIC, WeaponSize.SMALL, false, false, DamageType.KINETIC)),
            Map.entry("lightag", weapon(WeaponType.BALLISTIC, WeaponSize.SMALL, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("lightdualac", weapon(WeaponType.BALLISTIC, WeaponSize.SMALL, false, false, DamageType.KINETIC)),
            Map.entry("lightneedler", weapon(WeaponType.BALLISTIC, WeaponSize.SMALL, false, false, DamageType.KINETIC)),
            Map.entry("lightmortar", weapon(WeaponType.BALLISTIC, WeaponSize.SMALL, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("locust", weapon(WeaponType.MISSILE, WeaponSize.LARGE, false, false, DamageType.FRAGMENTATION)),
            Map.entry("mark9", weapon(WeaponType.BALLISTIC, WeaponSize.LARGE, false, false, DamageType.KINETIC)),
            Map.entry("pdburst", weapon(WeaponType.ENERGY, WeaponSize.SMALL, true, true, DamageType.ENERGY)),
            Map.entry("pdlaser", weapon(WeaponType.ENERGY, WeaponSize.SMALL, true, true, DamageType.ENERGY)),
            Map.entry("phasebeam", weapon(WeaponType.ENERGY, WeaponSize.MEDIUM, true, false, DamageType.ENERGY)),
            Map.entry("pilum", weapon(WeaponType.MISSILE, WeaponSize.MEDIUM, false, false, DamageType.FRAGMENTATION)),
            Map.entry("pulselaser", weapon(WeaponType.ENERGY, WeaponSize.MEDIUM, false, false, DamageType.ENERGY)),
            Map.entry("railgun", weapon(WeaponType.BALLISTIC, WeaponSize.SMALL, false, false, DamageType.KINETIC)),
            Map.entry("reaper", weapon(WeaponType.MISSILE, WeaponSize.SMALL, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("sabot", weapon(WeaponType.MISSILE, WeaponSize.SMALL, false, false, DamageType.KINETIC)),
            Map.entry("sabotpod", weapon(WeaponType.MISSILE, WeaponSize.MEDIUM, false, false, DamageType.KINETIC)),
            Map.entry("salamanderpod", weapon(WeaponType.MISSILE, WeaponSize.MEDIUM, false, false, DamageType.FRAGMENTATION)),
            Map.entry("squall", weapon(WeaponType.MISSILE, WeaponSize.LARGE, false, false, DamageType.KINETIC)),
            Map.entry("tpc", weapon(WeaponType.ENERGY, WeaponSize.LARGE, false, false, DamageType.ENERGY)),
            Map.entry("typhoon", weapon(WeaponType.MISSILE, WeaponSize.MEDIUM, false, false, DamageType.HIGH_EXPLOSIVE)),
            Map.entry("vulcan", weapon(WeaponType.BALLISTIC, WeaponSize.SMALL, false, true, DamageType.FRAGMENTATION)));

    private static final Map<String, VanillaWing> VANILLA_WINGS = Map.ofEntries(
            Map.entry("broadsword_wing", new VanillaWing(WingRole.FIGHTER, 4000f)),
            Map.entry("dagger_wing", new VanillaWing(WingRole.BOMBER, 4000f)),
            Map.entry("longbow_wing", new VanillaWing(WingRole.BOMBER, 4000f)),
            Map.entry("piranha_wing", new VanillaWing(WingRole.BOMBER, 4000f)),
            Map.entry("talon_wing", new VanillaWing(WingRole.INTERCEPTOR, 4000f)),
            Map.entry("terminator_wing", new VanillaWing(WingRole.SUPPORT, 0f)),
            Map.entry("thunder_wing", new VanillaWing(WingRole.FIGHTER, 6000f)),
            Map.entry("trident_wing", new VanillaWing(WingRole.BOMBER, 4000f)));

    public record Archetype(String name, String variantId, ShipProfile profile, NpcWeaponShare weaponShare, NpcHullFrame hullFrame,
                            NpcHullMods hullMods, NpcFreedOp freedOp, List<String> weaponIds, float fluxDissipation) {

        public NpcBuildRequest fitted(NpcBuildRequest request) {
            return fittedWith(request, weaponShare);
        }

        public NpcBuildRequest surveyed(NpcBuildRequest request) {
            return surveyed(request, NpcBuildQuality.FACTION);
        }

        public NpcBuildRequest surveyed(NpcBuildRequest request, NpcBuildQuality buildQuality) {
            return fittedWith(request, surveyedWeaponShare(), buildQuality);
        }

        private NpcBuildRequest fittedWith(NpcBuildRequest request, NpcWeaponShare fittedWeaponShare) {
            return fittedWith(request, fittedWeaponShare, NpcBuildQuality.FACTION);
        }

        private NpcBuildRequest fittedWith(NpcBuildRequest request, NpcWeaponShare fittedWeaponShare, NpcBuildQuality buildQuality) {
            return request.withFleetBuild(fittedWeaponShare, null).withHullFrame(hullFrame).withFittedWeapons(weaponIds, buildQuality);
        }

        public NpcWeaponShare surveyedWeaponShare() {
            return VanillaWeaponData.available() ? weaponShare.withFitFacts(fitFacts()) : weaponShare;
        }

        public NpcFitFacts fitFacts() {
            return NpcFitFactSurvey.of(MOUNTED_WEAPONS_BY_VARIANT.getOrDefault(variantId, List.of()), fluxDissipation);
        }

        NpcBuildRequestFixture requestWithHullMods(int nodeCount) {
            return NpcBuildRequestFixture.of(profile, nodeCount).hullMods(hullMods).freedOp(freedOp);
        }
    }

    public static final List<Archetype> ALL = List.of(
            loadout("frigate_energy_shielded", "wolf_Assault", HullSize.FRIGATE, ShieldType.FRONT, 150f, 0)
                    .dissipation(250f)
                    .slots("ENERGY/SMALL 3", "ENERGY/MEDIUM 1", "MISSILE/SMALL 2")
                    .removable("fluxdistributor=4")
                    .weapons("heavyblaster", "2 harpoon", "ioncannon", "2 pdlaser").archetype(),
            loadout("frigate_ballistic", "lasher_CS", HullSize.FRIGATE, ShieldType.FRONT, 300f, 0)
                    .dissipation(240f)
                    .slots("MISSILE/SMALL 2", "BALLISTIC/SMALL 5")
                    .removable("blast_doors=4", "fluxdistributor=4")
                    .permanent("ballistic_rangefinder")
                    .weapons("2 lightdualac", "2 harpoon", "3 vulcan").archetype(),
            loadout("frigate_phase", "afflictor_Strike", HullSize.FRIGATE, ShieldType.PHASE, 400f, 0)
                    .dissipation(460f)
                    .slots("MISSILE/SMALL 2", "HYBRID/SMALL 3")
                    .removable("hardened_subsystems=5", "fluxcoil=4", "adaptive_coils=5")
                    .permanent("phasefield", "delicate", "missleracks")
                    .weapons("2 amblaster", "2 reaper", "pdlaser").archetype(),
            loadout("frigate_phase_ballistic", "gremlin_Strike", HullSize.FRIGATE, ShieldType.PHASE, 450f, 0)
                    .dissipation(170f)
                    .slots("BALLISTIC/SMALL 2", "MISSILE/SMALL 2")
                    .removable("missleracks=8")
                    .permanent("rugged")
                    .weapons("2 lightag", "2 atropos").archetype(),
            loadout("frigate_bays", "tempest_Attack", HullSize.FRIGATE, ShieldType.OMNI, 200f, 1)
                    .dissipation(325f)
                    .slots("ENERGY/MEDIUM 2", "MISSILE/SMALL 1")
                    .removable("targetingunit=4", "missile_autoloader=8")
                    .weapons("pulselaser", "gravitonbeam", "sabot")
                    .wings("terminator_wing").archetype(),
            loadout("destroyer_lowtech", "enforcer_Assault", HullSize.DESTROYER, ShieldType.OMNI, 900f, 0)
                    .dissipation(400f)
                    .slots("BALLISTIC/MEDIUM 5", "MISSILE/SMALL 4")
                    .removable("targetingunit=8", "fluxdistributor=8")
                    .weapons("2 sabot", "2 reaper", "2 heavyac", "heavymortar", "2 flak").archetype(),
            loadout("destroyer_shieldless", "berserker_Assault", HullSize.DESTROYER, ShieldType.NONE, 575f, 0)
                    .dissipation(375f)
                    .slots("BALLISTIC/SMALL 4", "BALLISTIC/MEDIUM 3")
                    .permanent("automated", "rugged")
                    .weapons("3 heavymg", "4 lightmortar").archetype(),
            loadout("destroyer_carrier", "condor_Support", HullSize.DESTROYER, ShieldType.OMNI, 500f, 2)
                    .dissipation(260f)
                    .slots("BALLISTIC/SMALL 2", "MISSILE/MEDIUM 1")
                    .hints(ShipTypeHints.CARRIER)
                    .weapons("salamanderpod", "2 lightac")
                    .wings("2 talon_wing").archetype(),
            loadout("destroyer_battlecarrier", "drover_Strike", HullSize.DESTROYER, ShieldType.FRONT, 400f, 2)
                    .dissipation(285f)
                    .slots("BALLISTIC/SMALL 2", "MISSILE/SMALL 4")
                    .hints(ShipTypeHints.CARRIER, ShipTypeHints.COMBAT)
                    .removable("missleracks=12")
                    .permanent("bdeck")
                    .weapons("2 vulcan", "4 harpoon")
                    .wings("broadsword_wing", "dagger_wing").archetype(),
            loadout("cruiser_midline", "eagle_Assault", HullSize.CRUISER, ShieldType.FRONT, 1000f, 0)
                    .dissipation(990f)
                    .slots("MISSILE/SMALL 2", "ENERGY/SMALL 5", "ENERGY/MEDIUM 3", "BALLISTIC/MEDIUM 3")
                    .removable("targetingunit=15", "missile_autoloader=20")
                    .weapons("2 heavyneedler", "2 atropos", "heavymortar", "ionbeam", "2 gravitonbeam", "2 pdlaser", "2 pdburst").archetype(),
            loadout("cruiser_hightech", "apogee_Balanced", HullSize.CRUISER, ShieldType.FRONT, 750f, 0)
                    .dissipation(890f)
                    .slots("ENERGY/MEDIUM 3", "ENERGY/SMALL 3", "MISSILE/SMALL 1", "ENERGY/LARGE 1", "MISSILE/LARGE 1")
                    .removable("stabilizedshieldemitter=9", "targetingunit=15", "magazines=7")
                    .permanent("hiressensors", "surveying_equipment")
                    .weapons("autopulse", "locust", "sabot", "ioncannon", "ionbeam", "2 heavyburst", "2 pdburst").archetype(),
            loadout("cruiser_missile", "gryphon_Standard", HullSize.CRUISER, ShieldType.FRONT, 800f, 0)
                    .dissipation(360f)
                    .slots("MISSILE/LARGE 1", "BALLISTIC/MEDIUM 1", "BALLISTIC/SMALL 5", "MISSILE/MEDIUM 2", "MISSILE/SMALL 3")
                    .removable("dedicated_targeting_core=15")
                    .weapons("hurricane", "3 reaper", "2 sabotpod", "hveldriver", "5 vulcan").archetype(),
            loadout("cruiser_phase", "doom_Strike", HullSize.CRUISER, ShieldType.PHASE, 1250f, 0)
                    .dissipation(1070f)
                    .slots("MISSILE/MEDIUM 2", "UNIVERSAL/SMALL 4", "ENERGY/MEDIUM 2", "ENERGY/SMALL 4")
                    .removable("fluxbreakers=9", "missleracks=20", "targetingunit=15")
                    .permanent("phasefield", "delicate")
                    .weapons("4 sabot", "2 typhoon", "2 heavyblaster", "4 pdburst").archetype(),
            loadout("cruiser_carrier", "heron_Attack", HullSize.CRUISER, ShieldType.OMNI, 750f, 3)
                    .dissipation(480f)
                    .slots("ENERGY/SMALL 6", "UNIVERSAL/MEDIUM 1")
                    .hints(ShipTypeHints.CARRIER)
                    .removable("targetingunit=15")
                    .weapons("hveldriver", "6 pdlaser")
                    .wings("3 thunder_wing").archetype(),
            loadout("cruiser_combat_hinted_carrier", "heron_Attack", HullSize.CRUISER, ShieldType.OMNI, 750f, 3)
                    .dissipation(480f)
                    .slots("ENERGY/SMALL 6", "UNIVERSAL/MEDIUM 1")
                    .hints(ShipTypeHints.COMBAT)
                    .removable("targetingunit=15")
                    .weapons("hveldriver", "6 pdlaser")
                    .wings("3 thunder_wing").archetype(),
            loadout("capital_battleship", "onslaught_Standard", HullSize.CAPITAL_SHIP, ShieldType.FRONT, 1750f, 0)
                    .dissipation(1100f)
                    .slots("BALLISTIC/MEDIUM 9", "BALLISTIC/SMALL 6", "BUILT_IN/LARGE 2", "BALLISTIC/LARGE 3", "MISSILE/MEDIUM 4")
                    .removable("insulatedengine=15", "armoredweapons=15", "dedicated_targeting_core=25", "auxiliarythrusters=20", "magazines=10")
                    .permanent("hbi")
                    .weapons("2 tpc", "4 annihilatorpod", "mark9", "2 lightac", "2 heavyac", "2 hveldriver", "2 devastator", "4 flak",
                            "4 vulcan", "dualflak").archetype(),
            loadout("capital_carrier", "astral_Elite", HullSize.CAPITAL_SHIP, ShieldType.FRONT, 900f, 6)
                    .dissipation(780f)
                    .slots("ENERGY/SMALL 8", "MISSILE/LARGE 2", "ENERGY/MEDIUM 5")
                    .hints(ShipTypeHints.CARRIER)
                    .removable("expanded_deck_crew=25")
                    .permanent("advancedcore", "missleracks")
                    .weapons("2 squall", "5 gravitonbeam", "4 pdlaser")
                    .wings("2 trident_wing", "2 longbow_wing", "2 broadsword_wing").archetype(),
            loadout("capital_battlecarrier", "legion_Strike", HullSize.CAPITAL_SHIP, ShieldType.FRONT, 1650f, 4)
                    .dissipation(1000f)
                    .slots("BALLISTIC/LARGE 2", "COMPOSITE/MEDIUM 5", "BALLISTIC/SMALL 8")
                    .hints(ShipTypeHints.CARRIER, ShipTypeHints.COMBAT)
                    .removable("heavyarmor=40", "missleracks=30", "dedicated_targeting_core=25")
                    .weapons("5 sabotpod", "2 mark9", "6 vulcan")
                    .wings("4 piranha_wing").archetype(),
            loadout("capital_bays_gunship", "odyssey_Balanced", HullSize.CAPITAL_SHIP, ShieldType.OMNI, 1000f, 2)
                    .dissipation(1500f)
                    .slots("SYNERGY/LARGE 1", "ENERGY/LARGE 2", "SYNERGY/MEDIUM 2", "MISSILE/MEDIUM 1", "ENERGY/SMALL 12")
                    .removable("targetingunit=25", "fluxdistributor=20", "defensive_targeting_array=10")
                    .permanent("hiressensors", "eccm")
                    .weapons("squall", "pilum", "autopulse", "hil", "2 gravitonbeam", "12 pdlaser")
                    .wings("2 longbow_wing").archetype());

    public static final List<Archetype> IDENTITY_CASES = List.of(
            loadout("cruiser_phase_beam", "doom_Attack", HullSize.CRUISER, ShieldType.PHASE, 1250f, 0)
                    .dissipation(910f)
                    .slots("MISSILE/MEDIUM 2", "UNIVERSAL/SMALL 4", "ENERGY/MEDIUM 2", "ENERGY/SMALL 4")
                    .weapons("4 lightneedler", "2 typhoon", "2 phasebeam", "2 pdburst").archetype(),
            loadout("cruiser_battlecarrier_railguns", "mora_Strike", HullSize.CRUISER, ShieldType.OMNI, 1250f, 3)
                    .dissipation(450f)
                    .hints(ShipTypeHints.CARRIER, ShipTypeHints.COMBAT)
                    .slots("BALLISTIC/SMALL 8", "MISSILE/MEDIUM 2")
                    .weapons("3 railgun", "2 sabotpod", "3 vulcan").archetype(),
            loadout("cruiser_battlecarrier_torpedoes", "mora_Torpedo", HullSize.CRUISER, ShieldType.OMNI, 1250f, 3)
                    .dissipation(200f)
                    .hints(ShipTypeHints.CARRIER, ShipTypeHints.COMBAT)
                    .slots("BALLISTIC/SMALL 8", "MISSILE/MEDIUM 2")
                    .weapons("3 lightac", "2 jackhammer", "3 vulcan").archetype());

    private static final Map<String, List<NpcFitFactSurvey.FittedWeapon>> MOUNTED_WEAPONS_BY_VARIANT = mountedWeaponsByVariant();

    private NpcArchetypes() {
    }

    private static Map<String, List<NpcFitFactSurvey.FittedWeapon>> mountedWeaponsByVariant() {
        if (!VanillaWeaponData.available()) {
            return Map.of();
        }
        Set<String> variantIds = new TreeSet<>();
        ALL.forEach(archetype -> variantIds.add(archetype.variantId()));
        IDENTITY_CASES.forEach(archetype -> variantIds.add(archetype.variantId()));
        try {
            return VanillaWeaponData.mountedWeaponsByVariant(variantIds);
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("Could not read the vanilla variants' weapon mounts", e);
        }
    }

    public static Archetype named(String name) {
        for (List<Archetype> archetypes : List.of(ALL, IDENTITY_CASES)) {
            for (Archetype archetype : archetypes) {
                if (archetype.name().equals(name)) {
                    return archetype;
                }
            }
        }
        throw new IllegalArgumentException(name);
    }

    private record VanillaWing(WingRole role, float range) {
    }

    private static FittedWeapon weapon(WeaponType type, WeaponSize size, boolean beam, boolean pointDefense, DamageType damageType) {
        return new FittedWeapon(type, size, beam, pointDefense, damageType);
    }

    private static Loadout loadout(String name, String variantId, HullSize hullSize, ShieldType shieldType, float armour, int fighterBays) {
        return new Loadout(name, variantId, hullSize, shieldType, armour, fighterBays);
    }

    private static final class Loadout {

        private final String name;
        private final String variantId;
        private final HullSize hullSize;
        private final ShieldType shieldType;
        private final float armour;
        private final int fighterBays;
        private float fluxDissipation;
        private final Set<ShipTypeHints> hints = EnumSet.noneOf(ShipTypeHints.class);
        private final Map<String, Integer> removableOpCosts = new TreeMap<>();
        private final Set<String> permanent = new TreeSet<>();
        private final List<String> weaponIds = new ArrayList<>();
        private final List<String> wingIds = new ArrayList<>();
        private final Map<WeaponType, Float> slotWeightByType = new EnumMap<>(WeaponType.class);

        private Loadout(String name, String variantId, HullSize hullSize, ShieldType shieldType, float armour, int fighterBays) {
            this.name = name;
            this.variantId = variantId;
            this.hullSize = hullSize;
            this.shieldType = shieldType;
            this.armour = armour;
            this.fighterBays = fighterBays;
        }

        Loadout dissipation(float variantFluxDissipation) {
            fluxDissipation = variantFluxDissipation;
            return this;
        }

        Loadout hints(ShipTypeHints... hullHints) {
            hints.addAll(List.of(hullHints));
            return this;
        }

        Loadout removable(String... hullModCosts) {
            for (String hullModCost : hullModCosts) {
                String[] parts = hullModCost.split("=");
                removableOpCosts.put(parts[0], Integer.parseInt(parts[1]));
            }
            return this;
        }

        Loadout permanent(String... hullModIds) {
            permanent.addAll(List.of(hullModIds));
            return this;
        }

        Loadout slots(String... countedSlots) {
            for (String countedSlot : countedSlots) {
                String[] parts = countedSlot.split(" ");
                String[] typeAndSize = parts[0].split("/");
                float slotWeight = Integer.parseInt(parts[1]) * mountWeight(WeaponSize.valueOf(typeAndSize[1]));
                slotWeightByType.merge(WeaponType.valueOf(typeAndSize[0]), slotWeight, Float::sum);
            }
            return this;
        }

        private static float mountWeight(WeaponSize slotSize) {
            return switch (slotSize) {
                case LARGE -> NpcWeaponShare.LARGE_MOUNT_WEIGHT;
                case MEDIUM -> NpcWeaponShare.LARGE_MOUNT_WEIGHT / 2f;
                default -> NpcWeaponShare.LARGE_MOUNT_WEIGHT / 4f;
            };
        }

        Loadout weapons(String... countedWeaponIds) {
            weaponIds.addAll(expand(countedWeaponIds));
            return this;
        }

        Loadout wings(String... countedWingIds) {
            wingIds.addAll(expand(countedWingIds));
            return this;
        }

        Archetype archetype() {
            List<FittedWeapon> weapons = new ArrayList<>();
            Set<WeaponKind> weaponKinds = EnumSet.noneOf(WeaponKind.class);
            for (String weaponId : weaponIds) {
                FittedWeapon weapon = VANILLA_WEAPONS.get(weaponId);
                weapons.add(weapon);
                weaponKinds.addAll(NpcWeaponShare.of(List.of(weapon), WingShares.NONE).shareByKind().keySet());
            }
            NpcWeaponShare weaponShare = NpcWeaponShare.of(weapons, wingShares());
            ShipProfile profile = ShipProfileFixture.of(hullSize, shieldType).fighterBays(fighterBays).weaponKinds(weaponKinds).baseArmor(armour)
                    .phaseHull(shieldType == ShieldType.PHASE).automated(permanent.contains("automated")).build();
            NpcHullFrame hullFrame = new NpcHullFrame(hints.contains(ShipTypeHints.CARRIER), hints.contains(ShipTypeHints.COMBAT), fighterBays, false,
                    slotWeightByType);
            NpcHullMods hullMods = new NpcHullMods(removableOpCosts.keySet(), permanent);
            NpcFreedOp freedOp = new NpcFreedOp(opCostPerNode(hullSize), removableOpCosts, NpcSkillTreeBuilder.MAX_NODE_COUNT);
            return new Archetype(name, variantId, profile, weaponShare, hullFrame, hullMods, freedOp, List.copyOf(weaponIds), fluxDissipation);
        }

        private WingShares wingShares() {
            if (wingIds.isEmpty()) {
                return WingShares.NONE;
            }
            int bombers = 0;
            int escorts = 0;
            for (String wingId : wingIds) {
                VanillaWing wing = VANILLA_WINGS.get(wingId);
                bombers += wing.role() == WingRole.BOMBER ? 1 : 0;
                escorts += wing.range() <= 0f ? 1 : 0;
            }
            return new WingShares(bombers / (float) wingIds.size(), escorts / (float) wingIds.size());
        }

        private static int opCostPerNode(HullSize hullSize) {
            return switch (hullSize) {
                case FRIGATE -> SkillNodeOpCost.DEFAULT_FRIGATE;
                case DESTROYER -> SkillNodeOpCost.DEFAULT_DESTROYER;
                case CRUISER -> SkillNodeOpCost.DEFAULT_CRUISER;
                default -> SkillNodeOpCost.DEFAULT_CAPITAL;
            };
        }

        private static List<String> expand(String... countedIds) {
            List<String> ids = new ArrayList<>();
            for (String countedId : countedIds) {
                String[] parts = countedId.split(" ");
                int count = parts.length > 1 ? Integer.parseInt(parts[0]) : 1;
                for (int i = 0; i < count; i++) {
                    ids.add(parts[parts.length - 1]);
                }
            }
            return ids;
        }
    }
}
