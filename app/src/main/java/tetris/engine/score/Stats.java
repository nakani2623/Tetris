package tetris.engine.score;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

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

    public long getElapsedSecond() {
        return TimeUnit.NANOSECONDS.toSeconds(getElapsedNano());
    }

    public double getPPS() {
        return  numPiece / getElapsedSecond();
    }

    public int getNumLineClear() {
        return numLineClear;
    }

    private void reset() {
        numLineClear = 0;
        numPiece = 0;
    }

    public void start() {
        reset();
        startTime = System.nanoTime();
    }

    public void onLock(LockEvent lockEvent) {
        LineClearResult result = lockEvent.lineClear();
        numLineClear += result.totalLinesCleared();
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
