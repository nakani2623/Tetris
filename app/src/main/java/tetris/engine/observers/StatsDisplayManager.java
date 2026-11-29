package tetris.engine.observers;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;
import tetris.engine.score.Stats;
import tetris.graphics.gameActive.ScorePane;

/** Polls statistics for display. Lifecycle methods run on the JavaFX thread. */
public class StatsDisplayManager {
    private final Stats stats;
    private final ScorePane panel;
    private final Timeline refreshTimer;

    public StatsDisplayManager(Stats stats, ScorePane panel) {
        this.stats = stats;
        this.panel = panel;
        refreshTimer = new Timeline(new KeyFrame(Duration.millis(100), event -> refresh()));
        refreshTimer.setCycleCount(Timeline.INDEFINITE);
    }

    public void start() {
        refresh();
        refreshTimer.playFromStart();
    }

    public void stop() {
        refreshTimer.stop();
    }

    public void refresh() {
        double elapsed = stats.getElapsedSecond();
        // Stats currently divides by whole seconds; avoid division by zero at startup.
        double pps = elapsed > 0 ? stats.getPPS() : 0;
        panel.updateTime(elapsed);
        panel.updatePPS(pps);
    }
}
