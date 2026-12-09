package com.webman.android.session

import com.webman.android.data.session.AutoCloseDecision
import com.webman.android.data.session.OfflineAutoCloseController
import com.webman.android.model.ConnectionState
import com.webman.android.model.SystemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineAutoCloseControllerTest {

    @Test
    fun closesAfterThreeMinutesOfflineEvenAcrossDozeTimeJump() {
        var nowMs = 10_000L
        val controller = OfflineAutoCloseController(timeoutMs = 180_000L) { nowMs }

        // Durante Connecting ainda não inicia contagem
        assertEquals(
            AutoCloseDecision.NONE,
            controller.updateContext("192.168.1.6:80", ConnectionState.Connecting, hasActiveBackgroundWork = false),
        )
        assertFalse(controller.isCountingDown)

        // Falha na conexão inicia o cronômetro baseado em elapsedRealtime
        assertEquals(
            AutoCloseDecision.NONE,
            controller.updateContext("192.168.1.6:80", ConnectionState.Offline("offline"), hasActiveBackgroundWork = false),
        )
        assertTrue(controller.isCountingDown)

        nowMs += 179_999L
        assertEquals(AutoCloseDecision.NONE, controller.evaluateNow())

        // Simula 10 minutos desconectado com a tela apagada (Doze)
        nowMs += 420_001L
        assertEquals(AutoCloseDecision.CLOSE_APP, controller.evaluateNow())
        assertFalse(controller.isCountingDown)
    }

    @Test
    fun resetsTimerImmediatelyWhenConsoleComesBackOnline() {
        var nowMs = 1_000L
        val controller = OfflineAutoCloseController(timeoutMs = 180_000L) { nowMs }

        controller.updateContext("ps3-a", ConnectionState.Offline("err"), hasActiveBackgroundWork = false)
        nowMs += 150_000L
        assertEquals(AutoCloseDecision.NONE, controller.evaluateNow())

        // Reconectou -> zera contagem
        controller.updateContext("ps3-a", ConnectionState.Online(SystemStatus()), hasActiveBackgroundWork = false)
        assertFalse(controller.isCountingDown)

        // Caiu novamente -> começa nova contagem de 3 minutos do zero
        nowMs += 10_000L
        controller.updateContext("ps3-a", ConnectionState.Offline("err"), hasActiveBackgroundWork = false)
        nowMs += 60_000L
        assertEquals(AutoCloseDecision.NONE, controller.evaluateNow())

        nowMs += 120_000L
        assertEquals(AutoCloseDecision.CLOSE_APP, controller.evaluateNow())
    }

    @Test
    fun warnsWhenBackgroundWorkIsActiveAndRespectsPostpone() {
        var nowMs = 5_000L
        val controller = OfflineAutoCloseController(timeoutMs = 180_000L) { nowMs }

        controller.updateContext("ps3-a", ConnectionState.Offline("err"), hasActiveBackgroundWork = true)
        nowMs += 200_000L

        assertEquals(AutoCloseDecision.SHOW_WORK_WARNING, controller.evaluateNow())
        assertTrue(controller.pendingWorkWarning.value)
        // Reavaliação enquanto o diálogo já está aberto não fecha automaticamente
        assertEquals(AutoCloseDecision.NONE, controller.evaluateNow())

        // Usuário escolhe "Continuar aguardando" -> reinicia novo prazo de 3 min
        controller.postponeAfterWorkWarning()
        assertFalse(controller.pendingWorkWarning.value)
        assertEquals(AutoCloseDecision.NONE, controller.evaluateNow())

        nowMs += 180_000L
        assertEquals(AutoCloseDecision.SHOW_WORK_WARNING, controller.evaluateNow())
    }

    @Test
    fun suppressesDuringOnboardingOrEditAndResetsOnConsoleSwitchOrFreshLaunch() {
        var nowMs = 0L
        val controller = OfflineAutoCloseController(timeoutMs = 180_000L) { nowMs }

        controller.updateContext("ps3-a", ConnectionState.Offline("err"), hasActiveBackgroundWork = false)
        nowMs += 100_000L

        // Onboarding/edição pausa e limpa
        assertEquals(AutoCloseDecision.NONE, controller.setSuppressed(true))
        assertFalse(controller.isCountingDown)

        nowMs += 500_000L
        // Ao sair do onboarding, inicia nova contagem em vez de fechar na hora com tempo antigo
        assertEquals(AutoCloseDecision.NONE, controller.setSuppressed(false))
        assertTrue(controller.isCountingDown)

        nowMs += 170_000L
        assertEquals(AutoCloseDecision.NONE, controller.evaluateNow())

        // Troca de console zera contagem do console anterior
        controller.updateContext("ps3-b", ConnectionState.Offline("err"), hasActiveBackgroundWork = false)
        nowMs += 20_000L
        assertEquals(AutoCloseDecision.NONE, controller.evaluateNow())

        // Nova sessão de UI limpa qualquer contagem pendente
        controller.resetForNewUiSession()
        assertFalse(controller.isCountingDown)
    }
}
