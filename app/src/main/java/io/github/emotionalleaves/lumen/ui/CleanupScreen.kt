package io.github.emotionalleaves.lumen.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emotionalleaves.lumen.data.AppRepository
import io.github.emotionalleaves.lumen.data.CleanupItem

fun bytes(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> "${b / (1L shl 20)} MB"
    // Rounded up, so a small file never reads as "0 KB".
    else -> "${(b + 1023) / 1024} KB"
}

@Composable
fun CleanupScreen(nav: Nav, dims: Dims) {
    val list = rememberLazyListState()
    LaunchedEffect(nav.cleanupIndex) { list.animateScrollToItem((nav.cleanupIndex - 2).coerceAtLeast(0)) }
    Box(Modifier.fillMaxSize()) {
        HeroBackground(0xFF1E7A5C.toInt(), null, dims, art = false)
        Column(Modifier.fillMaxSize().padding(top = dims.h * 0.05f)) {
            Row(Modifier.padding(horizontal = dims.pad), verticalAlignment = Alignment.CenterVertically) {
                Text("Clean up", color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
                Spacer(Modifier.weight(1f))
                nav.storage?.let { st ->
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(dims.w * 0.3f)) {
                        Text("${bytes(st.free)} free of ${bytes(st.total)}", color = InkSoft, fontSize = dims.sp(0.034f))
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { 1f - st.free.toFloat() / st.total.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                            color = Ink, trackColor = Glass,
                        )
                    }
                }
            }
            Text(
                when {
                    nav.cleanupLoading -> "Checking your apps…"
                    !nav.usageAccess -> "Oldest first. Grant root so Lumen can see when each app was last used and how big it is."
                    else -> "Apps you haven't opened in the longest time come first. Apps that came with the device are only turned off, never deleted."
                },
                color = InkFaint, fontSize = dims.sp(0.032f), modifier = Modifier.padding(horizontal = dims.pad, vertical = 6.dp),
            )
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(start = dims.pad, end = dims.pad, bottom = dims.h * 0.22f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                item {
                    val f = nav.cleanupIndex == 0 && nav.overlay == null
                    Row(
                        rowModifier(f, dims).clickable { nav.cleanupIndex = 0; nav.activateCleanup(0) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CleaningServices, null, tint = Ink, modifier = Modifier.size(dims.h * 0.08f))
                        Spacer(Modifier.width(dims.gap))
                        Column(Modifier.weight(1f)) {
                            Text("Clear app caches", color = Ink, fontSize = dims.sp(0.04f), fontWeight = FontWeight.Medium)
                            Text("Safe: only temporary files apps can rebuild. Saves and settings stay.", color = InkFaint, fontSize = dims.sp(0.03f))
                        }
                        Text(if (nav.rootAvailable) "Clear" else "Needs root", color = if (f) Ink else InkSoft, fontSize = dims.sp(0.038f))
                    }
                }
                itemsIndexed(nav.cleanupItems, key = { _, it -> it.pkg }) { i, item ->
                    val f = nav.cleanupIndex == i + 1 && nav.overlay == null
                    CleanRow(item, f, dims) { nav.cleanupIndex = i + 1; nav.activateCleanup(i + 1) }
                }
            }
        }
        BottomScrim(dims, Modifier.align(Alignment.BottomCenter))
        HintBar(
            listOf(confirmGlyph(nav.settings.nintendoLayout) to "Choose", backGlyph(nav.settings.nintendoLayout) to "Back"),
            dims, Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f),
        )
    }
}

private fun rowModifier(f: Boolean, dims: Dims) = Modifier.fillMaxWidth().clip(RoundedCornerShape(dims.corner))
    .background(if (f) GlassStrong else Color(0x0FFFFFFF))
    .border(if (f) 2.dp else 0.dp, if (f) Ink else Color.Transparent, RoundedCornerShape(dims.corner))
    .padding(horizontal = dims.gap * 1.2f, vertical = dims.h * 0.022f)

@Composable
private fun CleanRow(item: CleanupItem, f: Boolean, dims: Dims, onClick: () -> Unit) {
    Row(rowModifier(f, dims).clickable(onClick = onClick).alpha(if (item.disabled) 0.6f else 1f), verticalAlignment = Alignment.CenterVertically) {
        if (item.icon != null) Image(item.icon, null, Modifier.size(dims.h * 0.08f))
        Spacer(Modifier.width(dims.gap))
        Column(Modifier.weight(1f)) {
            Text(item.label, color = Ink, fontSize = dims.sp(0.04f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    item.lastUsed?.let { "Last used ${ago(it)}" } ?: "Not used in the last year",
                    item.bytes?.let { bytes(it) },
                    if (item.system) "Came with the device" else null,
                ).joinToString("  ·  "),
                color = InkFaint, fontSize = dims.sp(0.03f), maxLines = 1,
            )
        }
        Text(
            when { item.disabled -> "Off · turn on"; item.system -> "Turn off"; else -> "Uninstall" },
            color = if (f) Ink else InkSoft, fontSize = dims.sp(0.038f),
        )
    }
}
