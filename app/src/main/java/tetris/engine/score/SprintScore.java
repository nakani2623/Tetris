package tetris.engine.score;


public class SprintScore extends ScoreManager {
    protected int goalLines;

    public SprintScore(int goalLines) {
        this.goalLines = goalLines;
    }

    @Override
    public boolean haveAchievedGoal() {
        if (stats.getNumLineClear() >= goalLines) {
            // stopTimer();
            return true;
        }
        return false;
    }
}
