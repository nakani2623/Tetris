package tetris.engine.score.scoreEvent;

import tetris.engine.type.LineClearResult;
import tetris.engine.type.SpinState;
import tetris.engine.type.TetrominoType;

public record LockEvent(LineClearResult lineClear, SpinState spinState, TetrominoType tetrominoType) {}
