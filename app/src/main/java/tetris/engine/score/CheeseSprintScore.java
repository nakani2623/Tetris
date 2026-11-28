package tetris.engine.score;

import tetris.engine.score.scoreEvent.LockEvent;
import tetris.engine.type.LineClearResult;

public class CheeseSprintScore extends SprintScore {
    public CheeseSprintScore(int goalLines) {
        super(goalLines);
    }

    @Override
    public void onLock(LockEvent event) {
        LineClearResult result = event.lineClear();
        goalLines += result.garbageLinesCleared();
    }
}
