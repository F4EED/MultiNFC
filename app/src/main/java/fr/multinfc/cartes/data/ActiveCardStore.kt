package fr.multinfc.cartes.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class ActiveCardStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val idFlow = MutableStateFlow(readId())

    fun observeId(): StateFlow<Long?> = idFlow

    fun currentId(): Long? = idFlow.value

    fun set(id: Long, ndefFile: ByteArray, title: String) {
        prefs.edit()
            .putLong(KEY_ID, id)
            .putString(KEY_NDEF, Base64.encodeToString(ndefFile, Base64.NO_WRAP))
            .putString(KEY_TITLE, title)
            .commit()
        idFlow.value = id
    }

    fun clear() {
        prefs.edit().clear().commit()
        idFlow.value = null
    }

    private fun readId(): Long? {
        if (!prefs.contains(KEY_ID)) return null
        return prefs.getLong(KEY_ID, NO_ID).takeIf { it != NO_ID }
    }

    companion object {
        const val PREFS = "nfc_active_card"
        const val KEY_NDEF = "ndef"
        private const val KEY_ID = "id"
        private const val KEY_TITLE = "title"
        private const val NO_ID = -1L

        fun ndefFile(context: Context): ByteArray? {
            val encoded = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_NDEF, null)
                ?: return null
            return runCatching { Base64.decode(encoded, Base64.NO_WRAP) }.getOrNull()
        }
    }
}
