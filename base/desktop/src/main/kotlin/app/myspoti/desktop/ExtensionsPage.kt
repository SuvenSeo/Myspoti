// Parts adapted from Kotify (https://github.com/dzirbel/kotify), Copyright (c) 2021 Dominic Zirbel, MIT licence.
package app.myspoti.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import app.myspoti.extensions.ExtensionPackage
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/** The width of the page's cards: a line of text stays readable on a wide window. */
private val CARD_MAX = 760.dp

/** The extensions installed on this computer: install from a file, turn on or off, settings, remove. */
@Composable
fun ExtensionsPage(model: Model, list: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState()) {
    val ext = model.extensions
    // A package picked and not installed yet: what it asks is shown first.
    var picked by remember { mutableStateOf<Pair<ByteArray, ExtensionPackage>?>(null) }
    var opened by remember { mutableStateOf<String?>(null) }
    var receiving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LazyColumn(
        Modifier.fillMaxSize(), state = list,
        contentPadding = PaddingValues(start = Dimens.pagePadding, end = Dimens.pagePadding, top = TOP_BAR, bottom = UNDER_CAPSULE),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3),
    ) {
        item {
            Text(S.extensions, style = Type.h4)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3), modifier = Modifier.padding(top = Dimens.space4)) {
                Pill(S.extInstall, filled = true) {
                    val dialog = FileDialog(null as Frame?, S.extInstall, FileDialog.LOAD).apply { setFilenameFilter { _, n -> n.endsWith(".zip") }; isVisible = true }
                    val file = dialog.file?.let { File(dialog.directory, it) } ?: return@Pill
                    runCatching { ext.bytesOf(file).let { b -> b to ExtensionPackage.read(b) } }.onSuccess { picked = it }.onFailure { model.notice = it.message ?: S.failed }
                }
                Pill(if (receiving) S.cancel else S.passReceive) { receiving = !receiving }
            }
            if (receiving) model.session?.let { PassPanel(it, Modifier.padding(top = Dimens.space3)) }
            model.mirror?.let { m ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3), modifier = Modifier.padding(top = Dimens.space4).widthIn(max = CARD_MAX).fillMaxWidth().clip(RoundedCornerShape(Dimens.cornerSize * 2)).background(Theme.surface).padding(Dimens.space4)) {
                    Column(Modifier.weight(1f)) {
                        Text(S.mirrorTitle, style = Type.body1)
                        Text(S.mirrorDetail, color = Theme.muted, style = Type.caption)
                    }
                    Pill(if (m.enabled) S.on else S.off, filled = m.enabled) { m.turn(!m.enabled) }
                }
            }
            Text(S.extLimits, color = Theme.muted, style = Type.body2, modifier = Modifier.padding(top = Dimens.space3).widthIn(max = CARD_MAX))
        }
        picked?.let { (bytes, pkg) ->
            item {
                Column(Modifier.widthIn(max = CARD_MAX).fillMaxWidth().clip(RoundedCornerShape(Dimens.cornerSize * 2)).background(Theme.surface).padding(Dimens.space4), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text("${pkg.manifest.name} ${pkg.manifest.version}", style = Type.subtitle1, fontWeight = FontWeight.SemiBold)
                    Text(S.extAsks, color = Theme.muted, style = Type.body2)
                    for (a in ext.asks(pkg)) Text(
                        "${if (a.critical) "⚠" else "•"} ${a.action?.label ?: a.key}" + (if (a.hosts.isNotEmpty()) " (${a.hosts.joinToString()})" else "") + (if (a.why.isNotBlank()) " — ${a.why}" else ""),
                        color = if (a.critical) Theme.text else Theme.muted, style = Type.body2,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space3), modifier = Modifier.padding(top = Dimens.space2)) {
                        Pill(S.extConfirm, filled = true) { runCatching { ext.install(bytes) }.onFailure { model.notice = it.message ?: S.failed }; picked = null }
                        Pill(S.cancel) { picked = null }
                    }
                }
            }
        }
        if (ext.installed.isEmpty() && picked == null) item { Text(S.extNone, color = Theme.muted, style = Type.body1) }
        items(ext.installed, key = { it.id }) { x ->
            Column(Modifier.widthIn(max = CARD_MAX).fillMaxWidth().clip(RoundedCornerShape(Dimens.cornerSize * 2)).background(Theme.surface).padding(Dimens.space4), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                    ExtensionTile(x.pkg.icon)
                    Column(Modifier.weight(1f)) {
                        Text(x.pkg.manifest.name, style = Type.subtitle1, fontWeight = FontWeight.SemiBold)
                        Text("${x.pkg.manifest.version} · ${x.id}", color = Theme.muted, style = Type.caption)
                    }
                    if (x.pkg.manifest.settings.isNotEmpty()) Pill(S.settings) { opened = if (opened == x.id) null else x.id }
                    Pill(if (x.enabled) S.on else S.off, filled = x.enabled) { ext.setEnabled(x, !x.enabled) }
                    Pill(S.remove) { ext.remove(x.id) }
                }
                x.error?.let { Text(S.extFailed(it), color = Theme.muted, style = Type.caption) }
                if (opened == x.id) for (s in x.pkg.manifest.localized(Language.current).settings) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                        if (s.type == "button") {
                            Pill(s.label) { if (!ext.pressSetting(x, s.key)) model.notice = S.failed }
                            if (s.description.isNotBlank()) Text(s.description, color = Theme.muted, style = Type.caption)
                            return@Row
                        }
                        Column(Modifier.weight(1f)) {
                            Text(s.label, style = Type.body2)
                            if (s.description.isNotBlank()) Text(s.description, color = Theme.muted, style = Type.caption)
                        }
                        var value by remember(x.id, s.key) { mutableStateOf(ext.settingText(x.id, s.key)) }
                        when (s.type) {
                            "toggle" -> Pill(if (value == "true") S.on else S.off, filled = value == "true") { value = (value != "true").toString(); ext.setSetting(x, s.key, value) }
                            "choice" -> Pill(s.optionLabel(value).ifEmpty { "—" }) {
                                value = s.options.getOrNull((s.options.indexOf(value) + 1) % s.options.size.coerceAtLeast(1)).orEmpty()
                                ext.setSetting(x, s.key, value)
                            }
                            else -> BasicTextField(
                                value, { value = it; ext.setSetting(x, s.key, it) }, singleLine = true,
                                textStyle = Type.body2.copy(color = Theme.text), cursorBrush = SolidColor(Theme.accent),
                                visualTransformation = if (s.type == "secret") PasswordVisualTransformation() else VisualTransformation.None,
                                modifier = Modifier.widthIn(min = 220.dp, max = 320.dp).clip(RoundedCornerShape(Dimens.cornerSize)).background(Theme.surfaceHigh).padding(horizontal = Dimens.space3, vertical = Dimens.space2 + 1.dp),
                            )
                        }
                    }
                }
            }
        }
        // The store: the phone's official one, an extension installed from it after what it asks is shown.
        item {
            Text(S.extStore, style = Type.h5, modifier = Modifier.padding(top = Dimens.space5 - 4.dp))
            LaunchedEffect(Unit) { if (ext.store == null) ext.loadStore() }
            val failed = ext.storeError
            if (failed != null) Pill(S.extStoreRetry) { scope.launch { ext.loadStore() } }
            Text(failed?.let(S::extStoreFailed) ?: if (ext.store == null) S.extStoreLoading else S.extStoreHint, color = Theme.muted, style = Type.body2, modifier = Modifier.padding(top = Dimens.space1))
        }
        items(ext.store.orEmpty(), key = { "store-" + it.entry.id }) { e ->
            val have = ext.installed.firstOrNull { it.id == e.entry.id }
            Row(
                Modifier.widthIn(max = CARD_MAX).fillMaxWidth().clip(RoundedCornerShape(Dimens.cornerSize * 2)).background(Theme.surface).padding(Dimens.space4),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
            ) {
                ExtensionTile(null)
                Column(Modifier.weight(1f)) {
                    Text(e.entry.name, style = Type.subtitle1, fontWeight = FontWeight.SemiBold)
                    Text("${e.entry.version} · ${e.entry.author}", color = Theme.muted, style = Type.caption)
                    if (e.entry.description.isNotBlank()) Text(e.entry.description, color = Theme.muted, style = Type.body2)
                }
                val newer = have != null && e.entry.versionCode > have.pkg.manifest.versionCode
                if (have == null || newer) Pill(if (newer) S.extUpdate else S.extConfirm, filled = true) {
                    scope.launch {
                        runCatching { ext.download(e) }.onSuccess { picked = it }.onFailure { model.notice = it.message ?: S.failed }
                    }
                } else Text(S.extInstalled, color = Theme.muted, style = Type.body2)
            }
        }
    }
}

/** An extension's icon (its package's PNG), else the extensions' sign on a tile. */
@Composable
private fun ExtensionTile(icon: ByteArray?) {
    val bitmap = remember(icon) { icon?.let { runCatching { org.jetbrains.skia.Image.makeFromEncoded(it).toComposeImageBitmap() }.getOrNull() } }
    androidx.compose.foundation.layout.Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(Dimens.cornerSize * 2)).background(Theme.surfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) androidx.compose.foundation.Image(bitmap, null, Modifier.size(48.dp))
        else Icon(Glyph.EXTENSIONS, Dimens.iconSmall + 2.dp, tint = Theme.muted)
    }
}

/** The yes or no an extension waits for, over the page. */
@Composable
fun ExtensionQuestion(model: Model) {
    val q = model.extensions.question ?: return
    Column(
        Modifier.padding(Dimens.pagePadding).widthIn(max = 460.dp).clip(RoundedCornerShape(Dimens.cornerSize * 2)).background(Theme.surfaceHigh).padding(Dimens.space4 + 2.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3),
    ) {
        Text(q.extension, style = Type.subtitle1, fontWeight = FontWeight.SemiBold)
        Text(q.text, style = Type.body2)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space3)) {
            Pill(S.allow, filled = true) { q.answer.complete(true) }
            Pill(S.refuse) { q.answer.complete(false) }
        }
    }
}
