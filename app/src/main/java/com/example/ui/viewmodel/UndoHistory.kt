package com.example.ui.viewmodel

/**
 * Thread-safe, bounded Undo/Redo history stack with live-gesture snapshot protection.
 */
class UndoRedoStack<T>(
    initialState: T,
    private val maxHistory: Int = 35
) {
    private val lock = Any()
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    @Volatile
    var current: T = initialState
        private set

    val canUndo: Boolean get() = synchronized(lock) { undoStack.isNotEmpty() }
    val canRedo: Boolean get() = synchronized(lock) { redoStack.isNotEmpty() }
    val historyCount: Int get() = synchronized(lock) { undoStack.size }

    fun push(next: T) {
        synchronized(lock) {
            if (next == null || next == current) return
            undoStack.addLast(current)
            if (undoStack.size > maxHistory) {
                undoStack.removeFirst()
            }
            redoStack.clear()
            current = next
        }
    }

    fun undo(): T = synchronized(lock) {
        if (undoStack.isEmpty()) return current
        redoStack.addLast(current)
        current = undoStack.removeLast()
        return current
    }

    fun redo(): T = synchronized(lock) {
        if (redoStack.isEmpty()) return current
        undoStack.addLast(current)
        current = redoStack.removeLast()
        return current
    }

    fun reset(state: T) {
        synchronized(lock) {
            undoStack.clear()
            redoStack.clear()
            current = state
        }
    }
}

/**
 * Crash-safe Snapshot Manager for interactive Canvas editors (Banner Maker, Photo, Text).
 * Isolates rapid live touch/drag mutations from committed history snapshots so neither null
 * layer references nor mid-gesture state rewrites can corrupt Undo/Redo.
 */
class CanvasSnapshotManager<T>(
    initialState: T,
    maxHistory: Int = 40
) {
    private val lock = Any()
    private val history = UndoRedoStack(initialState, maxHistory)

    @Volatile
    var liveState: T = initialState
        private set

    @Volatile
    private var preGestureSnapshot: T? = null

    val canUndo: Boolean get() = history.canUndo
    val canRedo: Boolean get() = history.canRedo

    fun beginGesture() {
        synchronized(lock) {
            if (preGestureSnapshot == null) {
                preGestureSnapshot = liveState
            }
        }
    }

    fun updateLive(transform: (T) -> T): T {
        synchronized(lock) {
            if (preGestureSnapshot == null) {
                preGestureSnapshot = liveState
            }
            val next = transform(liveState)
            liveState = next
            return next
        }
    }

    fun commitGestureSnapshot(): T {
        synchronized(lock) {
            val base = preGestureSnapshot
            preGestureSnapshot = null
            if (base != null && base != liveState) {
                // Ensure history.current holds the pre-gesture snapshot before pushing liveState
                history.push(liveState)
            } else if (history.current != liveState) {
                history.push(liveState)
            }
            return liveState
        }
    }

    fun cancelGesture(): T {
        synchronized(lock) {
            val base = preGestureSnapshot
            preGestureSnapshot = null
            if (base != null) {
                liveState = base
            }
            return liveState
        }
    }

    fun pushImmediate(transform: (T) -> T): T {
        synchronized(lock) {
            preGestureSnapshot = null
            val next = transform(liveState)
            history.push(next)
            liveState = next
            return next
        }
    }

    fun undo(): T {
        synchronized(lock) {
            preGestureSnapshot = null
            val prev = history.undo()
            liveState = prev
            return prev
        }
    }

    fun redo(): T {
        synchronized(lock) {
            preGestureSnapshot = null
            val next = history.redo()
            liveState = next
            return next
        }
    }

    fun reset(state: T) {
        synchronized(lock) {
            preGestureSnapshot = null
            history.reset(state)
            liveState = state
        }
    }
}
