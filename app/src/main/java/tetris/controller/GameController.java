package tetris.controller;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import tetris.ReplayRecorder;
import tetris.controller.dispatch.MainThreadDispatcher;
import tetris.engine.GameEngine;
import tetris.engine.observers.StatsDisplayManager;
import tetris.engine.type.Direction;
import tetris.engine.type.GameState;
import tetris.engine.type.Rotation;
import tetris.engine.type.Input.GameKey;
import tetris.graphics.GameWindow;

/**
 * Handles user inputs, timing
 * GameController
 */
public class GameController implements GameOverListener {
    private GameEngine engine;
    private GameWindow window;
    private MainThreadDispatcher dispatcher;
    private final StatsDisplayManager statsDisplayManager;

    private ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private Map<GameKey, ScheduledFuture<?>> scheduledDASMoves = new HashMap<GameKey, ScheduledFuture<?>>();
    private List<GameKey> DASChargedKeys = new LinkedList<GameKey>();
    private double DAS = 5;
    private long roundGeneration;

    private GameState gameState;
    private ReplayRecorder recorder;
    private boolean replaying;

    public GameController(GameEngine engine, GameWindow window, MainThreadDispatcher dispatcher) {
        this.engine = engine;
        this.window = window;
        this.dispatcher = dispatcher;
        this.statsDisplayManager = new StatsDisplayManager(engine.getStats(), window.getScorePane());
    }

    public void start() {
        replaying = false;
        long seed = ThreadLocalRandom.current().nextLong();
        if (recorder != null)
            recorder.start(seed);

        startRound(seed);
    }

    private void startRound(long seed) {
        gameState = GameState.active;
        engine.start(seed);
        window.showGame();
        if (gameState == GameState.active)
            statsDisplayManager.start();
    }

    public void restart() {
        reset();
        start();
    }

    public long startReplay(long seed) {
        reset();
        replaying = true;
        long startedAtNanos = System.nanoTime();
        startRound(seed);
        return startedAtNanos;
    }

    public void finishReplay() {
        replaying = false;
        gameState = GameState.ended;
        clearDAS();
        engine.stop();
        statsDisplayManager.stop();
        statsDisplayManager.refresh();
        window.onReplayFinished();
    }
    
    public void showMenu() {
        reset();
        replaying = false;
        gameState = GameState.inMenu;
        window.showMenu();
    }

    private void reset() {
        statsDisplayManager.stop();
        if (recorder != null)
            recorder.stop();
        clearDAS();
        engine.reset();
        window.onStart();
    }

    private void clearDAS() {
        roundGeneration++;
        scheduledDASMoves.values().forEach(task -> task.cancel(false));
        scheduledDASMoves.clear();
        DASChargedKeys.clear();
    }

    private void startCharging(GameKey key, Direction direction) {
        if (gameState != GameState.active)
            return;
        long generation = roundGeneration;
        long delayNanos = (long) (DAS * TimeUnit.SECONDS.toNanos(1) / 60.0);
        ScheduledFuture<?> chargeDAS = scheduler.schedule(() -> {
            dispatcher.dispatch(() -> {
                if (generation != roundGeneration)
                    return;
                scheduledDASMoves.remove(key);
                DASChargedKeys.add(key);
                engine.chargeDAS(direction);
            });
        }, delayNanos, TimeUnit.NANOSECONDS);

        scheduledDASMoves.put(key, chargeDAS);
    }
    private void endCharging(GameKey key, Direction direction) {
        if (scheduledDASMoves.containsKey(key)) {
            this.scheduledDASMoves.get(key).cancel(false);
        }

        if (DASChargedKeys.contains(key)) {
            engine.unchargeDAS(direction);
            DASChargedKeys.remove(key);
        }
        
    }

    public void recordKeyEvent() {

    }


    public void handleKeyPressed(GameKey key) {
        if (key == null || gameState != GameState.active)
            return;

        if (gameState == GameState.ended) {
            if (key == GameKey.RESTART) {
                restart();
            }
            return;
        }

        switch (key) {    
            case MOVE_LEFT -> {
                engine.move(Direction.LEFT);
                startCharging(key, Direction.LEFT);
            }
            case MOVE_RIGHT -> {
                engine.move(Direction.RIGHT);
                startCharging(key, Direction.RIGHT);
            }

            case HARDDROP -> engine.hardDrop();
            case SOFTDROP -> engine.startSoftDrop();
            case HOLD -> engine.hold();
            case ROTATE_CCW -> engine.rotate(Rotation.COUNTER_CLOCKWISE);
            case ROTATE_CW -> engine.rotate(Rotation.CLOCKWISE);
            case ROTATE_180 -> engine.rotate(Rotation.R_180);         
            case RESTART -> System.out.println("Can't handle this input: NOT IMPLEMENTED");
        }

    }

    public void handleKeyReleased(GameKey key) {
        if (key == null || gameState != GameState.active)
            return;

        switch (key) {
            case SOFTDROP -> engine.endSoftDrop();
            case MOVE_LEFT -> endCharging(key, Direction.LEFT);
            case MOVE_RIGHT -> endCharging(key, Direction.RIGHT);
            default -> {}
        }
    }
    
    public void dispose() {
        statsDisplayManager.stop();
        clearDAS();
        scheduler.shutdown();
        engine.dispose();
    }

    @Override 
    public void onGameOver() {
        statsDisplayManager.stop();
        statsDisplayManager.refresh();
        gameState = GameState.ended;
        clearDAS();

        if (recorder != null) {
            recorder.stop();
        }
        if (!replaying) {
            window.onGameOver();
        }
    }

    public GameState getGameState() {
        return gameState;
    }

    public void setReplyRecorder(ReplayRecorder recorder) {
        this.recorder = recorder;
    }
}
