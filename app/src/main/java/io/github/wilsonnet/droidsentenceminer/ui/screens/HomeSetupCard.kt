package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.PAGE_ANKI
import io.github.wilsonnet.droidsentenceminer.PAGE_DICTIONARIES
import io.github.wilsonnet.droidsentenceminer.core.DsmPrefs
import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import io.github.wilsonnet.droidsentenceminer.lang.LanguagePack
import io.github.wilsonnet.droidsentenceminer.lang.LanguagePacks
import io.github.wilsonnet.droidsentenceminer.ocr.MeikiModelDownloads
import io.github.wilsonnet.droidsentenceminer.ocr.MeikiModels
import kotlinx.coroutines.launch

private const val ANKI_PERMISSION = "com.ichi2.anki.permission.READ_WRITE_DATABASE"
private const val MEIKI_SIZE_MB = 31
private const val PERCENT_SCALE = 100f
private const val DIVIDER_ALPHA = 0.5f

private val CARD_PADDING = 16.dp
private val SECTION_GAP = 12.dp
private val ROW_GAP = 10.dp
private val STEP_GAP = 12.dp
private val SUB_GAP = 6.dp
private val BADGE_SIZE = 26.dp
private val BADGE_ICON = 16.dp
private val HEADER_ICON = 20.dp
private val PROGRESS_HEIGHT = 4.dp
private val BORDER_WIDTH = 1.dp
private val PILL_PADDING_H = 8.dp
private val PILL_PADDING_V = 2.dp
private val COLLAPSED_MIN_HEIGHT = 48.dp

@Immutable
private data class StepCopy(
    val title: String,
    val doneSummary: String,
    val description: String,
    val actionLabel: String,
    val pill: String? = null,
    val progress: Int? = null,
    val error: String? = null,
    val onAction: () -> Unit,
)

/**
 * Interactive Home setup guide covering dictionaries, dedicated OCR model download, Anki, and
 * overlay permission. Renders in the top slot ([isCompleteSlot] = false) until all steps finish,
 * then moves to the collapsed bottom slot ([isCompleteSlot] = true).
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun HomeSetupCard(
    language: LanguageModule,
    dictionaryCount: Int,
    hasOverlay: Boolean,
    isCompleteSlot: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    val meikiState by MeikiModelDownloads.state.collectAsState()
    val packState by container.packInstall.collectAsState()
    val ankiProvider by container.prefs.ankiProvider.collectAsState(initial = DsmPrefs.PROVIDER_ANKIDROID)
    var hasAnkiPermission by remember { mutableStateOf(hasAnkiPermission(context)) }

    LaunchedEffect(language.code) { MeikiModelDownloads.refresh(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    hasAnkiPermission = hasAnkiPermission(context)
                    MeikiModelDownloads.refresh(context)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pack = language.pack
    val activePack = packState?.takeIf { it.language == language.code }
    val installedPackVersion =
        activePack?.run { version.takeIf { progress == null } }
            ?: pack?.let { LanguagePacks.installedVersion(context, it.language) }
            ?: 0
    val isOcrModelInstalled =
        when {
            language.supportsMeikiOcr -> meikiState.isInstalled || MeikiModels.installed(context)
            pack != null -> installedPackVersion >= pack.version
            else -> true
        }
    val setup =
        HomeSetupProgress(
            dictionaryCount = dictionaryCount,
            isOcrModelInstalled = isOcrModelInstalled,
            isAnkiReady = ankiProvider == DsmPrefs.PROVIDER_ANKICONNECT || hasAnkiPermission,
            hasOverlay = hasOverlay,
            hasOcrModelOption = language.supportsMeikiOcr || pack != null,
        )
    val isComplete = HomeSetupLogic.isComplete(setup)
    if (isComplete != isCompleteSlot) return

    var isExpanded by remember(isComplete) { mutableStateOf(!isComplete) }
    val steps = HomeSetupLogic.steps(setup)
    val nextStep = HomeSetupLogic.nextStep(setup)
    val completed = HomeSetupLogic.completedCount(setup)
    val total = HomeSetupLogic.totalCount(setup)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(BORDER_WIDTH, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(CARD_PADDING), verticalArrangement = Arrangement.spacedBy(SECTION_GAP)) {
            SetupHeader(
                isComplete = isComplete,
                isExpanded = isExpanded,
                completed = completed,
                total = total,
                onToggle = { isExpanded = !isExpanded },
            )
            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
                    steps.forEachIndexed { index, step ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = DIVIDER_ALPHA))
                        }
                        val copy =
                            stepCopyFor(
                                step = step,
                                language = language,
                                dictionaryCount = dictionaryCount,
                                ankiProvider = ankiProvider,
                                meikiState = meikiState,
                                activePack = activePack,
                                onOpenDictionaries = { container.openSettingsPage.value = PAGE_DICTIONARIES },
                                onDownloadMeiki = {
                                    scope.launch { container.prefs.setOcrEngine(DsmPrefs.ENGINE_MEIKI) }
                                    MeikiModelDownloads.start(context = context, scope = container.appScope)
                                },
                                onDownloadPack = { selectedPack ->
                                    scope.launch { container.prefs.setOcrEngine(DsmPrefs.ENGINE_MEIKI) }
                                    container.installLanguagePack(selectedPack)
                                },
                                onOpenAnki = { container.openSettingsPage.value = PAGE_ANKI },
                                onGrantOverlay = { openOverlayPermissions(context) },
                            )
                        SetupStepRow(
                            number = index + 1,
                            isDone = HomeSetupLogic.isDone(step = step, progress = setup),
                            isCurrent = step == nextStep,
                            copy = copy,
                        )
                    }
                }
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SetupHeader(
    isComplete: Boolean,
    isExpanded: Boolean,
    completed: Int,
    total: Int,
    onToggle: () -> Unit,
) {
    if (isComplete) {
        Row(
            modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = COLLAPSED_MIN_HEIGHT)
                .clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(HEADER_ICON),
            )
            Text(
                text = "Setup complete",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            StepPill(
                text = "$completed / $total",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse setup steps" else "Expand setup steps",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Setup guide",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StepPill(
                    text = "$completed / $total",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = "Finish these steps for sharp OCR and one-tap Anki cards.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(
                progress = { if (total > 0) completed.toFloat() / total else 0f },
                modifier = Modifier.fillMaxWidth().height(PROGRESS_HEIGHT).clip(CircleShape),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SetupStepRow(
    number: Int,
    isDone: Boolean,
    isCurrent: Boolean,
    copy: StepCopy,
) {
    val weight = if (isDone) FontWeight.Normal else FontWeight.SemiBold
    val titleColor = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    val bodyText = if (isDone) copy.doneSummary else copy.description
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(STEP_GAP),
    ) {
        StepBadge(number = number, isDone = isDone, isCurrent = isCurrent)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SUB_GAP)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
                verticalArrangement = Arrangement.spacedBy(SUB_GAP),
            ) {
                Text(
                    text = copy.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = weight,
                    color = titleColor,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
                copy.pill?.takeIf { !isDone }?.let { pill ->
                    StepPill(
                        text = pill,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
            Text(text = bodyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!isDone) {
                StepAction(isCurrent = isCurrent, copy = copy)
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun StepAction(isCurrent: Boolean, copy: StepCopy) {
    Column(verticalArrangement = Arrangement.spacedBy(SUB_GAP)) {
        val activeProgress = copy.progress
        if (activeProgress != null) {
            LinearProgressIndicator(
                progress = { activeProgress / PERCENT_SCALE },
                modifier = Modifier.fillMaxWidth().height(PROGRESS_HEIGHT).clip(CircleShape),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            Text(
                text = "Downloading model… $activeProgress%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            copy.error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (isCurrent) {
                Button(onClick = copy.onAction) { Text(copy.actionLabel) }
            } else {
                FilledTonalButton(onClick = copy.onAction) { Text(copy.actionLabel) }
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun StepBadge(number: Int, isDone: Boolean, isCurrent: Boolean) {
    val bgColor =
        when {
            isDone -> MaterialTheme.colorScheme.primaryContainer
            isCurrent -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        }
    val fgColor =
        when {
            isDone -> MaterialTheme.colorScheme.onPrimaryContainer
            isCurrent -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    Box(
        modifier = Modifier.size(BADGE_SIZE).clip(CircleShape).background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        if (isDone) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Done",
                tint = fgColor,
                modifier = Modifier.size(BADGE_ICON),
            )
        } else {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor,
            )
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun StepPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(color = containerColor, shape = MaterialTheme.shapes.small, modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = PILL_PADDING_H, vertical = PILL_PADDING_V),
        )
    }
}

@Suppress("LongParameterList") // Collects copy and callbacks for the single active HomeSetupStep.
private fun stepCopyFor(
    step: HomeSetupStep,
    language: LanguageModule,
    dictionaryCount: Int,
    ankiProvider: String,
    meikiState: MeikiModelDownloads.State,
    activePack: AppContainer.PackInstall?,
    onOpenDictionaries: () -> Unit,
    onDownloadMeiki: () -> Unit,
    onDownloadPack: (LanguagePack) -> Unit,
    onOpenAnki: () -> Unit,
    onGrantOverlay: () -> Unit,
): StepCopy {
    val copy =
        when (step) {
            HomeSetupStep.DICTIONARY -> {
                val recommendation = if (language.code == "ja") "Jitendex or JMdict" else "the recommended dictionary"
                StepCopy(
                    title = "Install a dictionary",
                    doneSummary = "$dictionaryCount installed for ${language.displayName}",
                    description = "Look up words and mine definitions. Start with $recommendation.",
                    actionLabel = "Open Dictionaries",
                    onAction = onOpenDictionaries,
                )
            }

            HomeSetupStep.OCR_MODEL -> {
                ocrStepCopy(
                    language = language,
                    meikiState = meikiState,
                    activePack = activePack,
                    onDownloadMeiki = onDownloadMeiki,
                    onDownloadPack = onDownloadPack,
                )
            }

            HomeSetupStep.ANKI -> {
                val summary = if (ankiProvider == DsmPrefs.PROVIDER_ANKICONNECT) "AnkiConnect configured" else "AnkiDroid connected"
                StepCopy(
                    title = "Connect Anki",
                    doneSummary = summary,
                    description = "Pick your deck, note type and card fields so words mine in one tap.",
                    actionLabel = "Open Anki settings",
                    onAction = onOpenAnki,
                )
            }

            HomeSetupStep.OVERLAY -> {
                StepCopy(
                    title = "Allow floating overlay",
                    doneSummary = "Overlay permission granted",
                    description = "Show the floating bubble over any game or app. Tap to scan; hold for Auto OCR and live text.",
                    actionLabel = "Grant overlay permission",
                    onAction = onGrantOverlay,
                )
            }
        }
    return copy
}

private fun ocrStepCopy(
    language: LanguageModule,
    meikiState: MeikiModelDownloads.State,
    activePack: AppContainer.PackInstall?,
    onDownloadMeiki: () -> Unit,
    onDownloadPack: (LanguagePack) -> Unit,
): StepCopy {
    val pack = language.pack
    val copy =
        if (language.supportsMeikiOcr) {
            val action = if (meikiState.error != null) "Retry download ($MEIKI_SIZE_MB MB)" else "Download meikiocr ($MEIKI_SIZE_MB MB)"
            val desc =
                "One-time $MEIKI_SIZE_MB MB download (meikiocr). Trained on Japanese games and subtitles. " +
                    "Reads stylized fonts, small kana and dakuten with 3–19× fewer errors than the built-in reader."
            StepCopy(
                title = "Download game OCR model",
                doneSummary = "meikiocr active for stylized Japanese text",
                description = desc,
                actionLabel = action,
                pill = "High precision",
                progress = meikiState.progress,
                error = meikiState.error,
                onAction = onDownloadMeiki,
            )
        } else if (pack != null) {
            val sizeMb = pack.sizeMb.toInt()
            val hasError = activePack?.error != null
            val action = if (hasError) "Retry download ($sizeMb MB)" else "Download ${language.displayName} OCR ($sizeMb MB)"
            val desc =
                if (language.isPackRequired) {
                    "One-time $sizeMb MB download (PaddleOCR). Needed to read ${language.displayName} from the screen."
                } else {
                    "One-time $sizeMb MB download (PaddleOCR). Much higher precision on subtitles, accents and game text " +
                        "than the built-in fallback."
                }
            StepCopy(
                title = "Download ${language.displayName} OCR model",
                doneSummary = "PaddleOCR active for ${language.displayName}",
                description = desc,
                actionLabel = action,
                pill = "High precision",
                progress = activePack?.progress,
                error = activePack?.error,
                onAction = { onDownloadPack(pack) },
            )
        } else {
            StepCopy(
                title = "OCR ready",
                doneSummary = "Built-in reader active",
                description = "",
                actionLabel = "",
                onAction = {},
            )
        }
    return copy
}

private fun hasAnkiPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, ANKI_PERMISSION) == PackageManager.PERMISSION_GRANTED

private fun openOverlayPermissions(context: Context) {
    val intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
