package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.ha.SyncNotConfiguredException
import io.github.tobipeterg.brushcompanion.ha.SyncOutcome
import io.github.tobipeterg.brushcompanion.ui.FailureReason
import io.github.tobipeterg.brushcompanion.ui.LoadState
import io.github.tobipeterg.brushcompanion.ui.syncResultToState
import org.junit.Assert.assertEquals
import org.junit.Test

class HaUiStateTest {

    @Test
    fun successOutcomesMapToTypedStates() {
        assertEquals(LoadState.Checked("Bad"), syncResultToState(Result.success(SyncOutcome.Checked("Bad"))))
        assertEquals(
            LoadState.Imported(3, 2),
            syncResultToState(Result.success(SyncOutcome.Imported(3, 2))),
        )
        assertEquals(
            LoadState.Exported(3, 2, 1),
            syncResultToState(Result.success(SyncOutcome.Exported(3, 2, 1))),
        )
    }

    @Test
    fun notConfiguredBecomesItsOwnReason() {
        val state = syncResultToState(
            Result.failure<SyncOutcome>(SyncNotConfiguredException())
        )
        assertEquals(LoadState.Failed(FailureReason.NOT_CONFIGURED), state)
    }

    @Test
    fun otherErrorsKeepDetailForTheUi() {
        val state = syncResultToState(Result.failure<SyncOutcome>(IllegalStateException("HTTP 401")))
        assertEquals(LoadState.Failed(FailureReason.NETWORK, "HTTP 401"), state)
    }
}
