package exiledsector.charts.objective;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.loot.BattleEngagement;
import exiledsector.loot.BattleLoot;
import exiledsector.loot.DropOrigin;
import exiledsector.loot.Loot;
import exiledsector.loot.LootDelivery;
import exiledsector.loot.LootSource;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BossDefeatLootSource implements LootSource {

    public static final BossDefeatLootSource INSTANCE = new BossDefeatLootSource();
    private static final Logger LOG = Logger.getLogger(BossDefeatLootSource.class);

    private static final class FallenInWonEngagements {
        private final Map<CampaignFleetAPI, List<FleetMemberAPI>> lostBySourceFleet = new LinkedHashMap<>();
    }

    private BossDefeatLootSource() {
    }

    private FallenInWonEngagements fallenInWonEngagements(BattleLoot battle) {
        return battle.state(this, FallenInWonEngagements::new);
    }

    @Override
    public void recordEngagement(BattleLoot battle, BattleEngagement engagement) {
        Map<CampaignFleetAPI, List<FleetMemberAPI>> lostBySourceFleet = fallenInWonEngagements(battle).lostBySourceFleet;
        engagement.lostEnemiesBySourceFleet().forEach((sourceFleet, members) ->
                lostBySourceFleet.computeIfAbsent(sourceFleet, fleet -> new ArrayList<>()).addAll(members));
    }

    @Override
    public void engagementLost(BattleLoot battle, BattleEngagement engagement) {
        Map<CampaignFleetAPI, List<FleetMemberAPI>> lostInBattle = new LinkedHashMap<>();
        fallenInWonEngagements(battle).lostBySourceFleet.forEach((sourceFleet, members) -> lostInBattle.put(sourceFleet, new ArrayList<>(members)));
        engagement.lostEnemiesBySourceFleet().forEach((sourceFleet, members) ->
                lostInBattle.computeIfAbsent(sourceFleet, fleet -> new ArrayList<>()).addAll(members));
        try {
            ChartObjectives.skirmishFlagshipsFellInLostBattle(Global.getSector(), lostInBattle);
        } catch (RuntimeException | LinkageError e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Checking whether a Faction Skirmish flagship fell in a lost battle failed", e);
        }
    }

    @Override
    public void addEncounterLoot(BattleLoot battle, CargoAPI loot) {
        Map<CampaignFleetAPI, List<FleetMemberAPI>> lostBySourceFleet = fallenInWonEngagements(battle).lostBySourceFleet;
        Loot fallenBossLoot = Loot.NONE;
        for (Map.Entry<CampaignFleetAPI, List<FleetMemberAPI>> lost : lostBySourceFleet.entrySet()) {
            try {
                fallenBossLoot = fallenBossLoot.plus(ChartObjectives.bossFellInBattle(Global.getSector(), lost.getKey(), lost.getValue()));
            } catch (RuntimeException | LinkageError e) {
                LOG.error(ExiledSector.LOG_PREFIX + "Checking whether the Star Chart boss fell in battle failed", e);
            }
        }
        lostBySourceFleet.clear();
        LootDelivery.toLootScreen(loot, fallenBossLoot, DropOrigin.BATTLE);
    }
}
