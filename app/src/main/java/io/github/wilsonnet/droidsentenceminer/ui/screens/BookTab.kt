package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.book.TakePagePhoto
import io.github.wilsonnet.droidsentenceminer.ebook.EbookLibrary
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import java.io.File

/**
 * The Book tab: the ebook library, the Public Library of free classics in the study language
 * ([PublicLibraryScreen]), an open book, or the paper-page photo reader ([BookScreen]).
 * [onReaderOpenChange] tells the app to hide its navigation while a book is open.
 *
 * Paper pages come from the navigation's Snap action (see [rememberPageCamera]): the photo arrives in
 * `AppContainer.sharedBookPhoto` and opens here as a paper page.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun BookTab(modifier: Modifier = Modifier, onReaderOpenChange: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val library = remember { EbookLibrary.from(context) }
    val books by remember { library.db.dao().observeBooks() }.collectAsState(initial = null)
    var openBookId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isPaperOpen by rememberSaveable { mutableStateOf(false) }
    var isPublicLibraryOpen by rememberSaveable { mutableStateOf(false) }
    val languageCode by container.languageChoice.collectAsState()
    val language = Languages.byCode(languageCode)
    val sharedPhoto by container.sharedBookPhoto.collectAsState()
    val readerOpenChange by rememberUpdatedState(onReaderOpenChange)

    LaunchedEffect(sharedPhoto) {
        if (sharedPhoto != null) {
            openBookId = null
            isPaperOpen = true
        }
    }
    val openBook = openBookId?.let { id -> books?.firstOrNull { it.id == id } }
    LaunchedEffect(openBook != null) { readerOpenChange(openBook != null) }

    when {
        openBook != null -> {
            EbookReaderScreen(book = openBook, onClose = { openBookId = null }, modifier = modifier)
        }

        isPaperOpen -> {
            PaperPage(onBack = { isPaperOpen = false }, modifier = modifier)
        }

        isPublicLibraryOpen && language.library != null -> {
            PublicLibraryScreen(
                language = language,
                onBack = { isPublicLibraryOpen = false },
                onOpenBook = { openBookId = it },
                modifier = modifier,
            )
        }

        else -> {
            EbookLibraryScreen(
                books = EbookList(books.orEmpty()),
                isLoading = books == null,
                onOpen = { openBookId = it.id },
                modifier = modifier,
                publicLibraryLanguage = language.displayName.takeIf { language.library != null },
                onOpenPublicLibrary = { isPublicLibraryOpen = true },
            )
        }
    }
}

/** Opens the camera on `cache/camera/page.jpg` and hands the photo to [onPhoto]; returns the launcher. */
@Composable
internal fun rememberPageCamera(onPhoto: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val photoUri =
        remember {
            val file = File(context.cacheDir, "camera/page.jpg").apply { parentFile?.mkdirs() }
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        }
    val deliver by rememberUpdatedState(onPhoto)
    val camera = rememberLauncherForActivityResult(TakePagePhoto()) { isTaken -> if (isTaken) deliver(photoUri) }
    return remember(camera) {
        {
            runCatching {
                camera.launch(photoUri)
            }.onFailure { Toast.makeText(context, "No camera app found", Toast.LENGTH_SHORT).show() }
        }
    }
}

// The photo reader for paper books, with a way back to the library.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun PaperPage(onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    Column(modifier) {
        BackToBooks(onBack = onBack)
        BookScreen(Modifier.weight(1f))
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun BackToBooks(onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to your books")
        }
        Text(text = "Books", style = MaterialTheme.typography.titleMedium)
    }
}
