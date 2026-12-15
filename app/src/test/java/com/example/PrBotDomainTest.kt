package com.example

import com.example.domain.model.BotState
import com.example.domain.model.CounterMode
import com.example.domain.model.ScreenObservation
import com.example.domain.model.UiNodeSnapshot
import com.example.domain.recognition.RecognitionEngine
import com.example.domain.state.QuotaPauseManager
import com.example.domain.state.TaskStateMachine
import com.example.domain.url.InstagramUrlAnalyzer
import com.example.domain.url.TargetDomainType
import com.example.service.OverlayPositionCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrBotDomainTest {

    private val engine = RecognitionEngine()

    @Test
    fun `detects pr social task list and available start`() {
        val listObs = ScreenObservation(
            domainUrl = "https://pr.social/tasks",
            packageName = "com.brave.browser",
            nodes = listOf(
                UiNodeSnapshot(text = "Tâches", top = 10, bottom = 50),
                UiNodeSnapshot(text = "$0.31", top = 10, bottom = 50),
                UiNodeSnapshot(text = "Abonnement sur Instagram", top = 200, bottom = 240, isClickable = true),
                UiNodeSnapshot(text = "@sieanaaa.johnss · places : 300", top = 240, bottom = 270)
            )
        )
        val decision = engine.analyze(listObs, BotState.PAGE_LOADING)
        assertEquals(BotState.TASK_LIST, decision.detectedState)
        assertEquals("$0.31", decision.extractedBalance)
        assertEquals("sieanaaa.johnss", decision.extractedTaskHandle)
    }

    @Test
    fun `ignores suggested accounts below Comptes a decouvrir on Instagram`() {
        val igObs = ScreenObservation(
            domainUrl = "https://www.instagram.com/camerndlaz/",
            packageName = "com.brave.browser",
            nodes = listOf(
                UiNodeSnapshot(text = "camerndlaz", top = 40, bottom = 80),
                UiNodeSnapshot(text = "Abonné", top = 220, bottom = 280, isClickable = true),
                UiNodeSnapshot(text = "Envoyer un message", top = 220, bottom = 280, isClickable = true),
                UiNodeSnapshot(text = "Comptes à découvrir", top = 500, bottom = 540),
                UiNodeSnapshot(text = "S'abonner", top = 620, bottom = 680, isClickable = true)
            )
        )
        val decision = engine.analyze(igObs, BotState.TASK_IN_PROGRESS, expectedTaskHandle = "camerndlaz")
        assertEquals(BotState.TASK_ALREADY_DONE, decision.detectedState)
        assertFalse(decision.requiresHumanConfirmation)
    }

    @Test
    fun `triggers immediate safe stop on password or captcha`() {
        val pwdObs = ScreenObservation(
            domainUrl = "https://pr.social/login",
            packageName = "com.android.chrome",
            nodes = listOf(
                UiNodeSnapshot(text = "", isPassword = true, top = 300, bottom = 360)
            )
        )
        val decision = engine.analyze(pwdObs, BotState.TASK_LIST)
        assertEquals(BotState.LOGIN_REQUIRED, decision.detectedState)

        val sm = TaskStateMachine()
        sm.startBrowserFlow()
        val transition = sm.applyDecision(decision)
        assertEquals(BotState.STOPPED, transition.newState)
    }

    @Test
    fun `state machine prevents direct jump from ACTION_EXECUTED to TASK_COMPLETED`() {
        val sm = TaskStateMachine()
        sm.startBrowserFlow()
        sm.markActionExecuted()

        val completedDecision = engine.analyze(
            ScreenObservation(
                domainUrl = "https://pr.social/tasks",
                packageName = "com.brave.browser",
                nodes = listOf(
                    UiNodeSnapshot(text = "Abonnement sur Instagram"),
                    UiNodeSnapshot(text = "$0.312"),
                    UiNodeSnapshot(text = "Portefeuille")
                )
            ),
            currentState = BotState.ACTION_VERIFYING,
            previousBalance = "$0.31"
        )
        val blocked = sm.applyDecision(completedDecision)
        assertFalse(blocked.accepted)
        assertEquals(BotState.ACTION_VERIFYING, blocked.newState)
        assertFalse(blocked.shouldIncrementQuota)
    }

    @Test
    fun `quota manager enforces 50 tasks and 30 min cooldown`() {
        val qm = QuotaPauseManager(maxTasksPerSession = 2, cooldownDurationMs = 30 * 60_000L)
        qm.configure(maxTasks = 2, cooldownMinutes = 30, mode = CounterMode.SESSION)
        val s1 = qm.recordConfirmedTask(1000L)
        assertFalse(s1.isCooldownActive)
        val s2 = qm.recordConfirmedTask(2000L)
        assertTrue(s2.isCooldownActive)
        assertEquals(2, s2.completedCount)
        assertFalse(qm.canAcceptMoreTasks(3000L))
        assertTrue(qm.canAcceptMoreTasks(2000L + 30 * 60_000L + 1L))
    }

    @Test
    fun `no local demo domain supported`() {
        assertEquals(TargetDomainType.PR_SOCIAL_TASKS, InstagramUrlAnalyzer.classifyDomain("https://pr.social/tasks"))
        assertEquals(TargetDomainType.INSTAGRAM, InstagramUrlAnalyzer.classifyDomain("https://www.instagram.com/camerndlaz/"))
        assertEquals(TargetDomainType.UNKNOWN, InstagramUrlAnalyzer.classifyDomain("https://prbot-demo.local/tasks"))
    }

    @Test
    fun `overlay position clamps safely inside screen`() {
        val clamped = OverlayPositionCalculator.clamp(
            x = -100,
            y = 5000,
            panelWidth = 300,
            panelHeight = 200,
            screenWidth = 1080,
            screenHeight = 2200
        )
        assertTrue(clamped.x >= 12)
        assertTrue(clamped.y <= 2200 - 200 - 48)
    }
}
