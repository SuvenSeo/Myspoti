package com.music.spotui.data.scrobble

import android.content.Context
import android.util.Base64
import com.music.spotui.data.offline.OfflineCrypto
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/**
 * Scrobbling credentials at rest: encrypted with the Keystore-wrapped key downloads already use
 * ([OfflineCrypto]), so neither a Last.fm session key nor a ListenBrainz token is readable in the
 * app's preferences. Nothing here is ever logged.
 */
object ScrobbleSecrets {
    private const val PREF = "scrobble_secrets"

    const val LASTFM_KEY = "lastfm_api_key"
    const val LASTFM_SECRET = "lastfm_api_secret"
    const val LASTFM_SESSION = "lastfm_session"
    const val LASTFM_USER = "lastfm_user"
    const val LASTFM_TOKEN = "lastfm_token"
    const val LISTENBRAINZ_TOKEN = "listenbrainz_token"
    const val LISTENBRAINZ_USER = "listenbrainz_user"

    fun put(context: Context, name: String, value: String?) {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (value.isNullOrBlank()) { prefs.edit().remove(name).apply(); return }
        val sealed = runCatching { seal(context, value) }.getOrNull() ?: return
        prefs.edit().putString(name, sealed).apply()
    }

    fun get(context: Context, name: String): String? {
        val sealed = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(name, null) ?: return null
        return runCatching { open(context, sealed) }.getOrNull()?.ifBlank { null }
    }

    fun remove(context: Context, vararg names: String) {
        val edit = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
        names.forEach(edit::remove)
        edit.apply()
    }

    private fun seal(context: Context, plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, OfflineCrypto.key(context))
        val sealed = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun open(context: Context, sealed: String): String {
        val raw = Base64.decode(sealed, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, OfflineCrypto.key(context), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        return String(cipher.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    }
}
