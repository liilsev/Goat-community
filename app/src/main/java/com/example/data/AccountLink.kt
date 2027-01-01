package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What AccountLink.read found about the Goat Account app on this device. */
class LinkedAccount(
    val isActive: Boolean,
    val email: String = "",
    val name: String = "",
    val handle: String = "",
    val number: Long = 0L,
)

/**
 * Reads who is signed in from the Goat Account app's read-only ContentProvider
 * (content://com.goat.account.provider/account), so Goat Community can sign in
 * automatically with that same identity. It never hands out passwords or tokens —
 * only the profile fields the Goat Account app chooses to share, and nothing at all
 * once its owner revokes this app's access from its Connected Apps screen.
 *
 * Reading it requires holding com.goat.account.permission.READ_ACCOUNT, which is
 * declared in AndroidManifest.xml.
 */
object AccountLink {
    private const val ACCOUNT_PACKAGE = "com.goat.account"
    private const val AUTHORITY = "$ACCOUNT_PACKAGE.provider"
    private val ACCOUNT_URI: Uri = Uri.parse("content://$AUTHORITY/account")

    fun isInstalled(context: Context): Boolean =
        context.packageManager.resolveContentProvider(AUTHORITY, 0)?.packageName == ACCOUNT_PACKAGE

    /** Goat Account has no launcher icon — other Goat apps open it this way. */
    fun manageIntent(): Intent = Intent("$ACCOUNT_PACKAGE.action.MANAGE")
        .setPackage(ACCOUNT_PACKAGE)
        .addCategory(Intent.CATEGORY_DEFAULT)

    suspend fun read(context: Context): LinkedAccount = withContext(Dispatchers.IO) {
        if (!isInstalled(context)) return@withContext LinkedAccount(isActive = false)
        val row = runCatching {
            context.contentResolver.query(ACCOUNT_URI, null, null, null, null)
        }.getOrNull()?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            fun col(name: String) = cursor.getColumnIndex(name).takeIf { it >= 0 }
            val active = col("active")?.let { cursor.getInt(it) == 1 } ?: false
            if (!active) return@use null
            LinkedAccount(
                isActive = true,
                email = col("email")?.let { cursor.getString(it) }.orEmpty(),
                name = col("display_name")?.let { cursor.getString(it) }.orEmpty(),
                handle = col("goat_handle")?.let { cursor.getString(it) }.orEmpty(),
                number = col("user_number")?.let { cursor.getLong(it) } ?: 0L,
            )
        }
        row ?: LinkedAccount(isActive = false)
    }
}
