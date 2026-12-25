package exiledsector.charts.objective;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.CurrentDialog;
import exiledsector.ExiledSector;
import exiledsector.FleetMembers;
import exiledsector.Seeds;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.LootShaper;
import exiledsector.charts.anomaly.skirmish.SkirmishObjective;
import exiledsector.charts.anomaly.skirmish.SkirmishProgress;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.atlas.AtlasProgress;
import exiledsector.charts.loot.ChartDrops;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.charts.loot.ChartLootContext;
import exiledsector.charts.officer.OfficerDefeat;
import exiledsector.items.ItemData;
import exiledsector.loot.DropOrigin;
import exiledsector.loot.Loot;
import exiledsector.loot.LootDelivery;
import exiledsector.loot.LootPods;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class ChartObjectives {

    static final Set<FleetDespawnReason> DEFEAT_REASONS = Set.of(FleetDespawnReason.DESTROYED_BY_BATTLE, FleetDespawnReason.NO_MEMBERS);
    private static final String BOSS_CHARTS_SEED_PREFIX = "bossCharts|";
    private static final String TWIN_BOSS_CHARTS_SEED_SUFFIX = "|twin";
    private static final Logger LOG = Logger.getLogger(ChartObjectives.class);

    private ChartObjectives() {
    }

    static ChartRun trackedRun() {
        ChartRun run = ChartRuns.live();
        if (run == null || run.isObjectiveComplete() || !run.hasBoss()) {
            return null;
        }
        return run;
    }

    public static boolean fleetGone(SectorAPI sector, CampaignFleetAPI fleet, FleetDespawnReason reason, Object param) {
        if (fleet != null && DEFEAT_REASONS.contains(reason)) {
            dropAsPods(twinBossGone(fleet), fleet);
        }
        ChartRun run = trackedRun();
        if (run == null || fleet == null || !DEFEAT_REASONS.contains(reason) || !ChartIds.belongsToRun(fleet, run.runId())) {
            return false;
        }
        if (SkirmishObjective.tracks(run)) {
            boolean inPlayerBattle = param instanceof BattleAPI battle && battle.isPlayerInvolved();
            return dropOutsideBattle(afterSkirmishFall(sector, run, SkirmishObjective.fleetGone(sector, run, fleet, inPlayerBattle), fleet), fleet);
        }
        if (!isBossFleet(run, fleet)) {
            return false;
        }
        completedOutsideBattle(sector, run, fleet);
        return true;
    }

    public static boolean reconcile(SectorAPI sector) {
        ChartRun run = trackedRun();
        StarSystemAPI system = run == null || CurrentDialog.isOpen(sector) ? null : run.system(sector);
        if (system == null) {
            return false;
        }
        if (SkirmishObjective.tracks(run)) {
            return dropOutsideBattle(afterSkirmishFall(sector, run, SkirmishObjective.reconcile(sector, run, system), null), null);
        }
        if (bossStanding(run, system)) {
            return false;
        }
        CampaignFleetAPI bossFleet = bossFleet(sector, run);
        dropAsPods(completed(sector, run, bossFleet), bossFleet);
        return true;
    }

    public static boolean reconcileBeforeClosing(SectorAPI sector, ChartRun run) {
        return !CurrentDialog.isOpen(sector) && reconcileBeforeClosingOutsideBattle(sector, run);
    }

    public static boolean reconcileBeforeClosingOutsideBattle(SectorAPI sector, ChartRun run) {
        StarSystemAPI system = run == null ? null : run.system(sector);
        if (system == null) {
            return false;
        }
        Loot rewards = fallenTwinBossesLoot(run, system);
        CampaignFleetAPI bossFleet = bossFleet(sector, run);
        boolean bossFell = !run.isObjectiveComplete() && !SkirmishObjective.tracks(run) && bossFleet != null && !bossStanding(run, system);
        if (bossFell) {
            rewards = rewards.plus(completed(sector, run, bossFleet));
        }
        LootPods.neverExpire(LootDelivery.toPods(LootPods.Spot.of(sector.getPlayerFleet()), rewards, DropOrigin.ANYWHERE));
        return bossFell;
    }

    private static boolean bossStanding(ChartRun run, StarSystemAPI system) {
        for (CampaignFleetAPI fleet : system.getFleets()) {
            if (!fleet.isDespawning() && !fleet.isEmpty() && isBossFleet(run, fleet)) {
                run.recordBossFlagship(flagshipIdOf(fleet));
                return holdsMember(fleet, run.bossFlagshipId());
            }
        }
        return false;
    }

    private static Loot fallenTwinBossesLoot(ChartRun run, StarSystemAPI system) {
        Loot twinLoot = Loot.NONE;
        for (CampaignFleetAPI fleet : system.getFleets()) {
            if (twinBossFallen(fleet)) {
                twinLoot = twinLoot.plus(twinBossGone(fleet, run));
            }
        }
        return twinLoot;
    }

    private static boolean twinBossFallen(CampaignFleetAPI fleet) {
        String twinFlagshipId = ChartFleetMarks.twinBossFlagshipId(fleet);
        return twinFlagshipId != null && (fleet.isEmpty() || !holdsMember(fleet, twinFlagshipId));
    }
    public static void reconcileTwinBosses(SectorAPI sector) {
        ChartRun run = ChartRuns.live();
        StarSystemAPI system = run == null || CurrentDialog.isOpen(sector) ? null : run.system(sector);
        if (system == null) {
            return;
        }
        for (CampaignFleetAPI fleet : system.getFleets()) {
            if (twinBossFallen(fleet)) {
                dropAsPods(twinBossGone(fleet), fleet);
            }
        }
    }

    public static String flagshipIdOf(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return null;
        }
        FleetMemberAPI flagship = fleet.getFlagship();
        if (flagship == null && fleet.getFleetData() != null) {
            List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
            flagship = members == null || members.isEmpty() ? null : members.get(0);
        }
        return flagship == null ? null : flagship.getId();
    }

    public static CampaignFleetAPI bossFleet(SectorAPI sector, ChartRun run) {
        StarSystemAPI system = sector == null || run == null || !run.hasBoss() ? null : run.system(sector);
        if (system == null) {
            return null;
        }
        for (CampaignFleetAPI fleet : system.getFleets()) {
            if (isBossFleet(run, fleet)) {
                return fleet;
            }
        }
        return null;
    }

    private static boolean isBossFleet(ChartRun run, CampaignFleetAPI fleet) {
        return run.bossFleetId().equals(fleet.getId());
    }

    private static boolean holdsMember(CampaignFleetAPI fleet, String memberId) {
        return memberId == null || fleet.getFleetData() == null || FleetMembers.withId(fleet, memberId) != null;
    }

    public static Loot bossFellInBattle(SectorAPI sector, CampaignFleetAPI sourceFleet, List<FleetMemberAPI> lostMembers) {
        return objectiveBossFell(sector, sourceFleet, lostMembers).plus(twinBossFell(sourceFleet, lostMembers));
    }

    private static Loot objectiveBossFell(SectorAPI sector, CampaignFleetAPI sourceFleet, List<FleetMemberAPI> lostMembers) {
        ChartRun run = trackedRun();
        if (run != null && SkirmishObjective.tracks(run)) {
            SkirmishProgress progress = afterSkirmishFall(sector, run, SkirmishObjective.fellInBattle(sector, run, sourceFleet, lostMembers), sourceFleet);
            return progress.loot();
        }
        if (run == null || sourceFleet == null || run.bossFlagshipId() == null || !isBossFleet(run, sourceFleet)
                || lostMembers.stream().noneMatch(member -> run.bossFlagshipId().equals(member.getId()))) {
            return Loot.NONE;
        }
        return completed(sector, run, sourceFleet);
    }

    static Loot twinBossFell(CampaignFleetAPI sourceFleet, List<FleetMemberAPI> lostMembers) {
        String twinFlagshipId = ChartFleetMarks.twinBossFlagshipId(sourceFleet);
        if (twinFlagshipId == null || lostMembers.stream().noneMatch(member -> twinFlagshipId.equals(member.getId()))) {
            return Loot.NONE;
        }
        return twinBossGone(sourceFleet);
    }

    private static Loot twinBossGone(CampaignFleetAPI twinFleet) {
        return twinBossGone(twinFleet, ChartFleetLedger.liveRunOf(twinFleet));
    }

    private static Loot twinBossGone(CampaignFleetAPI twinFleet, ChartRun run) {
        if (ChartFleetMarks.twinBossFlagshipId(twinFleet) == null) {
            return Loot.NONE;
        }
        MemoryAPI twinMemory = twinFleet.getMemoryWithoutUpdate();
        if (run == null || twinMemory.getBoolean(ChartIds.TWIN_BOSS_CHARTS_GIVEN_MEMORY_KEY)) {
            return Loot.NONE;
        }
        twinMemory.set(ChartIds.TWIN_BOSS_CHARTS_GIVEN_MEMORY_KEY, true);
        return guaranteedBossCharts(run, BOSS_CHARTS_SEED_PREFIX + run.runId() + TWIN_BOSS_CHARTS_SEED_SUFFIX);
    }

    static void fellInWonEngagement(CampaignFleetAPI sourceFleet, List<FleetMemberAPI> lostMembers) {
        ChartRun run = trackedRun();
        if (run != null && SkirmishObjective.tracks(run)) {
            SkirmishObjective.fellInWonEngagement(run, sourceFleet, lostMembers);
        }
    }

    static boolean skirmishFlagshipsFellInLostBattle(SectorAPI sector, Map<CampaignFleetAPI, List<FleetMemberAPI>> lostBySourceFleet) {
        ChartRun run = trackedRun();
        if (run == null || !SkirmishObjective.tracks(run)) {
            return false;
        }
        boolean anyFell = false;
        for (Map.Entry<CampaignFleetAPI, List<FleetMemberAPI>> lost : lostBySourceFleet.entrySet()) {
            SkirmishProgress progress = SkirmishObjective.fellInBattle(sector, run, lost.getKey(), lost.getValue());
            anyFell |= dropOutsideBattle(afterSkirmishFall(sector, run, progress, lost.getKey()), lost.getKey());
        }
        return anyFell;
    }

    private static void completedOutsideBattle(SectorAPI sector, ChartRun run, CampaignFleetAPI fallenFleet) {
        dropAsPods(completed(sector, run, fallenFleet), fallenFleet);
    }

    private static boolean dropOutsideBattle(SkirmishProgress progress, CampaignFleetAPI fallenFleet) {
        dropAsPods(progress.loot(), fallenFleet);
        return progress.flagshipFell();
    }

    private static void dropAsPods(Loot loot, CampaignFleetAPI fallenFleet) {
        LootDelivery.toPods(LootPods.Spot.of(fallenFleet), loot, DropOrigin.ANYWHERE);
    }

    private static SkirmishProgress afterSkirmishFall(SectorAPI sector, ChartRun run, SkirmishProgress progress, CampaignFleetAPI fallenFleet) {
        if (!progress.bothFallen() || !run.markObjectiveComplete()) {
            return progress;
        }
        Loot anomalyLoot = anomalyBossLoot(sector, run);
        AtlasProgress.completed(sector, run, progress.beatenOfficerId());
        updateIntel(sector, run);
        BossVengeance.begin(sector, run, fallenFleet);
        return new SkirmishProgress(true, progress.loot().plus(anomalyLoot).plus(guaranteedBossCharts(run)), true, progress.beatenOfficerId());
    }

    private static Loot completed(SectorAPI sector, ChartRun run, CampaignFleetAPI fallenFleet) {
        if (!run.markObjectiveComplete()) {
            return Loot.NONE;
        }
        Loot officerLoot = OfficerDefeat.bossDefeated(sector, run);
        Loot anomalyLoot = anomalyBossLoot(sector, run);
        AtlasProgress.completed(sector, run);
        updateIntel(sector, run);
        BossVengeance.begin(sector, run, fallenFleet);
        return officerLoot.plus(anomalyLoot).plus(guaranteedBossCharts(run));
    }

    private static Loot guaranteedBossCharts(ChartRun run) {
        return guaranteedBossCharts(run, BOSS_CHARTS_SEED_PREFIX + run.runId());
    }

    private static Loot guaranteedBossCharts(ChartRun run, String seed) {
        try {
            Random random = Seeds.random(seed);
            List<ItemData> charts = ChartDrops.guaranteedCharts(ChartDrops.Source.CHART_BOSS, ChartLootContext.of(run), random);
            return charts.isEmpty() ? Loot.NONE : new Loot(charts, List.of(), Map.of());
        } catch (RuntimeException | LinkageError e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Rolling the guaranteed boss Star Charts for run " + run.runId() + " failed", e);
            return Loot.NONE;
        }
    }

    private static Loot anomalyBossLoot(SectorAPI sector, ChartRun run) {
        Loot anomalyLoot = Loot.NONE;
        try {
            for (LootShaper anomaly : ChartAnomalies.inRun(run, LootShaper.class)) {
                anomalyLoot = anomalyLoot.plus(anomaly.bossDefeatedLoot(sector, run));
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Rolling the anomaly boss drops for run " + run.runId() + " failed", e);
        }
        return anomalyLoot;
    }

    private static void updateIntel(SectorAPI sector, ChartRun run) {
        if (sector.getIntelManager() == null) {
            return;
        }
        for (IntelInfoPlugin intel : sector.getIntelManager().getIntel(ChartObjectiveIntel.class)) {
            if (intel instanceof ChartObjectiveIntel objectiveIntel && objectiveIntel.belongsToRun(run.runId())) {
                try {
                    objectiveIntel.sendUpdateIfPlayerHasIntel(null, false);
                } catch (RuntimeException e) {
                    LOG.debug(ExiledSector.LOG_PREFIX + "Updating the Star Chart objective intel failed", e);
                }
            }
        }
    }
}
