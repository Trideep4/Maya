package com.maya.assistant.actions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

class PhoneActions(private val context: Context) {
    private val prefs = context.getSharedPreferences("maya_prefs", Context.MODE_PRIVATE)

    fun lastCall(): Pair<String, String>? {
        val n = prefs.getString("last_number", null) ?: return null
        return (prefs.getString("last_name", n) ?: n) to n
    }

    /** Uses ACTION_CALL when CALL_PHONE is granted, otherwise opens the dialer with the number filled in. */
    fun call(name: String, number: String): String {
        prefs.edit().putString("last_number", number).putString("last_name", name).apply()
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        val uri = Uri.fromParts("tel", number, null)
        if (granted) {
            // TelecomManager works even when MAYA runs in the background / phone is locked
            try {
                (context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).placeCall(uri, Bundle())
                return "Calling $name."
            } catch (e: Exception) { /* fall back to the dialer below */ }
        }
        return try {
            if (LaunchHelper.launch(context, Intent(Intent.ACTION_DIAL, uri), "Dialer")) "Dialer khol diya, call button dabaiye."
            else "Dialer kholne ke liye notification par tap karein."
        } catch (e: Exception) {
            "Call nahi lag paya."
        }
    }

    /** Opens the SMS composer with the draft filled in. The user taps Send. */
    fun smsDraft(name: String, number: String, body: String?): String {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)))
        if (!body.isNullOrBlank()) intent.putExtra("sms_body", body)
        return try {
            if (LaunchHelper.launch(context, intent, "$name ka message draft")) "$name ke liye message draft khol diya. Send aap dabaiye."
            else "$name ka message draft kholne ke liye notification par tap karein. Send aap dabaiye."
        } catch (e: Exception) {
            "Messages app nahi khul paya."
        }
    }

    fun openContact(c: Contact): String {
        val uri = ContactsContract.Contacts.getLookupUri(c.id, c.lookupKey)
        return try {
            if (LaunchHelper.launch(context, Intent(Intent.ACTION_VIEW, uri), "${c.name} ka contact")) "${c.name} ka contact khol diya."
            else "${c.name} ka contact kholne ke liye notification par tap karein."
        } catch (e: Exception) {
            "Contact nahi khul paya."
        }
    }
}
