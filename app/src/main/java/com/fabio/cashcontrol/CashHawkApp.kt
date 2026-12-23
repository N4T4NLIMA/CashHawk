package com.fabio.cashcontrol

import android.app.Application
import com.fabio.cashcontrol.data.AppDatabase
import com.fabio.cashcontrol.data.Repository
import com.fabio.cashcontrol.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Cria os objetos compartilhados entre as telas e o leitor de notificações. */
class CashHawkApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val repository by lazy { Repository(AppDatabase.create(this)) }
    val settings by lazy { Settings(this) }
}
