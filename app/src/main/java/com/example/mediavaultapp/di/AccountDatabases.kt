package com.example.mediavaultapp.di

import android.content.Context
import com.example.mediavaultapp.data.local.db.MediaVaultDatabase
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class AccountDatabase(val uid: String?, val db: MediaVaultDatabase)

@Singleton
class AccountDatabases @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: FirebaseAuth
) {
    private val databases = mutableMapOf<String?, AccountDatabase>()

    // Capture the owner with the handle so delayed work cannot follow a login change.
    @Synchronized
    fun current(): AccountDatabase = forOwner(auth.currentUser?.uid)

    @Synchronized
    internal fun forOwner(uid: String?): AccountDatabase {
        return databases.getOrPut(uid) {
            val name = uid?.let { "user_" + android.util.Base64.encodeToString(it.toByteArray(), 11) } ?: "guest"
            AccountDatabase(uid, DatabaseModule.open(context, "library_$name.db"))
        }
    }
}
