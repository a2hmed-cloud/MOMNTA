package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.crypto.AndroidKeystoreE2eeProvider
import com.example.core.crypto.MomentaE2eeManager
import com.example.core.preferences.MomentaPreferences
import com.example.core.update.MomentaUpdateManager
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Manual typed dependency container (AppContainer pattern).
 * Resolves the single named Firestore database ID from R.string.firestore_database_id.
 */
class MomentaContainer(context: Context) {
    private val appContext = context.applicationContext

    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    val preferences: MomentaPreferences by lazy { MomentaPreferences(appContext) }
    val e2eeManager: MomentaE2eeManager by lazy {
        MomentaE2eeManager(AndroidKeystoreE2eeProvider(appContext))
    }
    val profileRepository: ProfileRepository by lazy { ProfileRepository(firestore) }
    val momentRepository: MomentRepository by lazy { MomentRepository(firestore) }
    val socialRepository: SocialRepository by lazy { SocialRepository(firestore, e2eeManager, preferences) }
    val mediaStorageRepository: MediaStorageRepository by lazy { MediaStorageRepository(appContext, firestore) }
    val assistant: MomentaAssistant by lazy { FirebaseMomentaAssistant() }
    val updateManager: MomentaUpdateManager by lazy { MomentaUpdateManager(appContext, preferences) }
}
