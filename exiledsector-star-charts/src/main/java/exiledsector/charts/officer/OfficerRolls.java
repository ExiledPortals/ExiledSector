package exiledsector.charts.officer;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.officer.turn.OfficerBoons;
import exiledsector.charts.tree.AtlasTree;

public record OfficerRolls(FlagshipCatalogue catalogue, StartingItemRoll startingItems, ScavengeRoll scavenges, OfficerBoons boons, TrophyRefit refits) {

    public static final OfficerRolls NONE = of(FlagshipCatalogue.NONE);

    public OfficerRolls {
        catalogue = catalogue == null ? FlagshipCatalogue.NONE : catalogue;
        startingItems = startingItems == null ? StartingItemRoll.NONE : startingItems;
        scavenges = scavenges == null ? ScavengeRoll.NONE : scavenges;
        boons = boons == null ? OfficerBoons.NONE : boons;
        refits = refits == null ? TrophyRefit.NONE : refits;
    }

    public static OfficerRolls of(FlagshipCatalogue catalogue) {
        return new OfficerRolls(catalogue, StartingItemRoll.NONE, ScavengeRoll.NONE, OfficerBoons.NONE, TrophyRefit.NONE);
    }

    public static OfficerRolls forSector(SectorAPI sector) {
        OfficerBoons boons = boonsOrNone(sector);
        return new OfficerRolls(FactionFlagships.INSTANCE, OfficerStartingItems.forSector(sector), OfficerScavenging.forSector(sector, boons.luckyScavenging()),
                boons, boons.trophyRefit() ? OfficerTrophyRefits.forSector(sector) : TrophyRefit.NONE);
    }

    private static OfficerBoons boonsOrNone(SectorAPI sector) {
        try {
            AtlasState state = AtlasState.getIfCreated(sector);
            return state == null ? OfficerBoons.NONE : OfficerBoons.of(AtlasTree.atlasEffects(state));
        } catch (RuntimeException e) {
            return OfficerBoons.NONE;
        }
    }
}
