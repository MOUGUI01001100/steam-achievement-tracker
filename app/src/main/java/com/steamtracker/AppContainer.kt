package com.steamtracker

import android.content.Context
import com.steamtracker.data.SteamRepository
import com.steamtracker.data.account.AccountStore
import com.steamtracker.data.local.AppDatabase
import com.steamtracker.data.remote.SteamApi

/** Manual dependency injection: one instance of each dependency for the whole app. */
class AppContainer(context: Context) {
    private val database = AppDatabase.create(context)
    val repository = SteamRepository(
        api = SteamApi(),
        dao = database.steamDao(),
        accounts = AccountStore(context),
    )
}
