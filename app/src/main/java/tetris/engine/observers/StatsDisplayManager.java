package tetris.engine.observers;

import javafx.application.Platform;
import tetris.engine.score.Stats;
import tetris.engine.score.scoreEvent.LockEvent;
import tetris.graphics.gameActive.ScorePane;

public class StatsDisplayManager implements ScoreObserver {
    private final Stats stats;
    private final ScorePane panel;

    public StatsDisplayManager(Stats stats, ScorePane panel) {
        this.stats = stats;
        this.panel = panel;
        stats.addObserver(this);
    }

    @Override
    public void update(LockEvent event) {
        double elapsed = stats.getElapsedSecond();
        double pps = stats.getPPS();
        Platform.runLater(() -> {
            panel.updateTime(elapsed);
            panel.updatePPS(pps);
        });
    }
}
