package com.tianxian.core.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tianxian.core.data.content.CharInfo
import com.tianxian.core.data.user.BookEntity
import com.tianxian.core.di.AppGraph
import com.tianxian.core.ui.theme.KaiSC
import com.tianxian.core.ui.theme.Theme
import com.tianxian.core.ui.theme.displayFont
import com.tianxian.core.ui.theme.panel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val FIRST_NOVEL_TARGET = 1000

@Composable
fun TodayScreen(graph: AppGraph, onOpenReview: () -> Unit, onOpenLibrary: () -> Unit,
                onOpenLearn: () -> Unit, onOpenBook: (String) -> Unit,
                onOpenChar: (String) -> Unit = {}) {
    val x = Theme.x
    val known by graph.known.knownCountFlow().collectAsStateWithLifecycle(0)
    var reroll by remember { mutableStateOf(0) }
    var moment by remember { mutableStateOf<CharInfo?>(null) }
    LaunchedEffect(reroll) { moment = withContext(Dispatchers.IO) { graph.dictionary.randomCharacter() } }
    // keep the library rows' "X% readable" in step with what the user knows (throttled internally)
    LaunchedEffect(Unit) { graph.books.refreshCoverage() }
    val due by graph.cards.dueCountFlow().collectAsStateWithLifecycle(0)
    val mastered by graph.cards.masteredCountFlow().collectAsStateWithLifecycle(0)
    val studyTick by graph.settings.studyTick.collectAsStateWithLifecycle(0)
    val books by graph.books.booksFlow().collectAsStateWithLifecycle(emptyList())
    val rank = remember(known, mastered, studyTick) {
        com.tianxian.core.data.Cultivation.rankFor(known, mastered,
            graph.settings.radicalsCultivated(), graph.settings.trackWordsCultivated())
    }

    LazyColumn(Modifier.fillMaxSize().background(x.bg), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Box(Modifier.fillMaxWidth()) {
                MountainScene(rank.realm.index, Modifier.fillMaxWidth().height(372.dp).clickable { onOpenLearn() })
                Column(Modifier.padding(start = 22.dp, top = 22.dp)) {
                    Text(rank.realm.hanzi, fontFamily = KaiSC, fontSize = 58.sp, lineHeight = 62.sp, color = x.text)
                    Text(rank.realm.name, fontFamily = KaiSC, fontSize = 19.sp, color = x.text)
                    Text(rank.stageLabel, color = x.textSoft, fontSize = 13.sp)
                    val next = rank.nextRealm
                    if (next != null) Text("${rank.toNextRealm} 修为 to ${next.name}", color = x.textSoft, fontSize = 13.sp)
                }
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 310.dp).fillMaxWidth()
                    .panel(x, 22.dp, elevation = 10.dp).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(when (due) { 0 -> "No cards are due"; 1 -> "1 card is due"; else -> "$due cards are due" },
                            fontFamily = KaiSC, fontSize = 22.sp, color = x.text)
                        Text("$known characters known", color = x.textSoft, fontSize = 13.sp)
                        val remaining = FIRST_NOVEL_TARGET - known
                        Text(if (remaining > 0) "$remaining until your first novel" else "Ready for native novels",
                            color = x.textSoft, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    if (due > 0) PrimaryButton("Review", onClick = onOpenReview)
                    else PrimaryButton("Learn", onClick = onOpenLearn)
                }
            }
        }

        item { SectionHeading("Your library") }
        if (books.isEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().panel(x, 20.dp)
                    .clickable { onOpenLibrary() }.padding(20.dp)) {
                    Text("Import an ebook to begin", fontFamily = KaiSC, color = x.text, fontSize = 19.sp)
                    Text("EPUB, PDF, MOBI, TXT or a photo of a page", color = x.textSoft, fontSize = 13.sp)
                }
            }
        } else {
            items(books) { b -> BookRow(b) { onOpenBook(b.id) } }
        }

        moment?.let { ci ->
            item {
                SectionHeading("Character of the moment")
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PracticeGrid(ci.char, 66.dp, Modifier.clickable { onOpenChar(ci.char) })
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ci.pinyin.ifBlank { "—" }, color = x.gold, fontSize = 18.sp)
                        Text(com.tianxian.core.data.content.Gloss.primary(ci.definition),
                            color = x.textSoft, fontSize = 13.sp, maxLines = 2)
                    }
                    IconButton(onClick = { reroll++ }) {
                        Icon(Icons.Outlined.Refresh, "Show another character", tint = x.textFaint)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(text, fontFamily = KaiSC, fontSize = 20.sp, color = Theme.x.text,
        modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 2.dp))
}

@Composable
private fun BookRow(b: BookEntity, onClick: () -> Unit) {
    val x = Theme.x
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        BookCover(b.title, 62.dp)
        Spacer(Modifier.width(17.dp))
        Column(Modifier.weight(1f)) {
            Text(b.title, fontFamily = displayFont(b.title), fontSize = 19.sp, color = x.text, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(b.author ?: b.format.uppercase(), color = x.textSoft, fontSize = 13.sp, maxLines = 1)
            Spacer(Modifier.height(9.dp))
            ProgressTrack(b.coverage, Modifier.fillMaxWidth())
            Text("${(b.coverage * 100).toInt()}% readable for you", color = x.textSoft, fontSize = 13.sp,
                modifier = Modifier.padding(top = 5.dp))
        }
    }
}
