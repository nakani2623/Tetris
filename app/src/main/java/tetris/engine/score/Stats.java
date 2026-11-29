package tetris.engine.score;

import java.util.ArrayList;
import java.util.List;

import tetris.engine.observers.ScoreObserver;
import tetris.engine.score.scoreEvent.LockEvent;
import tetris.engine.type.LineClearResult;

public class Stats {
    private int numLineClear;
    private int numGarbageClear;
    private int numPiece;
    private long startTime;
    List<ScoreObserver> observers = new ArrayList<>();


    public Stats() {
    }

    private long getElapsedNano() {
        return System.nanoTime() - startTime;
    }

    public double getElapsedSecond() {
        return getElapsedNano() / 1_000_000_000.0;
    }

    public double getPPS() {
        double elapsedSecond = getElapsedSecond();
        if (elapsedSecond == 0) {
            return 0;
        }
        return  numPiece / elapsedSecond;
    }

    public int getNumLineClear() {
        return numLineClear;
    }

    public int getNumGarbageClear() {
        return numGarbageClear;
    }

    private void reset() {
        numLineClear = 0;
        numGarbageClear = 0;
        numPiece = 0;
    }

    public void start() {
        reset();
        startTime = System.nanoTime();
    }

    public void onLock(LockEvent lockEvent) {
        LineClearResult result = lockEvent.lineClear();
        numLineClear += result.totalLinesCleared();
        numGarbageClear += result.garbageLinesCleared();
        numPiece++;

        notifyObservers(lockEvent);
        System.out.println("Stats nofified" + observers.size() + " observers");
    }

    public void addObserver(ScoreObserver observer) {
        observers.add(observer);
    }

    public void removeObserver(ScoreObserver observer) {
        observers.remove(observer);
    }

    public void notifyObservers(LockEvent e) {
        for (ScoreObserver observer : observers) {
            observer.update(e);
        }
    }
}
