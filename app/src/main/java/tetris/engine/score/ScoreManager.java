package tetris.engine.score;

import tetris.engine.score.scoreEvent.LockEvent;

public abstract class ScoreManager {
    protected  Stats stats;

    public ScoreManager(Stats stats) {
        this.stats = stats;
    }

    public ScoreManager() {}

    public void onLock(LockEvent lockEvent) {}

    public abstract boolean haveAchievedGoal();

    public void setStats(Stats stats) {
        this.stats = stats;
    }
}
