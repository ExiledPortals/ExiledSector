package exiledsector.testkit.paper;

import java.util.Arrays;

public final class PaperArmourGrid {

    private static final int PATTERN_REACH = 2;
    private static final double FIRST_SEQUENCE_STEP = (Math.sqrt(5d) - 1d) / 2d;
    private static final double SECOND_SEQUENCE_STEP = Math.sqrt(2d) - 1d;

    private final float[][] cellArmour;
    private final int columns;
    private final int rows;
    private final float maxCellArmour;
    private int hitsTaken;

    public PaperArmourGrid(float armourRating, PaperShip.ArmourShape shape) {
        float cellSize = Math.min(Math.max(PaperRules.MIN_CELL_SIZE, shape.spriteHeight() / PaperRules.CELLS_PER_SPRITE_HEIGHT), PaperRules.MAX_CELL_SIZE);
        columns = cellsAcross(shape.centerX(), cellSize) + cellsAcross(shape.spriteWidth() - shape.centerX(), cellSize);
        rows = cellsAcross(shape.centerY(), cellSize) + cellsAcross(shape.spriteHeight() - shape.centerY(), cellSize);
        maxCellArmour = Math.max(PaperRules.MIN_CELL_ARMOUR, armourRating * PaperRules.CELL_ARMOUR_SHARE);
        cellArmour = new float[columns][rows];
        for (float[] column : cellArmour) {
            Arrays.fill(column, maxCellArmour);
        }
    }

    private static int cellsAcross(float extent, float cellSize) {
        return (int) Math.ceil(Math.max(0f, extent) / cellSize) + PaperRules.GRID_MARGIN_CELLS;
    }

    public int columns() {
        return columns;
    }

    public int rows() {
        return rows;
    }

    public float maxCellArmour() {
        return maxCellArmour;
    }

    public float cell(int column, int row) {
        return inside(column, row) ? cellArmour[column][row] : 0f;
    }

    public int frontRow() {
        return Math.max(0, rows - 1 - PaperRules.GRID_MARGIN_CELLS);
    }

    public int nextHitColumn() {
        hitsTaken++;
        double firstDraw = (hitsTaken * FIRST_SEQUENCE_STEP) % 1d;
        double secondDraw = (hitsTaken * SECOND_SEQUENCE_STEP) % 1d;
        int firstInterior = PaperRules.GRID_MARGIN_CELLS;
        int interiorColumns = Math.max(1, columns - 2 * PaperRules.GRID_MARGIN_CELLS);
        int offset = (int) Math.min(interiorColumns - 1, Math.floor((firstDraw + secondDraw) / 2d * interiorColumns));
        return Math.min(firstInterior + offset, columns - 1);
    }

    public float armourAround(int column, int row) {
        float armour = 0f;
        for (int dx = -PATTERN_REACH; dx <= PATTERN_REACH; dx++) {
            for (int dy = -PATTERN_REACH; dy <= PATTERN_REACH; dy++) {
                if (inPattern(dx, dy)) {
                    armour += cell(column + dx, row + dy) * (outer(dx, dy) ? PaperRules.OUTER_CELL_SHARE : PaperRules.INNER_CELL_SHARE)
                            / PaperRules.INNER_CELL_SHARE;
                }
            }
        }
        return armour;
    }

    public float spread(int column, int row, float damage) {
        float overflow = 0f;
        for (int dx = -PATTERN_REACH; dx <= PATTERN_REACH; dx++) {
            for (int dy = -PATTERN_REACH; dy <= PATTERN_REACH; dy++) {
                if (inPattern(dx, dy)) {
                    overflow += absorb(column + dx, row + dy, damage * (outer(dx, dy) ? PaperRules.OUTER_CELL_SHARE : PaperRules.INNER_CELL_SHARE));
                }
            }
        }
        return overflow;
    }

    public float armourFraction() {
        float total = 0f;
        for (float[] column : cellArmour) {
            for (float armour : column) {
                total += armour;
            }
        }
        return total / (maxCellArmour * columns * rows);
    }

    private float absorb(int column, int row, float share) {
        if (!inside(column, row) || share == 0f) {
            return share;
        }
        float before = cellArmour[column][row];
        cellArmour[column][row] = Math.max(before - share, 0f);
        return Math.max(share - before, 0f);
    }

    private boolean inside(int column, int row) {
        return column >= 0 && column < columns && row >= 0 && row < rows;
    }

    private static boolean inPattern(int dx, int dy) {
        return Math.abs(dx) != PATTERN_REACH || Math.abs(dy) != PATTERN_REACH;
    }

    private static boolean outer(int dx, int dy) {
        return Math.abs(dx) == PATTERN_REACH || Math.abs(dy) == PATTERN_REACH;
    }
}
