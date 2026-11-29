package tetris.engine.observers;

import tetris.engine.score.scoreEvent.LockEvent;

public interface ScoreObserver {
    void update(LockEvent e);
}
