package com.hfcypm.reader.feature.bookshelf

import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.designsystem.theme.ReaderTheme
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.ui.ext.launchAndRepeatOnStarted
import com.hfcypm.reader.core.ui.ext.showEmptyState
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class BookshelfFragment : Fragment(R.layout.fragment_bookshelf), BookshelfDragListener {
    private val viewModel: BookshelfViewModel by viewModels()
    private lateinit var adapter: BookshelfAdapter
    private lateinit var views: BookshelfViews
    private var latestState = BookshelfUiState()
    private var editing = false
    private var dragging = false
    private var deleteZoneActive = false
    private var removeDialog: BottomSheetDialog? = null

    var onBookSelected: ((String) -> Unit)? = null
    var onExploreHome: (() -> Unit)? = null

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = setEditing(false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        views = BookshelfViews(view)
        adapter = BookshelfAdapter(::openBook, ::confirmDelete)
        views.grid.layoutManager = GridLayoutManager(requireContext(), BOOKSHELF_COLUMNS)
        adapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        views.grid.adapter = adapter
        views.grid.addItemDecoration(GridSpacingItemDecoration(BOOKSHELF_COLUMNS, 12.dp))
        views.grid.itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator().apply {
            moveDuration = 220
            addDuration = 220
            removeDuration = 180
            supportsChangeAnimations = false
        }
        val touchHelper = ItemTouchHelper(BookshelfDragCallback(adapter, this))
        touchHelper.attachToRecyclerView(views.grid)
        // The phone shell draws its floating navigation over the fragment. On tablets the
        // rail is beside the content and the host already applies the system bottom inset.
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val systemBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()).bottom
            val clearance = bookshelfBottomClearance(
                resources.getDimensionPixelSize(R.dimen.bookshelf_bottom_clearance),
                systemBottom,
                resources.getBoolean(R.bool.bookshelf_add_system_bottom_inset),
            )
            listOf(views.deleteZone, views.snackbarAnchor).forEach { target ->
                target.updateLayoutParams<android.widget.FrameLayout.LayoutParams> { bottomMargin = clearance }
            }
            views.grid.updatePadding(bottom = maxOf(124.dp, clearance + 90.dp))
            insets
        }
        ViewCompat.requestApplyInsets(view)
        if (editing) {
            adapter.setEditing(true)
            views.edit.setText(DesignR.string.bookshelf_done)
            views.hint.setText(DesignR.string.bookshelf_edit_hint)
        }
        views.edit.setOnClickListener { setEditing(!editing) }
        views.emptyAction.setOnClickListener { onExploreHome?.invoke() }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backCallback)

        launchAndRepeatOnStarted {
            viewModel.uiState.collect { state ->
                latestState = state
                if (!dragging) render(state)
            }
        }
    }

    override fun onDestroyView() {
        views.deleteZone.animate().cancel()
        views.deleteIcon.animate().cancel()
        removeDialog?.dismiss()
        removeDialog = null
        onBookSelected = null
        onExploreHome = null
        super.onDestroyView()
    }

    override fun onDragStarted() {
        dragging = true
        if (editing) setEditing(false)
        deleteZoneActive = false
        views.deleteZone.setBackgroundResource(DesignR.drawable.bg_bookshelf_delete_zone)
        views.deleteText.setText(DesignR.string.bookshelf_drop_to_delete)
        views.deleteSubtitle.setText(DesignR.string.bookshelf_delete_subtitle)
        val danger = requireContext().getColor(DesignR.color.bookshelf_delete_danger)
        views.deleteText.setTextColor(danger)
        views.deleteSubtitle.setTextColor(ReaderTheme.resolveAttrColor(requireContext(), com.google.android.material.R.attr.colorOnSurfaceVariant))
        views.deleteIcon.setColorFilter(danger)
        views.deleteIcon.setBackgroundResource(DesignR.drawable.bg_bookshelf_delete_icon)
        views.deleteIcon.animate().cancel()
        views.deleteIcon.scaleX = 1f
        views.deleteIcon.scaleY = 1f
        views.deleteZone.animate().cancel()
        views.deleteZone.isVisible = true
        views.deleteZone.alpha = 0f
        views.deleteZone.translationY = 0f
        views.deleteZone.scaleX = 0.97f
        views.deleteZone.scaleY = 0.97f
        views.deleteZone.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
    }

    override fun onDeleteZoneChanged(active: Boolean) {
        if (deleteZoneActive == active) return
        deleteZoneActive = active
        views.deleteZone.setBackgroundResource(
            if (active) DesignR.drawable.bg_bookshelf_delete_zone_active
            else DesignR.drawable.bg_bookshelf_delete_zone,
        )
        views.deleteText.setText(
            if (active) DesignR.string.bookshelf_release_to_delete
            else DesignR.string.bookshelf_drop_to_delete,
        )
        val color = if (active) Color.WHITE else requireContext().getColor(DesignR.color.bookshelf_delete_danger)
        views.deleteText.setTextColor(color)
        views.deleteSubtitle.setTextColor(
            if (active) Color.rgb(245, 224, 218)
            else ReaderTheme.resolveAttrColor(requireContext(), com.google.android.material.R.attr.colorOnSurfaceVariant),
        )
        views.deleteIcon.setColorFilter(color)
        views.deleteIcon.setBackgroundResource(
            if (active) DesignR.drawable.bg_bookshelf_delete_icon_active else DesignR.drawable.bg_bookshelf_delete_icon,
        )
        views.deleteIcon.animate().scaleX(if (active) 1.2f else 1f)
            .scaleY(if (active) 1.2f else 1f).setDuration(150).start()
    }

    override fun onDragFinished(moved: Boolean, bookId: String?, overDelete: Boolean) {
        dragging = false
        views.deleteZone.animate().cancel()
        views.deleteZone.animate().alpha(0f).scaleX(0.97f).scaleY(0.97f).setDuration(150)
            .withEndAction {
                views.deleteZone.isVisible = false
                views.deleteZone.scaleX = 1f
                views.deleteZone.scaleY = 1f
            }.start()
        if (moved) viewModel.persistOrder(adapter.currentIds())
        when {
            overDelete && bookId != null -> {
                adapter.bookById(bookId)?.let(::confirmDelete)
            }
            !moved -> {
                setEditing(true)
                render(latestState)
            }
        }
    }

    override fun isOverDelete(itemRect: Rect): Boolean {
        if (!views.deleteZone.isVisible) return false
        val zoneLocation = IntArray(2)
        val gridLocation = IntArray(2)
        views.deleteZone.getLocationInWindow(zoneLocation)
        views.grid.getLocationInWindow(gridLocation)
        val zone = Rect(
            zoneLocation[0] - gridLocation[0],
            zoneLocation[1] - gridLocation[1],
            zoneLocation[0] - gridLocation[0] + views.deleteZone.width,
            zoneLocation[1] - gridLocation[1] + views.deleteZone.height,
        )
        // Require the book's center inside the target, not just a grazing overlap.
        return isBookOverDeleteZone(itemRect, zone)
    }

    private fun render(state: BookshelfUiState) {
        adapter.submitList(state.books)
        if (state.books.isEmpty() && editing) setEditing(false)
        val reading = state.books.count { it.progress in 1..99 }
        val finished = state.books.count { it.isFinished }
        views.subtitle.text = getString(DesignR.string.bookshelf_summary, state.books.size, reading, finished)
        views.loading.isVisible = state.isLoading
        views.empty.showEmptyState(state.books.isEmpty() && !state.isLoading)
        views.grid.isVisible = state.books.isNotEmpty()
        views.edit.isVisible = state.books.isNotEmpty()
        views.hint.isVisible = editing && state.books.isNotEmpty()
    }

    private fun setEditing(value: Boolean) {
        if (editing == value) return
        editing = value
        backCallback.isEnabled = value
        adapter.setEditing(value)
        views.hint.isVisible = value && latestState.books.isNotEmpty()
        views.edit.setText(if (value) DesignR.string.bookshelf_done else DesignR.string.bookshelf_edit)
        views.hint.setText(
            if (value) DesignR.string.bookshelf_edit_hint else DesignR.string.bookshelf_hint,
        )
    }

    private fun openBook(book: Book) {
        onBookSelected?.invoke(book.id)
    }

    private fun confirmDelete(book: Book) {
        if (removeDialog?.isShowing == true) return
        val dialog = RemoveBookSheet.create(requireContext(), book.title) {
            viewModel.remove(book)
            Snackbar.make(views.root, DesignR.string.bookshelf_removed, Snackbar.LENGTH_LONG)
                .setAnchorView(views.snackbarAnchor)
                .setAction(DesignR.string.bookshelf_undo) { viewModel.restore(book) }
                .show()
        }
        removeDialog = dialog
        dialog.setOnDismissListener { if (removeDialog === dialog) removeDialog = null }
        dialog.show()
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()

    private class BookshelfViews(root: View) {
        val root: View = root
        val subtitle: TextView = root.findViewById(R.id.bookshelfSubtitle)
        val edit: TextView = root.findViewById(R.id.bookshelfEdit)
        val hint: TextView = root.findViewById(R.id.bookshelfHint)
        val grid: RecyclerView = root.findViewById(R.id.bookshelfGrid)
        val loading: View = root.findViewById(R.id.bookshelfLoading)
        val empty: View = root.findViewById(R.id.bookshelfEmpty)
        val emptyAction: View = root.findViewById(R.id.bookshelfEmptyAction)
        val snackbarAnchor: View = root.findViewById(R.id.bookshelfSnackbarAnchor)
        val deleteZone: LinearLayout = root.findViewById(R.id.bookshelfDeleteZone)
        val deleteIcon: ImageView = root.findViewById(R.id.bookshelfDeleteIcon)
        val deleteText: TextView = root.findViewById(R.id.bookshelfDeleteText)
        val deleteSubtitle: TextView = root.findViewById(R.id.bookshelfDeleteSubtitle)
    }
}

private class GridSpacingItemDecoration(
    private val spanCount: Int,
    private val spacing: Int,
) : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val position = parent.getChildAdapterPosition(view)
        val column = position % spanCount
        outRect.left = spacing * column / spanCount
        outRect.right = spacing * (spanCount - 1 - column) / spanCount
        if (position >= spanCount) outRect.top = spacing
    }
}
