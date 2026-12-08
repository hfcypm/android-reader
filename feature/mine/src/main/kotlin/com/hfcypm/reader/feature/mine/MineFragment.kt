package com.hfcypm.reader.feature.mine

import android.os.Bundle
import android.graphics.drawable.GradientDrawable
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.ViewGroup
import com.hfcypm.reader.core.designsystem.theme.ReaderTheme
import com.hfcypm.reader.core.designsystem.view.SegmentedTabsView
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance
import com.hfcypm.reader.core.designsystem.theme.ReaderSkin
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.snackbar.Snackbar
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.ThemeMode
import com.hfcypm.reader.core.ui.ext.launchAndRepeatOnStarted
import com.hfcypm.reader.core.ui.navigation.LanguageChangeHost
import com.hfcypm.reader.core.ui.navigation.SkinChangeHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MineFragment : Fragment(R.layout.fragment_mine) {
    private val viewModel: MineViewModel by viewModels()
    private var goalSheet: com.google.android.material.bottomsheet.BottomSheetDialog? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val views = MineViews(view)
        views.editProfile.setOnClickListener { showEditProfile() }
        setupAppearanceControls(views)
        views.goalSetting.setOnClickListener { showGoalPicker() }
        views.aboutSetting.setOnClickListener {
            Snackbar.make(views.root, DesignR.string.settings_soon, Snackbar.LENGTH_SHORT).show()
        }

        launchAndRepeatOnStarted {
            viewModel.uiState.collect { state ->
                views.profileName.text = state.profile.nickname
                views.profileMotto.text = state.profile.motto
                views.avatarInitial.text = state.profile.nickname.take(1)
                views.statMinutes.text = state.readMinutes.toString()
                views.statFinished.text = state.finishedCount.toString()
                views.statFavorites.text = state.favoriteCount.toString()
                views.goalValue.text = getString(DesignR.string.minutes_format, state.settings.dailyGoalMinutes)
                views.segmentedTheme.selectKey(state.settings.themeMode)
            }
        }
    }

    private fun showEditProfile() {
        val input = EditText(requireContext()).apply {
            hint = getString(DesignR.string.nickname_hint)
            setText(viewModel.uiState.value.profile.nickname)
            filters = arrayOf(android.text.InputFilter.LengthFilter(20))
        }
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(52, 12, 52, 0)
            addView(input)
        }
        AlertDialog.Builder(requireContext())
            .setTitle(DesignR.string.edit_profile)
            .setView(container)
            .setNegativeButton(DesignR.string.cancel, null)
            .setPositiveButton(DesignR.string.save) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    viewModel.updateNickname(name)
                    Snackbar.make(requireView(), DesignR.string.profile_saved, Snackbar.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun setupAppearanceControls(views: MineViews) {
        val tags = listOf("", "zh-CN", "en")
        val currentLanguage = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-').substringBefore(',')
        val selected = when (currentLanguage) { "zh" -> "zh-CN"; "en" -> "en"; else -> "" }
        val languageLabels = listOf(DesignR.string.language_system, DesignR.string.language_chinese, DesignR.string.language_english)
        views.segmentedLanguage.setSegments(tags.mapIndexed { i, tag ->
            SegmentedTabsView.Segment(tag, getString(languageLabels[i]))
        }, selected) { tag ->
            val host = activity as? LanguageChangeHost
            if (host != null) host.changeLanguage(tag)
            else AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
        val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
        views.segmentedTheme.setSegments(modes.map { SegmentedTabsView.Segment(it, getString(themeLabel(it))) },
            viewModel.uiState.value.settings.themeMode) { viewModel.setTheme(it) }
        renderSkinSwatches(views.skinSwatches, ReaderAppearance.skin(requireContext()))
    }

    private fun skinLabels(skin: ReaderSkin): Pair<Int, Int> = when (skin) {
        ReaderSkin.CLASSIC -> DesignR.string.skin_classic to DesignR.string.skin_classic_desc
        ReaderSkin.SPRING_FESTIVAL -> DesignR.string.skin_spring to DesignR.string.skin_spring_desc
        ReaderSkin.CHRISTMAS -> DesignR.string.skin_christmas to DesignR.string.skin_christmas_desc
        ReaderSkin.HALLOWEEN -> DesignR.string.skin_halloween to DesignR.string.skin_halloween_desc
        ReaderSkin.MID_AUTUMN -> DesignR.string.skin_midautumn to DesignR.string.skin_midautumn_desc
        ReaderSkin.QIXI -> DesignR.string.skin_qixi to DesignR.string.skin_qixi_desc
        ReaderSkin.DUANWU -> DesignR.string.skin_duanwu to DesignR.string.skin_duanwu_desc
        ReaderSkin.GREEN -> DesignR.string.skin_green to DesignR.string.skin_green_desc
        ReaderSkin.OCEAN -> DesignR.string.skin_ocean to DesignR.string.skin_ocean_desc
        ReaderSkin.AMBER -> DesignR.string.skin_amber to DesignR.string.skin_amber_desc
    }

    private fun renderSkinSwatches(container: LinearLayout, selected: ReaderSkin) {
        val ctx = requireContext()
        fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
        fun color(context: android.content.Context, attr: Int) = ReaderTheme.resolveAttrColor(context, attr)
        val accent = color(ctx, DesignR.attr.readerAccent)
        val cardColor = color(ctx, DesignR.attr.readerCard)
        val border = color(ctx, DesignR.attr.readerCardBorder)
        val primary = color(ctx, com.google.android.material.R.attr.colorOnSurface)
        val secondary = color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val columns = when { resources.configuration.screenWidthDp >= 840 -> 4; resources.configuration.screenWidthDp >= 600 -> 3; else -> 2 }
        container.removeAllViews()
        ReaderSkin.entries.chunked(columns).forEachIndexed { rowIndex, skins ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    if (rowIndex > 0) topMargin = dp(10)
                }
            }
            repeat(columns) { index ->
                if (index >= skins.size) {
                    row.addView(View(ctx), LinearLayout.LayoutParams(0, 0, 1f).apply { if (index > 0) marginStart = dp(10) })
                } else {
                    val skin = skins[index]
                    val active = skin == selected
                    val preview = ContextThemeWrapper(ctx, 0).apply { ReaderAppearance.applySkin(this, skin) }
                    val palette = SkinPreviewPalette(
                        color(preview, DesignR.attr.readerBackgroundTop), color(preview, DesignR.attr.readerPaper),
                        color(preview, DesignR.attr.readerBackgroundBottom), color(preview, DesignR.attr.readerCard),
                        color(preview, DesignR.attr.readerCardBorder), color(preview, com.google.android.material.R.attr.colorOnSurface),
                        color(preview, com.google.android.material.R.attr.colorOnSurfaceVariant), color(preview, DesignR.attr.readerAccent),
                    )
                    val labels = skinLabels(skin)
                    val card = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(6), dp(6), dp(6), dp(6))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (index > 0) marginStart = dp(10) }
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(cardColor)
                            setStroke(dp(if (active) 2 else 1), if (active) accent else border)
                        }
                        isClickable = true
                        isFocusable = true
                        bindSkinCardAccessibility(this, getString(labels.first), getString(labels.second), active)
                        setOnClickListener {
                            if (!active) {
                                val host = activity as? SkinChangeHost
                                if (host != null) host.changeSkin(skin)
                                else {
                                    ReaderAppearance.setSkin(ctx, skin)
                                    requireActivity().recreate()
                                }
                            }
                        }
                    }
                    card.addView(SkinMiniSwatchView(ctx, skin, palette), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(78)))
                    val title = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(6), dp(4), 0) }
                    title.addView(TextView(ctx).apply {
                        text = getString(labels.first); textSize = 13f; maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        paint.isFakeBoldText = active; setTextColor(if (active) primary else secondary)
                    }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    if (active) title.addView(TextView(ctx).apply { text = "✓"; textSize = 12f; setTextColor(accent); paint.isFakeBoldText = true })
                    card.addView(title)
                    card.addView(TextView(ctx).apply {
                        text = getString(labels.second); textSize = 11f; maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END; setTextColor(secondary)
                        setPadding(dp(4), dp(1), dp(4), dp(2))
                    })
                    row.addView(card)
                }
            }
            container.addView(row)
        }
    }

    private fun showGoalPicker() {
        if (goalSheet?.isShowing == true) return
        val dialog = DailyGoalSheet.create(requireContext(), viewModel.uiState.value.settings.dailyGoalMinutes) { minutes ->
            viewModel.setDailyGoal(minutes)
            view?.let { Snackbar.make(it, DesignR.string.goal_set, Snackbar.LENGTH_SHORT).show() }
        }
        goalSheet = dialog
        dialog.setOnDismissListener { if (goalSheet === dialog) goalSheet = null }
        dialog.show()
    }

    override fun onDestroyView() {
        goalSheet?.dismiss()
        goalSheet = null
        super.onDestroyView()
    }

    private fun themeLabel(mode: ThemeMode) = when (mode) {
        ThemeMode.SYSTEM -> DesignR.string.theme_system
        ThemeMode.LIGHT -> DesignR.string.theme_light
        ThemeMode.DARK -> DesignR.string.theme_dark
    }

    private class MineViews(root: View) {
        val root: View = root
        val editProfile: ImageButton = root.findViewById(R.id.editProfile)
        val segmentedLanguage: SegmentedTabsView = root.findViewById(R.id.segmentedLanguage)
        val segmentedTheme: SegmentedTabsView = root.findViewById(R.id.segmentedTheme)
        val skinSwatches: LinearLayout = root.findViewById(R.id.containerSkinSwatches)
        val goalSetting: View = root.findViewById(R.id.goalSetting)
        val aboutSetting: View = root.findViewById(R.id.aboutSetting)
        val profileName: TextView = root.findViewById(R.id.profileName)
        val profileMotto: TextView = root.findViewById(R.id.profileMotto)
        val avatarInitial: TextView = root.findViewById(R.id.avatarInitial)
        val statMinutes: TextView = root.findViewById(R.id.statMinutes)
        val statFinished: TextView = root.findViewById(R.id.statFinished)
        val statFavorites: TextView = root.findViewById(R.id.statFavorites)
        val goalValue: TextView = root.findViewById(R.id.goalValue)
    }
}
