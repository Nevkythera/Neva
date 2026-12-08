/**
 * Signal bus for expired-token events. The API layer emits; the UI subscribes to prompt re-login.
 * Uses SharedFlow so each event is delivered once and not replayed.
 */

package com.nevkythera.neva.api

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object TokenExpiredBus {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun notifyExpired() {
        _events.tryEmit(Unit)
    }
}
