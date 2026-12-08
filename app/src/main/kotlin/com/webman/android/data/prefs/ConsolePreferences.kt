package com.webman.android.data.prefs

import com.webman.android.model.AppLanguage
import com.webman.android.model.AppPreferences
import com.webman.android.model.DashboardBlockConfig
import com.webman.android.model.LastMountedGame
import com.webman.android.model.LibraryOrganization
import com.webman.android.model.Ps3Profile
import com.webman.android.model.ThemeMode
import com.webman.android.model.TransferRecord
import kotlinx.coroutines.flow.Flow

/** Persistência local de consoles salvos e preferências do app. */
interface ConsolePreferences {

    /** Fluxo reativo das preferências (emite o valor atual imediatamente). */
    val preferences: Flow<AppPreferences>

    /** Insere ou atualiza (por `id`) um console. Se for o primeiro, torna-se ativo. */
    suspend fun upsertConsole(profile: Ps3Profile)

    /** Remove o console; se era o ativo, o próximo da lista vira ativo. */
    suspend fun removeConsole(id: String)

    /** Define o console ativo (reconexão automática usa este). */
    suspend fun setActiveConsole(id: String)

    /** Define o console selecionado automaticamente ao abrir o app (`null` = mantém último ativo). */
    suspend fun setStartupConsoleId(id: String?)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setAppLanguage(language: AppLanguage) {}

    suspend fun setExperimentalCarouselEnabled(enabled: Boolean)

    suspend fun setShowHomePowerButtons(enabled: Boolean) {}

    suspend fun setLibraryOrganization(organization: LibraryOrganization)

    suspend fun setLibraryGridView(isGrid: Boolean)

    suspend fun setOnboardingCompleted(completed: Boolean)

    suspend fun setDashboardBlocks(blocks: List<DashboardBlockConfig>)

    suspend fun resetDashboardBlocks()

    suspend fun recordLastMountedGame(consoleId: String, game: LastMountedGame)

    suspend fun setBackgroundNotificationEnabled(enabled: Boolean)

    suspend fun setOverheatNotificationEnabled(enabled: Boolean)

    suspend fun setNotifyConsoleOnConnect(enabled: Boolean) {}

    suspend fun setDefaultDownloadTreeUri(uri: String?)

    suspend fun upsertTransferRecord(record: TransferRecord)

    suspend fun clearCompletedTransfers()
}
