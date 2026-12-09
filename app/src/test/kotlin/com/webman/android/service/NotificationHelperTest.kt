package com.webman.android.service

import com.webman.android.model.ConnectionState
import com.webman.android.model.MountedGame
import com.webman.android.model.SystemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationHelperTest {

    @Test
    fun disconnectedStatesReturnNoActions() {
        assertTrue(resolveNotificationActions(ConnectionState.Disconnected).isEmpty())
        assertTrue(resolveNotificationActions(ConnectionState.Connecting).isEmpty())
        assertTrue(resolveNotificationActions(ConnectionState.Offline("timeout")).isEmpty())
    }

    @Test
    fun onlineInXmbWithoutMountedGameShowsInsertWhenSupported() {
        val status = SystemStatus(
            isXmb = true,
            mountedGame = null,
            canInsertDisc = true,
        )
        assertEquals(
            listOf(
                NotificationAction.SHUTDOWN,
                NotificationAction.RESTART,
                NotificationAction.INSERT_DISC,
            ),
            resolveNotificationActions(ConnectionState.Online(status)),
        )
    }

    @Test
    fun onlineInXmbWithoutInsertCapabilityHidesDiscButton() {
        val status = SystemStatus(
            isXmb = true,
            mountedGame = null,
            canInsertDisc = false,
        )
        assertEquals(
            listOf(
                NotificationAction.SHUTDOWN,
                NotificationAction.RESTART,
            ),
            resolveNotificationActions(ConnectionState.Online(status)),
        )
    }

    @Test
    fun onlineInGameOrMountedShowsEjectAction() {
        val inGameStatus = SystemStatus(
            isXmb = false,
            mountedGame = null,
            canInsertDisc = true,
        )
        assertEquals(
            listOf(
                NotificationAction.SHUTDOWN,
                NotificationAction.RESTART,
                NotificationAction.EJECT_DISC,
            ),
            resolveNotificationActions(ConnectionState.Online(inGameStatus)),
        )

        val mountedStatus = SystemStatus(
            isXmb = true,
            mountedGame = MountedGame(title = "Game", path = "/dev_hdd0/PS3ISO/Game.iso"),
            canInsertDisc = true,
        )
        assertEquals(
            listOf(
                NotificationAction.SHUTDOWN,
                NotificationAction.RESTART,
                NotificationAction.EJECT_DISC,
            ),
            resolveNotificationActions(ConnectionState.Online(mountedStatus)),
        )
    }
}
