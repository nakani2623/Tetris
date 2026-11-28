package tetris.engine.score;

import tetris.engine.score.scoreEvent.LockEvent;

public class ZenScore extends ScoreManager {
    // score tracking
    private int score;

    public ZenScore(Stats stats) {
        super(stats);
    }

    public ZenScore() {
        super();
    }

    @Override 
    public void onLock(LockEvent lockEvent) {
        // TODO: Calculate score
        // TODO: restore spin display
    }

    public int getScore() {
        return score;
    }

    public boolean haveAchievedGoal() { return false; }
}
