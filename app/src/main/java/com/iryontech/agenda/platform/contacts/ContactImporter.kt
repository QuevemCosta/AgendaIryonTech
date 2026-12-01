package com.iryontech.agenda.platform.contacts

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract

data class ImportedContactData(
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = ""
)

object ContactImporter {
    fun readContact(context: Context, contactUri: Uri): ImportedContactData? {
        val resolver = context.contentResolver
        var contactId: String? = null
        var displayName = ""

        resolver.query(
            contactUri,
            arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                if (idIdx >= 0) contactId = cursor.getString(idIdx)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: ""
            }
        }

        val id = contactId ?: return null
        var phone = ""
        var email = ""
        var address = ""

        resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(id),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (idx >= 0) phone = cursor.getString(idx) ?: ""
            }
        }

        resolver.query(
            ContactsContract.CommonDataKinds.Email.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
            "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
            arrayOf(id),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                if (idx >= 0) email = cursor.getString(idx) ?: ""
            }
        }

        resolver.query(
            ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS),
            "${ContactsContract.CommonDataKinds.StructuredPostal.CONTACT_ID} = ?",
            arrayOf(id),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS)
                if (idx >= 0) address = cursor.getString(idx) ?: ""
            }
        }

        return ImportedContactData(
            name = displayName.trim(),
            phone = phone.trim(),
            email = email.trim(),
            address = address.trim()
        )
    }
}
