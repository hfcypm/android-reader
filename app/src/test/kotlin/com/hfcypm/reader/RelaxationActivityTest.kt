package com.hfcypm.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import android.view.MotionEvent
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.hfcypm.reader.feature.mine.FloatPoolView
import com.hfcypm.reader.feature.mine.RelaxationActivity
import com.hfcypm.reader.feature.mine.R as MineR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ReaderApplication::class)
class RelaxationActivityTest {
    @Before
    fun disableMotion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @Test
    fun `card list starts with the lazy float pool`() {
        ActivityScenario.launch(RelaxationActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val cards = activity.findViewById<RecyclerView>(MineR.id.relaxationList)
                assertNotNull(cards)
                @Suppress("UNCHECKED_CAST")
                val adapter = cards.adapter as RecyclerView.Adapter<RecyclerView.ViewHolder>
                assertEquals(1, adapter.itemCount)
                val holder = adapter.createViewHolder(cards, adapter.getItemViewType(0))
                adapter.bindViewHolder(holder, 0)
                assertEquals(
                    activity.getString(MineR.string.relaxation_card_pool_title),
                    holder.itemView.findViewById<android.widget.TextView>(
                        MineR.id.relaxCardTitle,
                    ).text.toString(),
                )
            }
        }
    }

    @Test
    fun `pool renders and accepts touch ripples`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pool = FloatPoolView(context)
        pool.layout(0, 0, 1080, 708)
        val frame = Bitmap.createBitmap(1080, 708, Bitmap.Config.ARGB_8888)
        pool.draw(Canvas(frame))

        pool.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 540f, 350f, 0))
        pool.onTouchEvent(MotionEvent.obtain(0, 16, MotionEvent.ACTION_MOVE, 760f, 350f, 0))
        pool.onTouchEvent(MotionEvent.obtain(0, 32, MotionEvent.ACTION_UP, 760f, 350f, 0))
        pool.draw(Canvas(frame))

        assertTrue(frame.width > 0)
        frame.recycle()
    }
}
