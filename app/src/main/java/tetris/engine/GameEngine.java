package tetris.engine;

import java.util.ArrayList;
import java.util.List;

// import javafx.application.Platform;

import tetris.controller.GameOverListener;
import tetris.engine.observers.Observable;
import tetris.engine.observers.Observer;
import tetris.engine.operator.*;
import tetris.engine.piece.Tetromino;
import tetris.engine.rotator.Rotator;
import tetris.engine.rotator.SuperRotator;
import tetris.engine.score.ScoreManager;
import tetris.engine.score.Stats;
import tetris.engine.score.scoreEvent.LockEvent;
import tetris.engine.spinDetecter.AllMiniDetecter;
import tetris.engine.spinDetecter.SpinDetecter;
import tetris.engine.type.Direction;
import tetris.engine.type.LineClearResult;
import tetris.engine.type.Rotation;
import tetris.engine.type.SpinState;
import tetris.engine.type.TetrominoType;

public class GameEngine implements Observable {
    // low level module references
    private ScoreManager scoreManager;
    private Board board;
    private Rotator rotator;
    private NextQueue nextQueue;
    private GarbageQueue garbageQueue;

    private SpinDetecter spinDetecter; 
    private SpinState spinBeforeLock;
    private Stats stats;

    private AutoMoveScheduler autoMoveScheduler;

    // hold
    private TetrominoType holdTetrominoType;

    private LockPolicy lockPolicy;
    private boolean started;

    private GameOverListener listener;

    // plan to remove
    private List<Observer> observers; // move to low level modules

    /**
     * Constructs game bord with specific dimension
     * @param width
     * @param height
     */
    public GameEngine(Board board) {
        this.board = board;
        // configure game, todo: create and use initEngine(JSON? configFile) instead below
        observers = new ArrayList<>();

        // default components behaviour
        spinDetecter = new AllMiniDetecter();
        rotator = new SuperRotator();
        nextQueue = new NextQueue();
        stats = new Stats();
    }

    public GameEngine(int width, int height) {
        this(new Board(width, height));
    }

    /** Copies board/hold state for simulation, without timers or a shared score manager. */
    public GameEngine(GameEngine source) {
        this(new Board(source.board));
        this.holdTetrominoType = source.holdTetrominoType;
        // Runtime components and mutable scoring state are intentionally not copied.
    }
//  ███████╗████████╗ █████╗ ██████╗ ████████╗
//  ██╔════╝╚══██╔══╝██╔══██╗██╔══██╗╚══██╔══╝
//  ███████╗   ██║   ███████║██████╔╝   ██║
//  ╚════██║   ██║   ██╔══██║██╔══██╗   ██║
//  ███████║   ██║   ██║  ██║██║  ██║   ██║
//  ╚══════╝   ╚═╝   ╚═╝  ╚═╝╚═╝  ╚═╝   ╚═╝
    public void start() {
        started = true;
        spinBeforeLock = SpinState.NOT_SPIN;

        if (autoMoveScheduler != null) 
            autoMoveScheduler.start();
        if (garbageQueue != null)
            garbageQueue.onRoundStart();
        if (scoreManager != null)
            scoreManager.setStats(stats);

        stats.start();
        spawn();
    }

    /** Starts the game with a fresh piece sequence for the given seed. */
    public void start(long seed) {
        nextQueue.reset(seed);
        if (garbageQueue != null) {
            garbageQueue.setSeed(seed);
        }

        start();
    }

    /**
     * Reset the board state into initial
     */
    public void reset() {
        resetLockPolicy();
        if (autoMoveScheduler != null) autoMoveScheduler.reset();
        board.reset();
        nextQueue.reset();
        holdTetrominoType = null;
        notifyObservers();
    }

    private void onGameOver() {
        stop();
        if (listener != null)
            listener.onGameOver();
    }

    public void stop() {
        started = false;
        resetLockPolicy();

        if (autoMoveScheduler != null) {
            autoMoveScheduler.stop();
        }
    }

//  ███╗   ███╗ ██████╗ ██╗   ██╗███████╗
//  ████╗ ████║██╔═══██╗██║   ██║██╔════╝
//  ██╔████╔██║██║   ██║██║   ██║█████╗
//  ██║╚██╔╝██║██║   ██║╚██╗ ██╔╝██╔══╝
//  ██║ ╚═╝ ██║╚██████╔╝ ╚████╔╝ ███████╗
//  ╚═╝     ╚═╝ ╚═════╝   ╚═══╝  ╚══════╝
    public void move(Direction direction){
        Operator op;
        if (direction == Direction.DOWN) {op = new MoveDownOperator();}
        else if (direction == Direction.LEFT) {op = new MoveLeftOperator();}
        else if (direction == Direction.RIGHT) {op = new MoveRightOperator();}
        else {op = null;}
        if (board.tryOperate(op)) 
            // only if current piece moved, check for start/reset of lock timer
            checkLanded();
        autoMoveScheduler.onOperate();
    }

    public void moveDAS(Direction direction) {
        Operator op;
        if (direction == Direction.DOWN) {op = new MoveDownOperator();}
        else if (direction == Direction.LEFT) {op = new MoveLeftOperator();}
        else if (direction == Direction.RIGHT) {op = new MoveRightOperator();}
        else {op = null;}

        Tetromino moving = board.getcurrentTetromino();
        while (board.getcurrentTetromino() == moving) {
            if (! board.tryOperate(op)) {
                break;
            }
            checkLanded();
            if (board.getcurrentTetromino() != moving) break;
            // let "auto move scheduler move piece by DAS/SoftDrop state"
            if (autoMoveScheduler != null) autoMoveScheduler.onOperate();
        }
    }

//  ██╗  ██╗ ██████╗ ██╗     ██████╗
//  ██║  ██║██╔═══██╗██║     ██╔══██╗
//  ███████║██║   ██║██║     ██║  ██║
//  ██╔══██║██║   ██║██║     ██║  ██║
//  ██║  ██║╚██████╔╝███████╗██████╔╝
//  ╚═╝  ╚═╝ ╚═════╝ ╚══════╝╚═════╝
    public void hold() {
        // remove current tetromino
        resetLockPolicy();
        board.getAllTetrominos().remove(board.getcurrentTetromino());

        Tetromino currentTetrominoClone = board.getcurrentTetromino().deepCopy();
        if (holdTetrominoType == null) {
            spawn();
        }

        else {
            if (!board.spawn(holdTetrominoType) || (scoreManager != null && scoreManager.haveAchievedGoal())) {
                onGameOver();
                return;
            }
            if (autoMoveScheduler != null) autoMoveScheduler.onSpawn();
            checkLanded();
        }

        holdTetrominoType = currentTetrominoClone.type;
        // board.updateShadow();
        notifyObservers();
    }

//  ███████╗ ██████╗ ███████╗████████╗    ██████╗ ██████╗  ██████╗ ██████╗
//  ██╔════╝██╔═══██╗██╔════╝╚══██╔══╝    ██╔══██╗██╔══██╗██╔═══██╗██╔══██╗
//  ███████╗██║   ██║█████╗     ██║       ██║  ██║██████╔╝██║   ██║██████╔╝
//  ╚════██║██║   ██║██╔══╝     ██║       ██║  ██║██╔══██╗██║   ██║██╔═══╝
//  ███████║╚██████╔╝██║        ██║       ██████╔╝██║  ██║╚██████╔╝██║
//  ╚══════╝ ╚═════╝ ╚═╝        ╚═╝       ╚═════╝ ╚═╝  ╚═╝ ╚═════╝ ╚═╝
    public void startSoftDrop() {
        if (autoMoveScheduler != null) autoMoveScheduler.startSoftDrop();
    }

    public void endSoftDrop() {
        if (autoMoveScheduler != null) autoMoveScheduler.endSoftDrop();
    }

    public void setSoftDropFactor(double softDropFactor) {
        if (autoMoveScheduler != null) autoMoveScheduler.setSoftDropFactor(softDropFactor);
    }
//  ██████╗  █████╗ ███████╗     ██████╗██╗  ██╗ █████╗ ██████╗  ██████╗ ███████╗
//  ██╔══██╗██╔══██╗██╔════╝    ██╔════╝██║  ██║██╔══██╗██╔══██╗██╔════╝ ██╔════╝
//  ██║  ██║███████║███████╗    ██║     ███████║███████║██████╔╝██║  ███╗█████╗
//  ██║  ██║██╔══██║╚════██║    ██║     ██╔══██║██╔══██║██╔══██╗██║   ██║██╔══╝
//  ██████╔╝██║  ██║███████║    ╚██████╗██║  ██║██║  ██║██║  ██║╚██████╔╝███████╗
//  ╚═════╝ ╚═╝  ╚═╝╚══════╝     ╚═════╝╚═╝  ╚═╝╚═╝  ╚═╝╚═╝  ╚═╝ ╚═════╝ ╚══════╝
    public void chargeDAS(Direction direction) {
        if (autoMoveScheduler != null) autoMoveScheduler.chargeDAS(direction);
    }  
    
    public void unchargeDAS(Direction direction) {
        if (autoMoveScheduler != null) autoMoveScheduler.unchargeDAS(direction);
    }   
    

//  ██████╗  ██████╗ ████████╗ █████╗ ████████╗███████╗
//  ██╔══██╗██╔═══██╗╚══██╔══╝██╔══██╗╚══██╔══╝██╔════╝
//  ██████╔╝██║   ██║   ██║   ███████║   ██║   █████╗
//  ██╔══██╗██║   ██║   ██║   ██╔══██║   ██║   ██╔══╝
//  ██║  ██║╚██████╔╝   ██║   ██║  ██║   ██║   ███████╗
//  ╚═╝  ╚═╝ ╚═════╝    ╚═╝   ╚═╝  ╚═╝   ╚═╝   ╚══════╝
    public void rotate(Rotation rotation) {
        if (!rotator.rotate(rotation, board)) {
            return;
        }
        if (autoMoveScheduler != null) autoMoveScheduler.onOperate();
        // detect spin
        spinBeforeLock = spinDetecter.detectSpin(board);

        // // score manager handle spin event
        // if (scoreManager != null) 
        //     scoreManager.onSpin(currSpinState, board.getcurrentTetromino().type);

        // check lock timer
        checkLanded();
    }  
    
//  ███████╗██████╗  █████╗ ██╗    ██╗███╗   ██╗
//  ██╔════╝██╔══██╗██╔══██╗██║    ██║████╗  ██║
//  ███████╗██████╔╝███████║██║ █╗ ██║██╔██╗ ██║
//  ╚════██║██╔═══╝ ██╔══██║██║███╗██║██║╚██╗██║
//  ███████║██║     ██║  ██║╚███╔███╔╝██║ ╚████║
//  ╚══════╝╚═╝     ╚═╝  ╚═╝ ╚══╝╚══╝ ╚═╝  ╚═══╝
//                        ▼
    void spawn() {
        resetLockPolicy();
        // get tetr type from queue
        TetrominoType currentTetrominoType = nextQueue.remove();

        // try spawn, if gameover, notify controller
        if (!board.spawn(currentTetrominoType) || (scoreManager != null && scoreManager.haveAchievedGoal())) {
            onGameOver();
            return;
        }
        if (autoMoveScheduler != null) autoMoveScheduler.onSpawn();

        checkLanded();
        // board.updateShadow();
    }

//  ██╗      ██████╗  ██████╗██╗  ██╗
//  ██║     ██╔═══██╗██╔════╝██║ ██╔╝
//  ██║     ██║   ██║██║     █████╔╝
//  ██║     ██║   ██║██║     ██╔═██╗
//  ███████╗╚██████╔╝╚██████╗██║  ██╗
//  ╚══════╝ ╚═════╝  ╚═════╝╚═╝  ╚═╝
//          ▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄
    void lock() {
        Tetromino lastTetromino = board.getcurrentTetromino().deepCopy();
        resetLockPolicy();
        board.onLock();

        LineClearResult clearResult = board.clearCompleted();
        LockEvent lockEvent = new LockEvent(clearResult, spinBeforeLock, lastTetromino.type);
        stats.onLock(lockEvent);
        if (scoreManager != null) {
            scoreManager.onLock(lockEvent);
        }
        if (garbageQueue != null) {
            garbageQueue.onLock(clearResult);
        }

        spinBeforeLock = SpinState.NOT_SPIN;

        spawn();
    }
    public void hardDrop() {
        Tetromino dropping = board.getcurrentTetromino();
        moveDAS(Direction.DOWN);
        if (board.getcurrentTetromino() == dropping) lock();
    }
    /**
     * check if currentTetromino is landed, 
     * then if landed, start lockTimer
     * otherwise, end lock Timer.
     * 
     * This function ++resetCount and force lock if resetCount > maxResets, 
     * unnecessary calls to this func consume extra resets.
     */
    void checkLanded() {
        if (lockPolicy != null && board.getcurrentTetromino() != null) {
            lockPolicy.onPositionChanged(board.landed(board.getcurrentTetromino()), this::lock);
        }
    }

    private void resetLockPolicy() {
        if (lockPolicy != null) lockPolicy.reset();
    }

    /** Install on the game thread. The engine owns and closes the component. */
    public void setLockPolicy(LockPolicy policy) {
        if (lockPolicy == policy) return;
        if (lockPolicy != null) lockPolicy.close();
        lockPolicy = policy;
        checkLanded();
    }

    /** Install on the game thread; null disables automatic movement. */
    public void setAutoMoveScheduler(AutoMoveScheduler scheduler) {
        if (autoMoveScheduler == scheduler) return;
        if (autoMoveScheduler != null) autoMoveScheduler.dispose();
        autoMoveScheduler = scheduler;
        if (started && scheduler != null) scheduler.start();
    }

//   ██████╗ ████████╗██╗  ██╗███████╗██████╗ ███████╗
//  ██╔═══██╗╚══██╔══╝██║  ██║██╔════╝██╔══██╗██╔════╝
//  ██║   ██║   ██║   ███████║█████╗  ██████╔╝███████╗
//  ██║   ██║   ██║   ██╔══██║██╔══╝  ██╔══██╗╚════██║
//  ╚██████╔╝   ██║   ██║  ██║███████╗██║  ██║███████║
//   ╚═════╝    ╚═╝   ╚═╝  ╚═╝╚══════╝╚═╝  ╚═╝╚══════╝
    public void dispose() {
        started = false;
        setLockPolicy(null);
        setAutoMoveScheduler(null);
    }

    public ScoreManager getScoreManager() {
        return scoreManager;
    }

    public double getGravity() {
        return autoMoveScheduler == null ? 0 : autoMoveScheduler.getGravity();
     }
    
    public TetrominoType getHoldTetrominoType() {
        return this.holdTetrominoType;
    }

    public void setGravity(double gravity){
        if (autoMoveScheduler != null) autoMoveScheduler.setGravity(gravity);
    }

    public void setARR(double ARR) {
        if (autoMoveScheduler == null) 
            return;
        autoMoveScheduler.setAutoRepeatRate(ARR);
    }

    public void setGameOverListener(GameOverListener listener) {
        this.listener = listener;
    }

    public Stats getStats() {
        return this.stats;
    }

    public void setGarbageQueue(GarbageQueue queue) {
        garbageQueue = queue;
    }
    @Override
    public void addObserver(Observer observer) {
        observers.add(observer);
    }

    @Override
    public void removeObserver(Observer observer) {
        observers.remove(observer);
    }

    @Override
    public void notifyObservers() {
        for (Observer observer : observers) {
            observer.update();
        }
    }

    public void setScoreManager(ScoreManager scoreManager) {
        this.scoreManager = scoreManager;
    }

    public NextQueue getNextQueueManager() {
        return this.nextQueue;
    }

    public Board getBoard() {
        return board;
    }

    public AutoMoveScheduler getAutoMoveScheduler() {
        return autoMoveScheduler;
    }

    public GarbageQueue getGarbageQueue() {
        return garbageQueue;
    }
}
