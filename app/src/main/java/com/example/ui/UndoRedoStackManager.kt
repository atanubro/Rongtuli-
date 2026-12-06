package com.example.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Single immutable snapshot entry stored inside [UndoRedoStackManager].
 */
data class HistoryEntry<T>(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val snapshot: T,
    val timestampMs: Long = System.currentTimeMillis(),
    val coalesceKey: String? = null
)

/**
 * Reactive StateFlow payload exposing the current snapshot alongside undo/redo stacks.
 */
data class UndoRedoState<T>(
    val current: HistoryEntry<T>,
    val undoStack: List<HistoryEntry<T>> = emptyList(),
    val redoStack: List<HistoryEntry<T>> = emptyList(),
    val maxCapacity: Int = 40
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoCount: Int get() = undoStack.size
    val redoCount: Int get() = redoStack.size
    val lastUndoLabel: String? get() = if (canUndo) current.label else null
    val nextRedoLabel: String? get() = redoStack.lastOrNull()?.label

    /**
     * Full chronological timeline: past entries -> current -> future redo entries (in forward order).
     */
    val timeline: List<HistoryEntry<T>>
        get() = undoStack + current + redoStack.asReversed()

    val currentIndex: Int get() = undoStack.size
}

/**
 * Reusable StateFlow-backed undo/redo stack manager for tracking and reverting
 * non-destructive image edits (cropping, filters, adjustments, layers, etc.).
 */
class UndoRedoStackManager<T>(
    initialSnapshot: T,
    initialLabel: String = "Original",
    private val maxCapacity: Int = 40,
    private val coalesceWindowMs: Long = 650L
) {
    private val _state = MutableStateFlow(
        UndoRedoState(
            current = HistoryEntry(label = initialLabel, snapshot = initialSnapshot),
            maxCapacity = maxCapacity
        )
    )
    val state: StateFlow<UndoRedoState<T>> = _state.asStateFlow()

    val currentSnapshot: T get() = _state.value.current.snapshot

    /**
     * Resets the entire history timeline to a fresh baseline (e.g., when opening a new image).
     */
    fun reset(initialSnapshot: T, initialLabel: String = "Original") {
        _state.value = UndoRedoState(
            current = HistoryEntry(label = initialLabel, snapshot = initialSnapshot),
            undoStack = emptyList(),
            redoStack = emptyList(),
            maxCapacity = maxCapacity
        )
    }

    /**
     * Records a new snapshot onto the undo stack and clears any pending redo branch.
     *
     * If [coalesceKey] matches the active entry's key within [coalesceWindowMs],
     * continuous drags (such as slider scrubbing) merge into the current step instead
     * of flooding the stack with intermediate frames.
     *
     * @return true if the snapshot changed and state was updated.
     */
    fun record(
        newSnapshot: T,
        label: String,
        coalesceKey: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        var changed = false
        _state.update { st ->
            if (newSnapshot == st.current.snapshot) return@update st
            changed = true

            val shouldCoalesce = coalesceKey != null &&
                st.current.coalesceKey == coalesceKey &&
                st.undoStack.isNotEmpty() &&
                (nowMs - st.current.timestampMs) <= coalesceWindowMs

            if (shouldCoalesce) {
                st.copy(
                    current = st.current.copy(
                        label = label,
                        snapshot = newSnapshot,
                        timestampMs = nowMs
                    ),
                    redoStack = emptyList()
                )
            } else {
                val nextUndo = (st.undoStack + st.current).takeLast(maxCapacity)
                st.copy(
                    current = HistoryEntry(
                        label = label,
                        snapshot = newSnapshot,
                        timestampMs = nowMs,
                        coalesceKey = coalesceKey
                    ),
                    undoStack = nextUndo,
                    redoStack = emptyList()
                )
            }
        }
        return changed
    }

    /**
     * Replaces the current snapshot in-place without creating a new undo step
     * (useful for live scrubbing previews before committing).
     */
    fun replaceCurrent(updatedSnapshot: T) {
        _state.update { st ->
            if (updatedSnapshot == st.current.snapshot) return@update st
            st.copy(current = st.current.copy(snapshot = updatedSnapshot))
        }
    }

    /**
     * Reverts to the previous snapshot and pushes the reverted state onto [UndoRedoState.redoStack].
     *
     * @return the entry that was undone (for toast/snackbar feedback), or null if stack was empty.
     */
    fun undo(): HistoryEntry<T>? {
        var undoneEntry: HistoryEntry<T>? = null
        _state.update { st ->
            val previous = st.undoStack.lastOrNull() ?: return@update st
            undoneEntry = st.current
            st.copy(
                current = previous,
                undoStack = st.undoStack.dropLast(1),
                redoStack = (st.redoStack + st.current).takeLast(maxCapacity)
            )
        }
        return undoneEntry
    }

    /**
     * Re-applies the most recently undone snapshot from [UndoRedoState.redoStack].
     *
     * @return the entry that was re-applied, or null if redo stack was empty.
     */
    fun redo(): HistoryEntry<T>? {
        var redoneEntry: HistoryEntry<T>? = null
        _state.update { st ->
            val next = st.redoStack.lastOrNull() ?: return@update st
            redoneEntry = next
            st.copy(
                current = next,
                undoStack = (st.undoStack + st.current).takeLast(maxCapacity),
                redoStack = st.redoStack.dropLast(1)
            )
        }
        return redoneEntry
    }

    /**
     * Jumps directly to any position in [UndoRedoState.timeline].
     */
    fun jumpToIndex(targetIndex: Int): HistoryEntry<T>? {
        var targetEntry: HistoryEntry<T>? = null
        _state.update { st ->
            val full = st.timeline
            if (targetIndex !in full.indices || targetIndex == st.currentIndex) return@update st
            val chosen = full[targetIndex]
            targetEntry = chosen
            val newUndo = full.subList(0, targetIndex).takeLast(maxCapacity)
            val newRedo = full.subList(targetIndex + 1, full.size).asReversed().takeLast(maxCapacity)
            st.copy(
                current = chosen,
                undoStack = newUndo,
                redoStack = newRedo
            )
        }
        return targetEntry
    }

    /**
     * Clears undo and redo stacks while keeping the current snapshot as the new baseline.
     */
    fun clearHistory(baselineLabel: String = "Current Baseline") {
        _state.update { st ->
            st.copy(
                current = st.current.copy(label = baselineLabel, coalesceKey = null),
                undoStack = emptyList(),
                redoStack = emptyList()
            )
        }
    }
}
