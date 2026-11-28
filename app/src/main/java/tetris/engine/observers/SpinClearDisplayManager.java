package tetris.engine.observers;

import tetris.engine.score.Stats;
import tetris.engine.score.scoreEvent.LockEvent;
import tetris.graphics.gameActive.SpinClearPane;

public class SpinClearDisplayManager implements ScoreObserver {
    private SpinClearPane panel;
    public SpinClearDisplayManager(Stats stats, SpinClearPane panel) {
        this.panel = panel;
        stats.addObserver(this);
        // score UI rarely needs 60Hz; consider 100–500ms
    }
    public void update(LockEvent e) {
        panel.update(e);
    }
}
