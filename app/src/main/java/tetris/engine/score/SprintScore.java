package tetris.engine.score;

import tetris.engine.score.scoreEvent.LockEvent;
import tetris.engine.type.LineClearResult;


public class SprintScore extends ScoreManager {
    protected int goalLines;

    public SprintScore(int goalLines) {
        this.goalLines = goalLines;
    }

    public void onLock(LockEvent event) {
        LineClearResult result = event.lineClear();
        goalLines += result.garbageLinesCleared();
    }

    public boolean haveAchievedGoal() {
        if (stats.getNumLineClear() >= goalLines) {
            // stopTimer();
            return true;
        }
        return false;
    }
}
