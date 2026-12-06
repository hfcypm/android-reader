package com.hfcypm.reader.feature.mine

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.snackbar.Snackbar
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.ThemeMode
import com.hfcypm.reader.core.ui.ext.launchAndRepeatOnStarted
import com.hfcypm.reader.databinding.FragmentMineBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MineFragment : Fragment(R.layout.fragment_mine) {
    private val viewModel: MineViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentMineBinding.bind(view)
        binding.editProfile.setOnClickListener { showEditProfile() }
        binding.themeSetting.setOnClickListener { showThemePicker() }
        binding.goalSetting.setOnClickListener { showGoalPicker() }
        binding.aboutSetting.setOnClickListener {
            Snackbar.make(binding.root, DesignR.string.settings_soon, Snackbar.LENGTH_SHORT).show()
        }

        launchAndRepeatOnStarted {
            viewModel.uiState.collect { state ->
                binding.profileName.text = state.profile.nickname
                binding.profileMotto.text = state.profile.motto
                binding.avatarInitial.text = state.profile.nickname.take(1)
                binding.statMinutes.text = state.readMinutes.toString()
                binding.statFinished.text = state.finishedCount.toString()
                binding.statFavorites.text = state.favoriteCount.toString()
                binding.goalValue.text = getString(DesignR.string.minutes_format, state.settings.dailyGoalMinutes)
                binding.themeValue.text = getString(
                    when (state.settings.themeMode) {
                        ThemeMode.SYSTEM -> DesignR.string.theme_system
                        ThemeMode.LIGHT -> DesignR.string.theme_light
                        ThemeMode.DARK -> DesignR.string.theme_dark
                    },
                )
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

    private fun showThemePicker() {
        val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
        val labels = modes.map { getString(themeLabel(it)) }.toTypedArray()
        val current = viewModel.uiState.value.settings.themeMode
        AlertDialog.Builder(requireContext())
            .setTitle(DesignR.string.theme)
            .setSingleChoiceItems(labels, modes.indexOf(current)) { dialog, index ->
                viewModel.setTheme(modes[index])
                dialog.dismiss()
            }
            .setNegativeButton(DesignR.string.cancel, null)
            .show()
    }

    private fun showGoalPicker() {
        val options = intArrayOf(15, 30, 45, 60, 90)
        val labels = options.map { getString(DesignR.string.minutes_format, it) }.toTypedArray()
        val current = viewModel.uiState.value.settings.dailyGoalMinutes
        AlertDialog.Builder(requireContext())
            .setTitle(DesignR.string.daily_goal)
            .setSingleChoiceItems(labels, options.indexOf(current)) { dialog, index ->
                viewModel.setDailyGoal(options[index])
                dialog.dismiss()
                Snackbar.make(requireView(), DesignR.string.goal_set, Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton(DesignR.string.cancel, null)
            .show()
    }

    private fun themeLabel(mode: ThemeMode) = when (mode) {
        ThemeMode.SYSTEM -> DesignR.string.theme_system
        ThemeMode.LIGHT -> DesignR.string.theme_light
        ThemeMode.DARK -> DesignR.string.theme_dark
    }
}
