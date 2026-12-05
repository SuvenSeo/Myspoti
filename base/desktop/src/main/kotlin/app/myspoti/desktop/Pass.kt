package app.myspoti.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myspoti.pass.PassPayload
import app.myspoti.pass.PassServer
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Base64

/**
 * This computer taking the setup of a phone of the user's, on the same Wi-Fi, by the QR code it
 * shows (the phone: Settings > Other devices > Send). The account's web session goes into the
 * browser at once; the extensions wait for [received] to be taken by the open window. Nothing
 * passes through a server: the phone sends straight to this computer, sealed.
 */
object DesktopPass {
    /** What came and is not taken yet (the extensions: they need the window's model). */
    val received = MutableStateFlow<PassPayload?>(null)

    /** Applies the web session in [session]'s browser; true when it took. */
    fun take(session: Session, payload: PassPayload): Boolean {
        if (payload.cookies.isNotEmpty()) {
            val ok = runBlocking { withTimeoutOrNull(15_000) { session.applyCookies(payload.cookies.map { it.name to it.value }) } } == true
            if (!ok && payload.extensions.isEmpty()) return false
        }
        received.value = payload
        return true
    }

    /** Installs the extensions of [payload] in [ext]; the names of those that failed. */
    fun installExtensions(ext: DesktopExtensions, payload: PassPayload): List<String> {
        val b64 = Base64.getDecoder()
        val map = { text: String? -> text?.let { runCatching { PassPayload.JSON.decodeFromString<Map<String, String>>(it) }.getOrNull() }.orEmpty() }
        return payload.extensions.mapNotNull { x ->
            runCatching { ext.installPassed(b64.decode(x.packageZip), x.granted, x.enabled, map(x.storage), map(x.settings)) }
                .exceptionOrNull()?.let { x.id }
        }
    }
}

/** The QR code another device scans to send its setup here; it waits as long as it is shown. */
@Composable
fun PassPanel(session: Session, modifier: Modifier = Modifier) {
    var invite by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }
    // A server that ended by itself (its 10 minutes passed): a new one, with a new code.
    var round by remember { mutableStateOf(0) }
    DisposableEffect(round) {
        val name = runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull().orEmpty().ifBlank { S.appName }
        var disposed = false
        val server = runCatching {
            PassServer(name, onPayload = { DesktopPass.take(session, it) }, onDone = { p ->
                if (p != null) done = p.from.ifBlank { "?" } else if (!disposed) round++
            }).start()
        }.getOrNull()
        if (server == null) failed = true else { failed = false; invite = server.invite.toText() }
        onDispose { disposed = true; server?.stop() }
    }
    Column(
        modifier.widthIn(max = 380.dp).clip(RoundedCornerShape(12.dp)).background(Theme.surface).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(S.passTitle, color = Theme.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        when {
            done != null -> Text(S.passReceived(done!!), color = Theme.text, fontSize = 13.sp, textAlign = TextAlign.Center)
            failed -> Text(S.passNoNetwork, color = Theme.muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
            invite != null -> {
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White).padding(10.dp)) { Qr(invite!!) }
                Text(S.passHint, color = Theme.muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Qr(text: String) {
    val matrix = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0)) }
    Canvas(Modifier.size(220.dp)) {
        val cell = size.width / matrix.width
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) if (matrix[x, y]) {
            drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}
