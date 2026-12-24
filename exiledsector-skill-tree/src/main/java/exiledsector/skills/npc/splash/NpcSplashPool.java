package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.skills.npc.weapon.NpcFighterOnlyWeapons;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class NpcSplashPool {

    static final float MIN_FIT = 0.72f;
    private static final Logger LOG = Logger.getLogger(NpcSplashPool.class);
    private static Map<String, ProfiledWeapon> cachedProfiledById;
    private static List<ProfiledWeapon> cachedEligible;
    private static final Map<String, FactionPool> CACHED_BY_FACTION = new HashMap<>();

    public record ProfiledWeapon(WeaponSpecAPI spec, NpcWeaponProfile profile) {
    }

    public record Candidate(WeaponSpecAPI spec, NpcWeaponProfile profile, float fit) {

        public String weaponId() {
            return spec.getWeaponId();
        }
    }

    public record FactionPool(Set<String> knownWeaponIds, Set<String> knownHullIds, NpcFactionWeaponProfile profile, List<Candidate> candidates,
                              List<Candidate> kindred) {
    }

    private NpcSplashPool() {
    }

    public static FactionPool forFaction(FactionAPI faction, Long timestamp) {
        if (faction == null) {
            return new FactionPool(Set.of(), Set.of(), NpcFactionWeaponProfile.of(List.of(), Map.of()), List.of(), List.of());
        }
        Set<String> knownWeaponIds = new TreeSet<>();
        for (String weaponId : orEmpty(faction.getKnownWeapons())) {
            if (faction.isWeaponKnownAt(weaponId, timestamp)) {
                knownWeaponIds.add(weaponId);
            }
        }
        Set<String> knownHullIds = new TreeSet<>();
        for (String hullId : orEmpty(faction.getKnownShips())) {
            if (faction.isShipKnownAt(hullId, timestamp)) {
                knownHullIds.add(hullId);
            }
        }
        FactionPool cached = CACHED_BY_FACTION.get(faction.getId());
        if (cached != null && cached.knownWeaponIds().equals(knownWeaponIds) && cached.knownHullIds().equals(knownHullIds)) {
            return cached;
        }
        FactionPool pool = buildFactionPool(knownWeaponIds, knownHullIds);
        CACHED_BY_FACTION.put(faction.getId(), pool);
        return pool;
    }

    public static int eligibleCount() {
        return eligible().size();
    }

    public static void clearCache() {
        cachedProfiledById = null;
        cachedEligible = null;
        CACHED_BY_FACTION.clear();
        NpcStockMounts.clearCache();
    }

    private static FactionPool buildFactionPool(Set<String> knownWeaponIds, Set<String> knownHullIds) {
        Map<String, ProfiledWeapon> profiledById = profiledById();
        List<ProfiledWeapon> knownWeapons = new ArrayList<>();
        for (String weaponId : knownWeaponIds) {
            ProfiledWeapon known = profiledById.get(weaponId);
            if (known != null) {
                knownWeapons.add(known);
            }
        }
        NpcFactionWeaponProfile factionProfile = NpcFactionWeaponProfile.of(knownWeapons, NpcStockMounts.onHulls(knownHullIds));
        List<Candidate> foreign = new ArrayList<>();
        for (ProfiledWeapon eligible : eligible()) {
            if (!knownWeaponIds.contains(eligible.spec().getWeaponId())) {
                foreign.add(new Candidate(eligible.spec(), eligible.profile(), factionProfile.fitOf(eligible.spec(), eligible.profile())));
            }
        }
        List<Candidate> candidates = new ArrayList<>(foreign.stream().filter(candidate -> candidate.fit() >= MIN_FIT).toList());
        candidates.sort(Comparator.comparing(Candidate::weaponId));
        return new FactionPool(Set.copyOf(knownWeaponIds), Set.copyOf(knownHullIds), factionProfile, List.copyOf(candidates),
                List.copyOf(NpcKindredWeapons.closest(foreign)));
    }

    private static Map<String, ProfiledWeapon> profiledById() {
        if (cachedProfiledById == null) {
            Map<String, ProfiledWeapon> profiledById = new LinkedHashMap<>();
            Collection<WeaponSpecAPI> specs = Global.getSettings().getAllWeaponSpecs();
            for (WeaponSpecAPI spec : specs == null ? List.<WeaponSpecAPI>of() : specs) {
                NpcWeaponProfile profile = spec == null ? null : NpcWeaponProfiles.of(spec.getWeaponId());
                if (profile != null) {
                    profiledById.putIfAbsent(spec.getWeaponId(), new ProfiledWeapon(spec, profile));
                }
            }
            cachedProfiledById = profiledById;
        }
        return cachedProfiledById;
    }

    private static List<ProfiledWeapon> eligible() {
        if (cachedEligible == null) {
            SettingsAPI settings = Global.getSettings();
            Set<String> fighterOnlyWeaponIds = NpcFighterOnlyWeapons.of(settings);
            Set<String> builtInWeaponIds = builtInWeaponIds(settings);
            Set<String> knownByAnyFaction = knownByAnyFactionSpec(settings);
            List<ProfiledWeapon> eligible = new ArrayList<>();
            for (ProfiledWeapon weapon : profiledById().values()) {
                String weaponId = weapon.spec().getWeaponId();
                boolean orphan = !knownByAnyFaction.contains(weaponId);
                if (fighterOnlyWeaponIds.contains(weaponId) || orphan && builtInWeaponIds.contains(weaponId) || NpcSplashStops.stops(weapon.spec())
                        || NpcOutlierWeapons.keptOut(weapon.spec())) {
                    continue;
                }
                if (NpcAutofitTags.agreeWith(weapon.spec(), weapon.profile())) {
                    eligible.add(weapon);
                }
            }
            cachedEligible = List.copyOf(eligible);
        }
        return cachedEligible;
    }

    private static Set<String> builtInWeaponIds(SettingsAPI settings) {
        Set<String> builtInWeaponIds = new HashSet<>();
        Collection<ShipHullSpecAPI> hullSpecs = settings.getAllShipHullSpecs();
        for (ShipHullSpecAPI hullSpec : hullSpecs == null ? List.<ShipHullSpecAPI>of() : hullSpecs) {
            try {
                Map<String, String> builtInWeapons = hullSpec.getBuiltInWeapons();
                if (builtInWeapons != null) {
                    builtInWeaponIds.addAll(builtInWeapons.values());
                }
            } catch (RuntimeException e) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Skipping hull " + hullSpec.getHullId() + " when finding built-in weapons for splashes", e);
            }
        }
        return builtInWeaponIds;
    }

    static Set<String> knownByAnyFactionSpec(SettingsAPI settings) {
        Set<String> known = new HashSet<>();
        List<FactionSpecAPI> factionSpecs = settings.getAllFactionSpecs();
        for (FactionSpecAPI factionSpec : factionSpecs == null ? List.<FactionSpecAPI>of() : factionSpecs) {
            if (factionSpec != null && !Factions.PLAYER.equals(factionSpec.getId()) && factionSpec.getKnownWeapons() != null) {
                known.addAll(factionSpec.getKnownWeapons());
            }
        }
        return known;
    }

    private static Set<String> orEmpty(Set<String> ids) {
        return ids == null ? Set.of() : ids;
    }
}
