package exiledsector.skills.npc.level;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.compat.SymbioticVoidCreaturesCompat;

import java.util.Random;

public final class NpcShipSelector {

    private NpcShipSelector() {
    }

    public static boolean isCandidate(FleetMemberAPI member) {
        return member != null && !member.isFighterWing() && (!member.isStation() || NpcTreeConfig.levelsStations()) && !member.isCivilian()
                && !member.isMothballed() && member.getVariant() != null && !SymbioticVoidCreaturesCompat.stripsOtherHullMods(member.getVariant());
    }

    public static boolean isChosen(FleetMemberAPI member, Random random) {
        return isChosen(member, random, NpcTreeConfig.otherShipChance());
    }

    public static boolean isChosen(FleetMemberAPI member, Random random, float otherShipChance) {
        boolean chanceRoll = random.nextFloat() < otherShipChance;
        if (member.isStation()) {
            return true;
        }
        if (NpcTreeConfig.levelsOfficeredShips() && hasOfficer(member)) {
            return true;
        }
        if (NpcTreeConfig.levelsFlagship() && member.isFlagship()) {
            return true;
        }
        return chanceRoll;
    }

    private static boolean hasOfficer(FleetMemberAPI member) {
        PersonAPI captain = member.getCaptain();
        return captain != null && !captain.isDefault();
    }
}
