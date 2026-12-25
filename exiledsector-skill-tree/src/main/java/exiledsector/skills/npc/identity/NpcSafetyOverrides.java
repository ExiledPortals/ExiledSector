package exiledsector.skills.npc.identity;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.Set;

public final class NpcSafetyOverrides {

    public static final String TYPE_ID = "safety_overrides";
    static final String BRAWLER_ROLE = "brawler";
    static final Set<String> ROLES_WITHOUT_SAFETY_OVERRIDES = Set.of("artillery", "support");
    static final Set<String> PERSONALITIES_ALLOWING_SAFETY_OVERRIDES = Set.of(Personalities.AGGRESSIVE, Personalities.RECKLESS);

    private NpcSafetyOverrides() {
    }

    public static boolean isSafetyOverrides(SkillType type) {
        return type != null && (TYPE_ID.equals(type.getId()) || HullMods.SAFETYOVERRIDES.equals(type.getEquivalentHullModId()));
    }

    public static boolean isSafetyOverridesHullMod(String hullModId) {
        return HullMods.SAFETYOVERRIDES.equals(hullModId);
    }

    public static boolean possibleOn(ShipProfile profile, NpcHullFrame hullFrame, NpcEliteModifiers eliteModifiers) {
        return !eliteModifiers.auraShip() && hullFrame.fighterBays() <= 0 && NpcRoleFact.CAPITAL.valueFor(profile, NpcWeaponShare.NONE) <= 0f;
    }

    public static boolean possibleOn(MemoryAPI fleetMemory, FleetMemberAPI member) {
        if (member.getHullSpec() == null) {
            return false;
        }
        ShipProfile profile = ShipProfile.of(member);
        return possibleOn(profile, NpcHullFrame.of(member, profile), NpcEliteShips.of(fleetMemory, member.getId()));
    }

    public static boolean roleAllows(NpcRole role) {
        return role == null || !ROLES_WITHOUT_SAFETY_OVERRIDES.contains(role.id());
    }

    public static boolean wanted(boolean variantCarries, boolean stockVariantsCarry, boolean targetingCoreTaken, NpcRole role, String personality) {
        if (variantCarries) {
            return true;
        }
        return !targetingCoreTaken && (stockVariantsCarry || brawlerTakes(role, personality));
    }

    private static boolean brawlerTakes(NpcRole role, String personality) {
        return role != null && BRAWLER_ROLE.equals(role.id()) && personality != null && PERSONALITIES_ALLOWING_SAFETY_OVERRIDES.contains(personality);
    }
}
