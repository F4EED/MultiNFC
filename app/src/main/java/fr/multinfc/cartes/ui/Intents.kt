package fr.multinfc.cartes.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import android.provider.Settings
import fr.multinfc.cartes.data.CardContent

fun Context.addToContacts(content: CardContent) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.NAME, content.personName())
        putExtra(ContactsContract.Intents.Insert.COMPANY, content.organization)
        putExtra(ContactsContract.Intents.Insert.JOB_TITLE, content.jobTitle)
        putExtra(ContactsContract.Intents.Insert.PHONE, content.phone)
        putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, content.phone2)
        putExtra(ContactsContract.Intents.Insert.EMAIL, content.email)
        putExtra(ContactsContract.Intents.Insert.NOTES, content.note)
        putExtra(ContactsContract.Intents.Insert.POSTAL, content.addressLine())
    }
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // L'appareil n'a pas d'application de contacts.
    }
}

fun Context.openNfcSettings() {
    val primary = Intent(Settings.ACTION_NFC_SETTINGS)
    try {
        startActivity(primary)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }
}
