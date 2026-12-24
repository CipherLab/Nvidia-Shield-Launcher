package dev.mat.shieldlauncher.ui

/** How far the row scrolls to bring a focused tile into view. */
object RowScroll {
    /**
     * [offset] and [size] are the tile's position and width in a row [containerSize] wide, with
     * [edge] of margin each side. Zero when it's already fully visible; otherwise just enough to
     * show it whole (positive scrolls the row left).
     */
    fun distance(offset: Float, size: Float, containerSize: Float, edge: Float): Float {
        val start = edge
        val end = containerSize - edge
        return when {
            offset < start -> offset - start
            offset + size > end -> minOf(offset + size - end, offset - start)
            else -> 0f
        }
    }
}
