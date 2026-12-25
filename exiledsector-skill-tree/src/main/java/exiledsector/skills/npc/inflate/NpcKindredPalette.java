package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.skills.npc.splash.NpcKindredWeapons;
import exiledsector.skills.npc.splash.NpcSplashPool;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

final class NpcKindredPalette {

    static final String KINDRED_SEED = "kindred";
    static final int LISTED_PER_GROUP = 2;
    static final NpcKindredPalette NONE = new NpcKindredPalette(null, List.of(), Map.of(), 0f, null);

    private final CampaignFleetAPI fleet;
    private final List<NpcSplashPool.Candidate> kindred;
    private final Map<Group, Integer> knownPerGroup;
    private final float quality;
    private final Integer maxTier;

    private record Group(String category, WeaponSize size, int tier) {

        static Group of(WeaponSpecAPI weapon) {
            return new Group(weapon.getAutofitCategory(), weapon.getSize(), weapon.getTier());
        }
    }

    private NpcKindredPalette(CampaignFleetAPI fleet, List<NpcSplashPool.Candidate> kindred, Map<Group, Integer> knownPerGroup, float quality,
                              Integer maxTier) {
        this.fleet = fleet;
        this.kindred = kindred;
        this.knownPerGroup = knownPerGroup;
        this.quality = quality;
        this.maxTier = maxTier;
    }

    static NpcKindredPalette of(CampaignFleetAPI fleet, FactionAPI faction, DefaultFleetInflaterParams params, boolean splashesForbidden) {
        if (faction == null || splashesForbidden) {
            return NONE;
        }
        NpcSplashPool.FactionPool pool = NpcSplashPool.forFaction(faction, params == null ? null : params.timestamp);
        if (pool.kindred().isEmpty()) {
            return NONE;
        }
        Map<Group, Integer> knownPerGroup = new HashMap<>();
        for (String weaponId : pool.knownWeaponIds()) {
            WeaponSpecAPI known = Global.getSettings().getWeaponSpec(weaponId);
            if (known != null) {
                knownPerGroup.merge(Group.of(known), 1, Integer::sum);
            }
        }
        return new NpcKindredPalette(fleet, pool.kindred(), knownPerGroup, params == null ? 0f : params.quality, NpcInflaterMaxTier.of(params));
    }

    List<AvailableWeapon> addTo(List<AvailableWeapon> palette, FleetMemberAPI member) {
        if (kindred.isEmpty() || palette == null) {
            return palette;
        }
        Set<String> listedWeaponIds = new HashSet<>();
        palette.forEach(available -> listedWeaponIds.add(available.getId()));
        int room = NpcKindredWeapons.roomBeside(listedWeaponIds.size());
        Random random = NpcFleetSeeds.shipRandom(fleet, member, KINDRED_SEED);
        List<AvailableWeapon> withKindred = new ArrayList<>(palette);
        for (NpcSplashPool.Candidate candidate : kindred) {
            WeaponSpecAPI spec = candidate.spec();
            boolean offered = random.nextFloat() < chanceOf(spec);
            if (room > 0 && offered && listedWeaponIds.add(spec.getWeaponId())) {
                withKindred.add(new DefaultFleetInflater.AvailableWeaponImpl(spec, NpcWeaponStep.AVAILABLE_COUNT));
                room--;
            }
        }
        return withKindred;
    }

    float chanceOf(WeaponSpecAPI weapon) {
        if (maxTier != null && weapon.getTier() > maxTier) {
            return 0f;
        }
        int sharing = knownPerGroup.getOrDefault(Group.of(weapon), 0);
        return DefaultFleetInflater.getTierProbability(weapon.getTier(), quality) * Math.min(1f, LISTED_PER_GROUP / (sharing + 1f));
    }

    List<WeaponSpecAPI> all() {
        return kindred.stream().map(NpcSplashPool.Candidate::spec).filter(spec -> maxTier == null || spec.getTier() <= maxTier).toList();
    }
}
