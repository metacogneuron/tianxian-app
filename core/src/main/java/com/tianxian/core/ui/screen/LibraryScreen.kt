package com.tianxian.core.ui.screen

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush as GradientBrush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tianxian.core.data.user.BookEntity
import com.tianxian.core.di.AppGraph
import com.tianxian.core.ui.theme.KaiSC
import com.tianxian.core.ui.theme.Theme
import com.tianxian.core.ui.theme.over
import kotlinx.coroutines.launch

private const val BOOKS_PER_SHELF = 3

@Composable
fun LibraryScreen(graph: AppGraph, onOpenBook: (String) -> Unit) {
    val x = Theme.x
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val books by graph.books.booksFlow().collectAsStateWithLifecycle(emptyList())
    var status by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<BookEntity?>(null) }

    // bring each book's "X% readable" up to date with what the user knows now
    LaunchedEffect(Unit) { graph.books.refreshCoverage() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = queryName(context, uri)
        importing = true; status = "Importing $name…"
        scope.launch {
            val res = graph.books.import(uri, name)
            importing = false
            status = res.fold(
                onSuccess = { "Imported ‘${it.title}’ · ${(it.coverage * 100).toInt()}% readable" },
                onFailure = { "Could not import: ${it.message}" },
            )
        }
    }

    LazyColumn(Modifier.fillMaxSize().background(x.bg).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Library", fontFamily = KaiSC, fontSize = 32.sp, color = x.text, modifier = Modifier.weight(1f))
                PrimaryButton(if (importing) "Importing…" else "Import ebook", enabled = !importing) {
                    picker.launch(arrayOf(
                        "application/epub+zip", "application/pdf", "application/x-mobipocket-ebook",
                        "text/plain", "image/*", "application/vnd.comicbook+zip", "application/zip",
                        "application/octet-stream",
                    ))
                }
            }
            Text("EPUB, PDF, MOBI, TXT, CBZ or a page photo", color = x.textSoft, fontSize = 13.sp)
            status?.let { Spacer(Modifier.height(8.dp)); Text(it, color = x.textSoft, fontSize = 13.sp) }
            Spacer(Modifier.height(20.dp))
        }
        items(books.chunked(BOOKS_PER_SHELF)) { shelf ->
            Shelf(shelf, onOpen = { onOpenBook(it.id) }, onRemove = { confirmDelete = it })
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    confirmDelete?.let { b ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = x.surface,
            title = { Text("Remove ‘${b.title}’?", color = x.text, fontFamily = KaiSC,
                fontWeight = FontWeight.SemiBold, fontSize = 18.sp) },
            text = { Text("The book and its reading position are removed from this device. " +
                "Words you mined from it stay in your review deck.", color = x.textSoft, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    scope.launch {
                        graph.books.delete(b.id)
                        status = "Removed ‘${b.title}’."
                    }
                }) { Text("Remove", color = x.cinnabar, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel", color = x.textSoft) }
            },
        )
    }
}

@Composable
private fun Shelf(books: List<BookEntity>, onOpen: (BookEntity) -> Unit, onRemove: (BookEntity) -> Unit) {
    val x = Theme.x
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            books.forEach { b ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                    BookCover(b.title, 88.dp, Modifier.clickable { onOpen(b) })
                }
            }
            repeat(BOOKS_PER_SHELF - books.size) { Spacer(Modifier.weight(1f)) }
        }
        Box(Modifier.fillMaxWidth().height(10.dp).shadow(6.dp, RoundedCornerShape(2.dp)).background(
            GradientBrush.verticalGradient(listOf(x.gold.over(0.34f, x.surface2), x.surface))))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            books.forEach { b ->
                Column(Modifier.weight(1f).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(b.title, color = x.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text("${(b.coverage * 100).toInt()}% readable", color = x.textSoft, fontSize = 12.sp)
                    Icon(Icons.Outlined.Close, "Remove ${b.title}", tint = x.textFaint,
                        modifier = Modifier.clip(CircleShape).clickable { onRemove(b) }.padding(9.dp).size(16.dp))
                }
            }
            repeat(BOOKS_PER_SHELF - books.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun queryName(context: android.content.Context, uri: Uri): String {
    var name = uri.lastPathSegment ?: "imported"
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
        }
    }
    return name
}
