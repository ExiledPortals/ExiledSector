package exiledsector.charts.officer.turn;

public record Contest(float attackerChancePercent, float roll) {

    public boolean abstractAttackerWins() {
        return roll * 100f < attackerChancePercent;
    }
}
