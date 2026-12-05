package app.myspoti.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The first run: how the music comes here (the account's sign-in, the phone's setup, or later). */
@Composable
fun WelcomeScreen(session: Session, modifier: Modifier = Modifier) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
        @Suppress("DEPRECATION")
        Image(androidx.compose.ui.res.painterResource("myspoti.png"), null, Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(S.welcomeTitle, color = Theme.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(S.welcomeText, color = Theme.muted, fontSize = 15.sp, textAlign = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Choice(S.welcomeSpotify, S.welcomeSpotifyHint) {
                    Button(
                        onClick = { session.signIn() }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Theme.accent, contentColor = androidx.compose.ui.graphics.Color.White),
                    ) { Text(S.welcomeSpotify, fontWeight = FontWeight.SemiBold) }
                }
                Choice(S.welcomeOthers, S.welcomeOthersHint) {
                    OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text(S.soon) }
                }
            }
            PassPanel(session)
        }
    }
}

/** The sign-in under way: what to do in the browser's window, the way back, and the phone's code. */
@Composable
fun SignInScreen(session: Session, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(max = 460.dp).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(S.signIn, color = Theme.muted, fontSize = 16.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
        OutlinedButton(onClick = { session.cancelSignIn() }) { Text(S.signInCancel, color = Theme.text) }
        PassPanel(session)
    }
}

@Composable
private fun Choice(title: String, hint: String, action: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Theme.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, color = Theme.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(hint, color = Theme.muted, fontSize = 13.sp, lineHeight = 19.sp)
        action()
    }
}
