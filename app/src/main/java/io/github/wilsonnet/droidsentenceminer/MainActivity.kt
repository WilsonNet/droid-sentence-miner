package io.github.wilsonnet.droidsentenceminer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.ui.components.ReadableWidth
import io.github.wilsonnet.droidsentenceminer.ui.components.WhatsNewOnUpdate
import io.github.wilsonnet.droidsentenceminer.ui.screens.AdvancedSettingsScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.AiSettingsScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.AnkiScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.AsbplayerRemoteScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.BookTab
import io.github.wilsonnet.droidsentenceminer.ui.screens.ComputerPlayerScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.DictionaryScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.HomeScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.MangaScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.SettingsScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.TextsScreen
import io.github.wilsonnet.droidsentenceminer.ui.screens.VideoTab
import io.github.wilsonnet.droidsentenceminer.ui.theme.DsmTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DsmTheme {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppVisibility.mainResumed = true
    }

    override fun onPause() {
        AppVisibility.mainResumed = false
        super.onPause()
    }
}

@Composable
private fun AppRoot() {
    var tab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    // Read (phones) opens the reader used last.
    var readTab by rememberSaveable { mutableIntStateOf(TAB_BOOK) }
    // A manga volume or an ebook is open: the tab's reader hides the navigation.
    var isReaderOpen by rememberSaveable { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val container = remember { AppContainer.from(context) }
    val sharedPhoto by remember { container.sharedBookPhoto }.collectAsState()
    LaunchedEffect(sharedPhoto) {
        if (sharedPhoto != null) {
            isReaderOpen = false
            tab = TAB_BOOK
        }
    }
    val setupNeeded by container.languageSetupNeeded.collectAsState()
    if (setupNeeded) {
        io.github.wilsonnet.droidsentenceminer.ui.screens.LanguageSetupScreen(onDone = { tab = 0 })
        return
    }
    WhatsNewOnUpdate(container)
    MainTabsScaffold(
        tab = tab,
        isReaderShown = isReaderOpen && isReadTab(tab),
        readTab = readTab,
        onTabChange = { index ->
            tab = index
            readTab = if (isReadTab(index)) index else readTab
        },
        onReaderOpenChange = { isReaderOpen = it },
    )
}

// The remotes fill the screen like a reader.
private fun isFullScreen(isReaderShown: Boolean, tab: Int, settingsPage: String?): Boolean {
    val isRemoteShown = tab == TAB_SETTINGS && settingsPage in REMOTE_PAGES
    return isReaderShown || isRemoteShown
}

@Composable
private fun MainTabsScaffold(
    tab: Int,
    isReaderShown: Boolean,
    readTab: Int,
    onTabChange: (Int) -> Unit,
    onReaderOpenChange: (Boolean) -> Unit,
) {
    var settingsPage by rememberSaveable { mutableStateOf<String?>(null) }
    OpenRequestedSettingsPage { page ->
        settingsPage = page
        onTabChange(TAB_SETTINGS)
    }
    val isChromeHidden = isFullScreen(isReaderShown = isReaderShown, tab = tab, settingsPage = settingsPage)
    // The rail needs height too: six items didn't fit a phone held sideways (Settings was cut off).
    val isRail = NavLabels.isRail(LocalConfiguration.current)
    val isBarShown = !isRail && !isChromeHidden
    val isRailShown = isRail && !isChromeHidden
    val select = { index: Int ->
        if (index != tab) onReaderOpenChange(false)
        if (index == TAB_SETTINGS && tab == TAB_SETTINGS) settingsPage = null
        onTabChange(index)
    }
    val snap = rememberSnapAction()

    Scaffold(
        bottomBar = {
            if (isBarShown) AppBottomBar(tab = tab, readTab = readTab, onSelect = select, onSnap = snap)
        },
    ) { padding ->
        // The keyboard shrinks the content (adjustResize + imePadding): panning the window pushed the
        // page's top bar under the status bar. The Scaffold's padding is consumed first so the bottom
        // bar isn't counted twice.
        val content = if (isChromeHidden) Modifier else Modifier.padding(padding).consumeWindowInsets(padding).imePadding()
        Row(content) {
            if (isRailShown) {
                AppSideRail(tab = tab, onSelect = select, onSnap = snap)
            }
            AppTabContent(
                isReadSwitchShown = isBarShown,
                onSelect = select,
                tab = tab,
                settingsPage = settingsPage,
                onOpenSettingsPage = { settingsPage = it },
                onReaderOpenChange = onReaderOpenChange,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AppTabContent(
    isReadSwitchShown: Boolean,
    onSelect: (Int) -> Unit,
    tab: Int,
    settingsPage: String?,
    onOpenSettingsPage: (String?) -> Unit,
    onReaderOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (tab) {
        0 -> {
            ReadableWidth(modifier) { HomeScreen(it) }
        }

        TAB_VIDEO -> {
            VideoTab(modifier)
        }

        TAB_MANGA, TAB_BOOK -> {
            Column(modifier) {
                if (isReadSwitchShown) ReadSwitch(tab = tab, onSelect = onSelect)
                if (tab == TAB_MANGA) {
                    MangaScreen(Modifier.weight(1f)) { onReaderOpenChange(it) }
                } else {
                    BookTab(Modifier.weight(1f)) { onReaderOpenChange(it) }
                }
            }
        }

        TAB_TEXTS -> {
            ReadableWidth(modifier) { TextsScreen(it) }
        }

        TAB_SETTINGS if settingsPage in REMOTE_PAGES -> {
            RemotePage(page = settingsPage, onBack = { onOpenSettingsPage(null) }, modifier = modifier)
        }

        TAB_SETTINGS if settingsPage == PAGE_DICTIONARIES -> {
            // Wider than the other pages: it has two panes on a tablet.
            SettingsSubPage({ onOpenSettingsPage(null) }, modifier) { DictionaryScreen(it) }
        }

        else -> {
            ReadableWidth(modifier) { inner ->
                when (settingsPage) {
                    PAGE_ANKI -> SettingsSubPage({ onOpenSettingsPage(null) }, inner) { AnkiScreen(it) }
                    PAGE_AI -> SettingsSubPage({ onOpenSettingsPage(null) }, inner) { AiSettingsScreen(it) }
                    PAGE_ADVANCED -> SettingsSubPage({ onOpenSettingsPage(null) }, inner) { AdvancedSettingsScreen(it) }
                    else -> SettingsScreen(inner, onOpen = { onOpenSettingsPage(it) })
                }
            }
        }
    }
}

const val PAGE_DICTIONARIES = "dictionaries"
const val PAGE_ANKI = "anki"

/** Settings → AI explanations. */
const val PAGE_AI = "ai"

/** More → Remote control → asbplayer. */
const val PAGE_ASBPLAYER = "asbplayer"

/** More → Remote control → Videos on your computer. */
const val PAGE_COMPUTER_PLAYER = "computer-player"

private val REMOTE_PAGES = setOf(PAGE_ASBPLAYER, PAGE_COMPUTER_PLAYER)

/** Settings → Advanced (local audio). */
const val PAGE_ADVANCED = "advanced"

@Composable
private fun RemotePage(page: String?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    if (page == PAGE_COMPUTER_PLAYER) {
        ComputerPlayerScreen(onBack = onBack, modifier = modifier)
    } else {
        AsbplayerRemoteScreen(onBack = onBack, modifier = modifier)
    }
}

@Composable
private fun SettingsSubPage(
    onBack: () -> Unit,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to settings") }
            Text("Settings", style = MaterialTheme.typography.titleMedium)
        }
        content(Modifier.weight(1f))
    }
}

// Opens the Settings sub-page another screen asked for (`AppContainer.openSettingsPage`, e.g. an AI error's *Open AI settings*).
@Composable
private fun OpenRequestedSettingsPage(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val requested by container.openSettingsPage.collectAsState()
    val open by rememberUpdatedState(onOpen)
    LaunchedEffect(requested) {
        requested?.let { page ->
            open(page)
            container.openSettingsPage.value = null
        }
    }
}

/** Brings the app forward on Settings → AI explanations (from a popup over another app too). */
fun openAiSettings(context: Context) {
    AppContainer.from(context).openSettingsPage.value = PAGE_AI
    val intent =
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
    context.startActivity(intent)
}

// Bottom-bar label: one line, small enough for six tabs on a 360 dp phone ("Settings" wrapped).
