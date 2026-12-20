package com.recallingmemories.domain.usecase

/**
 * 通用有界撤销/重做历史。
 * - [commit] 记录一次状态变化，连续同 [coalesceKey] 且在 [coalesceWindowMs] 内的变化合并为一步撤销（如连续打字）；
 * - 新的变化会清空重做栈；[undo]/[redo] 返回目标状态，无可用步骤时返回 null；
 * - 栈深度受 [maxSteps] 限制，避免长文本编辑占用过多内存。
 */
class EditHistory<T>(
    private val maxSteps: Int = 30,
    private val coalesceWindowMs: Long = 800L
) {
    private val limit = maxSteps.coerceAtLeast(1)
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()
    private var current: T? = null
    private var lastCoalesceKey: String? = null
    private var lastCommitAt: Long = Long.MIN_VALUE

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoDepth: Int get() = undoStack.size
    val redoDepth: Int get() = redoStack.size

    fun current(): T? = current

    fun reset(initial: T) {
        undoStack.clear()
        redoStack.clear()
        current = initial
        lastCoalesceKey = null
        lastCommitAt = Long.MIN_VALUE
    }

    /** 提交新状态；返回是否真的发生变化。 */
    fun commit(
        next: T,
        coalesceKey: String? = null,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        val previous = current
        if (previous == null) {
            current = next
            lastCoalesceKey = coalesceKey
            lastCommitAt = now
            return true
        }
        if (previous == next) return false

        val withinWindow = lastCommitAt != Long.MIN_VALUE &&
            now - lastCommitAt in 0..coalesceWindowMs
        val shouldCoalesce = coalesceKey != null &&
            coalesceKey == lastCoalesceKey &&
            withinWindow
        if (!shouldCoalesce) {
            undoStack.addLast(previous)
            while (undoStack.size > limit) undoStack.removeFirst()
            redoStack.clear()
        }
        current = next
        lastCoalesceKey = coalesceKey
        lastCommitAt = now
        return true
    }

    fun undo(): T? {
        val previous = undoStack.removeLastOrNull() ?: return null
        current?.let { redoStack.addLast(it) }
        current = previous
        lastCoalesceKey = null
        lastCommitAt = Long.MIN_VALUE
        return previous
    }

    fun redo(): T? {
        val next = redoStack.removeLastOrNull() ?: return null
        current?.let { undoStack.addLast(it) }
        current = next
        lastCoalesceKey = null
        lastCommitAt = Long.MIN_VALUE
        return next
    }
}