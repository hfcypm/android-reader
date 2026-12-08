package com.hfcypm.reader.feature.bookshelf

import android.graphics.Rect
import android.view.HapticFeedbackConstants
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView

class BookshelfDragCallback(
    private val adapter: BookshelfAdapter,
    private val listener: BookshelfDragListener,
) : ItemTouchHelper.Callback() {

    private val itemRect = Rect()
    private var draggedBookId: String? = null
    private var moved = false
    private var overDelete = false

    override fun isLongPressDragEnabled() = true
    override fun isItemViewSwipeEnabled() = false
    override fun getAnimationDuration(
        recyclerView: RecyclerView,
        animationType: Int,
        animateDx: Float,
        animateDy: Float,
    ) = if (animationType == ItemTouchHelper.ANIMATION_TYPE_DRAG) 220L else 180L

    override fun getMovementFlags(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) =
        makeMovementFlags(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT,
            0,
        )

    override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
        super.onSelectedChanged(viewHolder, actionState)
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
            moved = false
            overDelete = false
            itemRect.setEmpty()
            draggedBookId = adapter.bookAt(viewHolder.bindingAdapterPosition)?.id
            viewHolder.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            viewHolder.itemView.animate().scaleX(1.045f).scaleY(1.045f).setDuration(160).start()
            listener.onDragStarted()
        }
    }

    override fun onMove(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        target: RecyclerView.ViewHolder,
    ): Boolean {
        val changed = adapter.moveItem(viewHolder.bindingAdapterPosition, target.bindingAdapterPosition)
        if (changed) moved = true
        return changed
    }

    override fun onChildDraw(
        c: android.graphics.Canvas,
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        dX: Float,
        dY: Float,
        actionState: Int,
        isCurrentlyActive: Boolean,
    ) {
        super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
        if (actionState != ItemTouchHelper.ACTION_STATE_DRAG) return
        itemRect.set(
            (viewHolder.itemView.left + dX).toInt(),
            (viewHolder.itemView.top + dY).toInt(),
            (viewHolder.itemView.right + dX).toInt(),
            (viewHolder.itemView.bottom + dY).toInt(),
        )
        val active = listener.isOverDelete(itemRect)
        if (active != overDelete) {
            overDelete = active
            listener.onDeleteZoneChanged(active)
        }
        val targetScale = if (active) 0.9f else 1.045f
        viewHolder.itemView.scaleX = targetScale
        viewHolder.itemView.scaleY = targetScale
    }

    override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
        super.clearView(recyclerView, viewHolder)
        viewHolder.itemView.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
        val id = draggedBookId
        val droppedOverDelete = overDelete || listener.isOverDelete(itemRect)
        if (id != null) listener.onDragFinished(moved, id, droppedOverDelete)
        draggedBookId = null
        moved = false
        overDelete = false
    }

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit
}

interface BookshelfDragListener {
    fun onDragStarted()
    fun onDeleteZoneChanged(active: Boolean)
    fun onDragFinished(moved: Boolean, bookId: String?, overDelete: Boolean)
    fun isOverDelete(itemRect: Rect): Boolean
}
