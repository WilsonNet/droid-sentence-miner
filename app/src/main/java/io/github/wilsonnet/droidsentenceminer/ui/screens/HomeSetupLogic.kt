package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.runtime.Immutable

/** Ordered onboarding steps shown on the Home setup guide. */
enum class HomeSetupStep {
    /** Import or install at least one Yomitan dictionary for the active study language. */
    DICTIONARY,

    /** Download the dedicated OCR model (`meikiocr` for Japanese, `PaddleOCR` pack for other languages). */
    OCR_MODEL,

    /** Connect AnkiDroid or AnkiConnect so mined words create flashcards. */
    ANKI,

    /** Grant overlay permission so the floating bubble works over games and video apps. */
    OVERLAY,
}

/**
 * Snapshot of setup completion for the active study language on Home.
 *
 * @property dictionaryCount Number of enabled/installed dictionaries for the study language.
 * @property isOcrModelInstalled True when the language's dedicated high-precision OCR model is on disk.
 * @property isAnkiReady True when AnkiDroid permission is granted or AnkiConnect is selected.
 * @property hasOverlay True when `SYSTEM_ALERT_WINDOW` permission is granted.
 * @property hasOcrModelOption True when the study language has a downloadable dedicated OCR model.
 */
@Immutable
data class HomeSetupProgress(
    val dictionaryCount: Int,
    val isOcrModelInstalled: Boolean,
    val isAnkiReady: Boolean,
    val hasOverlay: Boolean,
    val hasOcrModelOption: Boolean = true,
)

/** Pure evaluation helpers for [HomeSetupProgress] and [HomeSetupStep]. */
object HomeSetupLogic {
    private val allSteps =
        listOf(HomeSetupStep.DICTIONARY, HomeSetupStep.OCR_MODEL, HomeSetupStep.ANKI, HomeSetupStep.OVERLAY)
    private val coreSteps = listOf(HomeSetupStep.DICTIONARY, HomeSetupStep.ANKI, HomeSetupStep.OVERLAY)

    /** Ordered steps applicable to [progress]. */
    fun steps(progress: HomeSetupProgress): List<HomeSetupStep> =
        if (progress.hasOcrModelOption) allSteps else coreSteps

    /** Whether [step] is satisfied in [progress]. */
    fun isDone(step: HomeSetupStep, progress: HomeSetupProgress): Boolean {
        val isStepDone =
            when (step) {
                HomeSetupStep.DICTIONARY -> progress.dictionaryCount > 0
                HomeSetupStep.OCR_MODEL -> progress.isOcrModelInstalled
                HomeSetupStep.ANKI -> progress.isAnkiReady
                HomeSetupStep.OVERLAY -> progress.hasOverlay
            }
        return isStepDone
    }

    /** Count of completed steps in [progress]. */
    fun completedCount(progress: HomeSetupProgress): Int {
        val count = steps(progress).count { isDone(step = it, progress = progress) }
        return count
    }

    /** Total applicable steps in [progress]. */
    fun totalCount(progress: HomeSetupProgress): Int = steps(progress).size

    /** True once every applicable step in [progress] is complete. */
    fun isComplete(progress: HomeSetupProgress): Boolean = completedCount(progress) == totalCount(progress)

    /** First incomplete step in [progress], or null when setup is complete. */
    fun nextStep(progress: HomeSetupProgress): HomeSetupStep? =
        steps(progress).firstOrNull { !isDone(step = it, progress = progress) }
}
