package tetris.engine.score;

public class CheeseSprintScore extends SprintScore {
    public CheeseSprintScore(int goalLines) {
        super(goalLines);
    }

    @Override
    public boolean haveAchievedGoal() {
        if (stats.getNumGarbageClear() >= goalLines) {
            return true;
        }
        return false;
    }
}
