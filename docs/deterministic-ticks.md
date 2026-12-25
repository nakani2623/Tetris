# Deterministic simulation ticks

[#90](https://github.com/nakani2623/Tetris/issues/90) · M0

At **60 Hz**, each tick represents exactly **1/60 second**. Each ruleset fixes one phase order for all ticks. The table below defines the phase order. The same rules apply to single-player, server simulation, client prediction and replay. Given the same initial snapshot, rules and accepted command timeline, every completed tick must produce the same snapshot and ordered outputs.

## Tick boundary

Snapshot 0 is the initialized game. Advancing snapshot T−1 by one tick consumes the commands assigned to T and publishes snapshot T. Only the simulation owner mutates game state. Input collection before the step freezes a batch without applying any gameplay effects. Commands arriving after the cutoff cannot change a running step.

A Match runs each phase for both players in ascending player slot order before starting the next phase. Each session writes only its own state and staged outputs until settlement. A topped-out player skips remaining gameplay phases. Resolve the match after both players finish the tick, with simultaneous top-outs counting as a draw.

| Phase | Operation at tick T |
| --- | --- |
| 1. Press and release | Apply both kinds of transition in ascending per-player sequence order. Execute immediate actions at their position in that sequence. |
| 2. DAS | Update delayed auto-shift charge for the surviving active direction. A release or switch in phase 1 takes precedence over an expiring timer. |
| 3. ARR | Apply any due horizontal repeats using the auto-repeat rate. |
| 4. Gravity | Skip pieces marked for forced lock. Use the held state after input on T. Apply downward steps until exhausted or blocked. Record contact for lock delay. |
| 5. Lock | Resolve forced lock or expired grounded lock delay. Merge at most one piece per player. |
| 6. Line clear | Clear completed rows for that lock and update scoring, combo and back-to-back state. |
| 7. Attack | Compute both attack results from the clear outcomes. Cancel each player's own eligible pending rows first, oldest delivery tick then packet ID, retaining any uncancelled suffix. Stage both remainders before enqueuing either. |
| 8. Garbage | Insert committed packets due at or before T in ascending (delivery tick, packet ID) order, preserving row order. Remove delivered rows from pending state. Check top-out after each insertion. |
| 9. Finalize | Enqueue outgoing packets with delivery no earlier than T+1. Spawn after a lock if the player survived garbage insertion, check spawn failure, resolve the result and publish snapshot T. |

With this order, a clear on T can cancel eligible rows due on T before insertion. Two attacks generated on T cannot cancel each other in phase 7. Packet IDs follow creation order, breaking ties by sender slot. Garbage delay, cancellation eligibility and hole generation belong to the match rules (#108). Any random choice must use restorable simulation state.

## From JavaFX to logical input

A held-key map answers “is this key down?” A rotation pressed and released between two samples leaves the map unchanged. Preserve the transitions as well.

1. On the JavaFX thread, map physical keys to logical GameKey actions. Track physical keys down to suppress OS auto-repeat. For multiple bindings, emit PRESS on the first binding down and RELEASE on the last binding up. On focus loss release all held actions in a fixed order (left, right, clockwise, counterclockwise, 180°, hard drop, soft drop, hold).
2. Under one short lock, assign a monotonically increasing player sequence and append the transition to the open batch. The local runner swaps out that batch and advances the open target tick under the same lock before each step. Release the lock before simulation. During catch-up, each transition belongs to exactly one batch.
3. Record immutable InputCommand(sequence, targetTick, action, phase) values per player (#91). Network play uses the accepted target tick. Replay reads the recorded commands directly. Late commands require an explicit rejection or restore and replay outside the step.
4. In phase 1, PlayerInputState owns an EnumSet of held actions plus the ordered transitions for this tick. Never iterate a map to decide action order. Ignore duplicate sequences, presses of held actions and releases of absent actions. Reject conflicting payloads for a sequence before admission.

A PRESS followed by RELEASE rotates once and ends up released. RELEASE followed by PRESS of a held key retriggers it and ends up held. Sorting all releases ahead of presses would break the first case. Gravity uses the final soft-drop state on T, so a tap entirely within T contributes no extra gravity.

Rotation and hold execute once per accepted press under the engine's movement and hold rules. Hold replacement initializes new piece timers immediately. Hard drop moves to the landing position and marks forced lock. Later transitions still update held state and direction, but suppress further piece actions and repeats until phase 5. A hold replacement can receive gravity on T. A piece spawned during finalization first receives gravity on T+1. RESTART is a lifecycle request handled between steps, starting a fresh timeline with empty input and timers.

## Timer rules

Use signed 64-bit integers for ticks, sequences, deadlines and gravity arithmetic. Validate nonnegative settings and checked arithmetic bounds before play. Freeze the converted settings for the timeline. Convert integer milliseconds to ticks with ceil(ms × 60 / 1000) once. Preserve zero. A delay of D ticks started on T expires on T+D.

**Horizontal movement.** The most recently pressed held direction wins. Each fresh direction press attempts one immediate cell and restarts DAS. Releasing the active direction falls back to the other held direction with fresh DAS and no immediate move. With neither held, clear both deadlines. Inactive releases have no effect on charge.

The first repeat is due when DAS expires, including the press tick for zero DAS. Positive ARR attempts one cell then schedules the next attempt at T+ARR, even on collision. Zero ARR moves to the wall on every charged tick. Direction and charge survive piece changes. A suppressed repeat remains due until the next eligible tick, without a burst of missed repeats.

**Gravity.** Use a common integer denominator Q for configured normal and soft-drop rates in cells per tick. For example, Q = 60 represents 1 cell/second as 1, 1G as 60 and 20G as 1200. Choose Q to represent all rates exactly, including multipliers. Keep Q fixed across rate changes.

```text
total = remainder + rateUnits
steps = total / Q          // integer division
remainder = total % Q
```

Discard blocked whole steps. Keep the fractional remainder until piece replacement, which resets it to zero. Soft drop selects the configured multiplied rate before addition.

**Lock delay.** On first ground contact at T set the deadline to T+L. Recheck contact after each successful movement or rotation, including individual repeat cells. A successful horizontal move or rotation starting grounded consumes one available reset and restarts the deadline if still grounded. Failed actions consume none. Leaving ground clears the deadline and preserves the reset count. On renewed contact use L ticks if budget remains, otherwise lock in phase 5 of that tick. A final spent reset that stays grounded gets its full delay. With no resets left, grounded movement cannot extend a running deadline. Phase 5 locks on hard drop or when grounded with deadline ≤ T. Initialize contact on spawn or hold replacement and reset the piece's reset count. A spawn after phase 5 can first lock on the next tick.

## Runner and restore

The real-time runner measures monotonic elapsed nanoseconds outside GameSession. Accumulate scaled time to avoid rounding 1/60 second to a fixed number of nanoseconds.

```text
credit += elapsedNanos * 60
while credit >= 1_000_000_000 and workBudgetRemaining:
    advanceOneTick()
    credit -= 1_000_000_000
```

Use bounded elapsed chunks to avoid overflow. Carry unpaid credit across callbacks. Rendering can skip frames. Never skip logical ticks or scale movement by callback duration. Pause freezes credit and resume rebases the clock. Tests and replay call the step directly.

Snapshot only at completed boundaries. Alongside board, active piece, hold, scoring, sequence generator and rules version, persist the following state for #91.

- Completed tick, player input sequence/acknowledgement state, held actions and winning direction
- DAS and next repeat deadlines (explicit absent values), gravity remainder and rate selection state
- Grounded flag, optional lock deadline, reset count and top-out status
- Ordered pending garbage with commitment, delivery ticks, IDs, remaining rows and hole data, next packet ID and random generator state

Include immutable timer settings or reference an identical versioned ruleset. Retain future commands in the replay journal. Restore snapshot T and resume with commands for T+1. JavaFX keys, callback timestamps, runner credit and transient phase outputs stay outside snapshots.

## Regression cases

| Setup | Expected result |
| --- | --- |
| Two eligible garbage rows due on T, one row of attack from a hard drop on T | Cancel one row and insert the remaining row before spawning |
| Gravity due and soft drop pressed on T | Multiplied rate on T if still held after input |
| Clockwise press, duplicate press, release on T | One rotation attempt, key up |
| Left pressed on 10 with DAS 5 and ARR 2 | Immediate attempt on 10, repeats on 15 and 17. Release on 15 suppresses both repeats |
| Left then right pressed, right released while left held | Right initially wins, then left starts fresh DAS |
| Grounded move on lock deadline | An available reset postpones lock. With exhausted budget and continued contact the piece locks |
| Both players attack with empty queues | Both packets survive settlement and neither inserts on T |
| Restore mid-DAS with fractional gravity and pending garbage | Replaying the same suffix produces identical snapshots and attacks at every tick, even with different runner wake-ups |

This document defines the contract only. GameSession integration, scheduler migration and networking remain separate tasks.
