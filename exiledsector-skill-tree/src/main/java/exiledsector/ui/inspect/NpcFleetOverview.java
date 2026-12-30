package exiledsector.ui.inspect;

import exiledsector.i18n.Style;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record NpcFleetOverview(String doctrineRoleId, Map<String, Integer> shipsByRole, List<String> mainThemes, Integer flagshipLevel,
                        int lowestLevel, int highestLevel, int averageLevel) {

    static final int THEMES_SHOWN = 3;
    static final int LEVEL_MARGIN = 3;
    static final int FULL_ELITE_PERCENT = 100;
    private static final float MIN_DEPLOYMENT_POINTS = 1f;

    record FleetShip(String roleId, int level, float deploymentPoints, Map<String, Integer> themeCounts, boolean flagship) {

        static FleetShip levelOnly(int level, float deploymentPoints) {
            return new FleetShip(null, level, deploymentPoints, Map.of(), false);
        }
    }

    static NpcFleetOverview of(List<FleetShip> ships) {
        if (ships.isEmpty()) {
            return null;
        }
        Map<String, Integer> shipsByRole = shipsByRole(ships);
        String doctrineRoleId = shipsByRole.isEmpty() ? null : shipsByRole.keySet().iterator().next();
        Integer flagshipLevel = null;
        int lowestLevel = Integer.MAX_VALUE;
        int highestLevel = Integer.MIN_VALUE;
        for (FleetShip ship : ships) {
            if (ship.flagship()) {
                flagshipLevel = ship.level();
                if (ship.roleId() != null) {
                    doctrineRoleId = ship.roleId();
                }
            }
            lowestLevel = Math.min(lowestLevel, ship.level());
            highestLevel = Math.max(highestLevel, ship.level());
        }
        return new NpcFleetOverview(doctrineRoleId, shipsByRole, mainThemes(ships), flagshipLevel, lowestLevel, highestLevel,
                averageLevel(ships));
    }

    static Integer averageLevel(List<FleetShip> ships) {
        float weightedLevels = 0f;
        float totalWeight = 0f;
        for (FleetShip ship : ships) {
            float weight = weightOf(ship);
            weightedLevels += ship.level() * weight;
            totalWeight += weight;
        }
        return totalWeight <= 0f ? null : Math.round(weightedLevels / totalWeight);
    }

    static Integer elitePercent(float eliteShare) {
        int percent = Math.min(FULL_ELITE_PERCENT, Math.round(eliteShare * FULL_ELITE_PERCENT));
        return percent <= 0 ? null : percent;
    }

    static Style averageStyle(int enemyAverage, Integer playerAverage) {
        if (playerAverage == null) {
            return Style.HIGHLIGHT;
        }
        if (enemyAverage >= playerAverage + LEVEL_MARGIN) {
            return Style.BAD;
        }
        return enemyAverage <= playerAverage - LEVEL_MARGIN ? Style.GOOD : Style.HIGHLIGHT;
    }

    private static Map<String, Integer> shipsByRole(List<FleetShip> ships) {
        Map<String, Integer> countByRole = new LinkedHashMap<>();
        for (FleetShip ship : ships) {
            if (ship.roleId() != null) {
                countByRole.merge(ship.roleId(), 1, Integer::sum);
            }
        }
        List<String> roleIds = new ArrayList<>(countByRole.keySet());
        roleIds.sort((a, b) -> Integer.compare(countByRole.get(b), countByRole.get(a)));
        Map<String, Integer> sortedByCount = new LinkedHashMap<>();
        roleIds.forEach(roleId -> sortedByCount.put(roleId, countByRole.get(roleId)));
        return sortedByCount;
    }

    /*
     * @sps npc-fleet-overview.main-themes
     * @what Distribute each ship's deployment weight, floored at one point, in proportion to its theme counts. Skip ships with a nonpositive total.
     * @params ships - Fleet entries supplying deployment points and counts by theme.
     * @sideEffects Reads the configured theme order for tie breaking.
     * @returns An immutable list of up to three theme IDs by descending combined weight, with ties ordered by the theme catalogue.
     */
    private static List<String> mainThemes(List<FleetShip> ships) {
        Map<String, Float> weightByTheme = new HashMap<>();
        for (FleetShip ship : ships) {
            int shipThemeTotal = ship.themeCounts().values().stream().mapToInt(Integer::intValue).sum();
            if (shipThemeTotal <= 0) {
                continue;
            }
            float shipWeight = weightOf(ship);
            ship.themeCounts().forEach((theme, count) -> weightByTheme.merge(theme, shipWeight * count / shipThemeTotal, Float::sum));
        }
        return NpcBuildLabel.ranked(weightByTheme, THEMES_SHOWN);
    }

    private static float weightOf(FleetShip ship) {
        return Math.max(MIN_DEPLOYMENT_POINTS, ship.deploymentPoints());
    }
}
