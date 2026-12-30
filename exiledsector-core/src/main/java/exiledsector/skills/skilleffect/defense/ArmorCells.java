package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.DeploymentRepairTally;

public final class ArmorCells {

    private ArmorCells() {
    }

    @FunctionalInterface
    public interface CellUpdate {
        float next(float currentArmor);
    }

    @FunctionalInterface
    public interface CellFilter {
        boolean includes(int x, int y);
    }

    private static final CellFilter EVERY_CELL = (x, y) -> true;

    public static void update(ArmorGridAPI grid, CellUpdate cellUpdate) {
        float[][] cells = grid.getGrid();
        for (int x = 0; x < cells.length; x++) {
            for (int y = 0; y < cells[x].length; y++) {
                grid.setArmorValue(x, y, cellUpdate.next(grid.getArmorValue(x, y)));
            }
        }
    }

    public static void scale(ArmorGridAPI grid, float factor) {
        if (grid != null && factor != 1f) {
            update(grid, current -> current * factor);
        }
    }

    public static int[] mostDamaged(ArmorGridAPI grid) {
        float[][] cells = grid.getGrid();
        int[] worst = {0, 0};
        float lowest = Float.MAX_VALUE;
        for (int x = 0; x < cells.length; x++) {
            for (int y = 0; y < cells[x].length; y++) {
                float armor = grid.getArmorValue(x, y);
                if (armor < lowest) {
                    lowest = armor;
                    worst[0] = x;
                    worst[1] = y;
                }
            }
        }
        return worst;
    }

    public static float total(ArmorGridAPI grid) {
        float[][] cells = grid.getGrid();
        int cellCount = 0;
        for (float[] column : cells) {
            cellCount += column.length;
        }
        return grid.getMaxArmorInCell() * cellCount;
    }

    /*
     * @sps armor-cells.repair-within-cap
     * @what Spread a limited deployment repair budget proportionally across damaged armor cells.
     * @params ship - Ship whose armor grid should be repaired.
     * @params repairTally - Armor already restored during this deployment, updated with the actual repair.
     * @params perCellPercent - Maximum repair per cell as a percentage of full cell armor.
     * @params deploymentCapPercent - Cumulative repair limit as a percentage of the full grid capacity.
     * @returns Armor points restored, or zero without a grid, a positive allowance or repairable damage.
     * @sideEffects Increases damaged cells, records positive repairs and synchronizes the ship with its grid.
     * @invariants Repair never raises a cell past its normal maximum or lowers existing armor.
     */
    public static float repairWithinCap(ShipAPI ship, DeploymentRepairTally repairTally, float perCellPercent, float deploymentCapPercent) {
        ArmorGridAPI grid = ship.getArmorGrid();
        if (grid == null || perCellPercent <= 0f) {
            return 0f;
        }
        float budget = repairTally.remainingBelow(total(grid) * deploymentCapPercent / 100f);
        float restored = restore(grid, grid.getMaxArmorInCell() * perCellPercent / 100f, budget);
        if (restored > 0f) {
            repairTally.record(restored);
            ship.syncWithArmorGridState();
        }
        return restored;
    }

    public static float restore(ArmorGridAPI grid, float perCell) {
        return restore(grid, perCell, Float.MAX_VALUE);
    }

    public static float restore(ArmorGridAPI grid, float perCell, float budget) {
        return restore(grid, perCell, budget, EVERY_CELL);
    }

    public static float restore(ArmorGridAPI grid, float perCell, float budget, CellFilter repairable) {
        if (!(perCell > 0f) || !(budget > 0f)) {
            return 0f;
        }
        float maxArmorInCell = grid.getMaxArmorInCell();
        float wanted = 0f;
        float[][] cells = grid.getGrid();
        for (int x = 0; x < cells.length; x++) {
            for (int y = 0; y < cells[x].length; y++) {
                wanted += cellRepair(grid, x, y, maxArmorInCell, perCell, repairable);
            }
        }
        if (!(wanted > 0f)) {
            return 0f;
        }
        float share = Math.min(1f, budget / wanted);
        for (int x = 0; x < cells.length; x++) {
            for (int y = 0; y < cells[x].length; y++) {
                float repair = cellRepair(grid, x, y, maxArmorInCell, perCell, repairable);
                if (repair > 0f) {
                    grid.setArmorValue(x, y, grid.getArmorValue(x, y) + repair * share);
                }
            }
        }
        return wanted * share;
    }

    private static float cellRepair(ArmorGridAPI grid, int x, int y, float maxArmorInCell, float perCell, CellFilter repairable) {
        if (!repairable.includes(x, y)) {
            return 0f;
        }
        return Math.max(0f, Math.min(perCell, maxArmorInCell - grid.getArmorValue(x, y)));
    }

    public static float missing(ArmorGridAPI grid) {
        if (grid == null) {
            return 0f;
        }
        float maxArmorInCell = grid.getMaxArmorInCell();
        float missing = 0f;
        float[][] cells = grid.getGrid();
        for (int x = 0; x < cells.length; x++) {
            for (int y = 0; y < cells[x].length; y++) {
                missing += Math.max(0f, maxArmorInCell - grid.getArmorValue(x, y));
            }
        }
        return missing;
    }
}
