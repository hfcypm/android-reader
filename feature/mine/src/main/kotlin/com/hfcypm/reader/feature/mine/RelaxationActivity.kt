package com.hfcypm.reader.feature.mine

import android.os.Bundle
import android.widget.ImageButton
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class RelaxationActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_relaxation)

        val root = findViewById<android.view.View>(R.id.relaxationRoot)
        val header = findViewById<android.view.View>(R.id.relaxationHeader)
        val list = findViewById<RecyclerView>(R.id.relaxationList)
        findViewById<ImageButton>(R.id.relaxationBack).setOnClickListener { finish() }

        list.layoutManager = LinearLayoutManager(this)
        list.adapter = RelaxationCardAdapter(this).apply {
            submitList(
                listOf(
                    RelaxationCard(
                        id = "lazy-float-pool",
                        title = getString(R.string.relaxation_card_pool_title),
                        description = getString(R.string.relaxation_card_pool_description),
                    ),
                ),
            )
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            header.updatePadding(top = bars.top + 8.dp)
            list.updatePadding(bottom = bars.bottom + 28.dp)
            insets
        }
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()
}
