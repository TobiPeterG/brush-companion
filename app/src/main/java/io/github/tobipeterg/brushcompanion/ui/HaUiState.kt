package io.github.tobipeterg.brushcompanion.ui

import io.github.tobipeterg.brushcompanion.ha.SyncNotConfiguredException
import io.github.tobipeterg.brushcompanion.ha.SyncOutcome

/** Result state of an async user action, rendered by the UI. */
sealed interface LoadState {
    data object Idle : LoadState
    data object Loading : LoadState

    /**
     * A finished action that the UI renders with a localized string. The
     * success variants carry counts, the error variants the cause; no
     * user-facing text is built here, so everything stays translatable.
     */
    sealed interface Done : LoadState

    data class Checked(val name: String? = null) : Done

    /** A full sync: what was pushed to Home Assistant and what came back new. */
    data class Synced(
        val sessions: Int,
        val habits: Int,
        val heads: Int,
        val importedSessions: Int,
        val importedHabits: Int,
    ) : Done

    data class Failed(val reason: FailureReason, val detail: String? = null) : Done
}

/** Result of asking the service to backfill the handle's stored sessions. */
sealed interface HistoryState {
    data object Idle : HistoryState
    data object Loading : HistoryState
    data class Loaded(val added: Int) : HistoryState
    data object ServiceNotRunning : HistoryState
}

/** Why an action failed, independent of the localized text shown for it. */
enum class FailureReason { NOT_CONFIGURED, SERVICE_NOT_RUNNING, NETWORK }

/** Maps a Home Assistant sync result onto the UI state. Pure, unit-testable. */
fun <T : SyncOutcome> syncResultToState(result: Result<T>): LoadState = result.fold(
    onSuccess = { outcome ->
        when (outcome) {
            is SyncOutcome.Checked -> LoadState.Checked(outcome.name)
            is SyncOutcome.Synced -> LoadState.Synced(
                outcome.sessions,
                outcome.habits,
                outcome.heads,
                outcome.importedSessions,
                outcome.importedHabits,
            )
        }
    },
    onFailure = { error ->
        if (error is SyncNotConfiguredException) {
            LoadState.Failed(FailureReason.NOT_CONFIGURED)
        } else {
            LoadState.Failed(FailureReason.NETWORK, error.message)
        }
    },
)
