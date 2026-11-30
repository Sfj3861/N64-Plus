package com.sfj3861.n64plus.multiplayer

/**
 * Device participation selection for N64 Plus.
 * This module describes the selected session mode; transport and emulator wiring
 * are intentionally separate so they can be implemented and tested independently.
 */
enum class ParticipationMode {
    SINGLE_DEVICE,
    MULTI_DEVICE
}

enum class DeviceRole {
    HOST,
    CONTROLLER
}

data class DeviceSelection(
    val mode: ParticipationMode = ParticipationMode.SINGLE_DEVICE,
    val role: DeviceRole? = null,
) {
    val isSingleDevice: Boolean
        get() = mode == ParticipationMode.SINGLE_DEVICE

    val isMultiplayer: Boolean
        get() = mode == ParticipationMode.MULTI_DEVICE

    fun selectSingleDevice() = copy(
        mode = ParticipationMode.SINGLE_DEVICE,
        role = null,
    )

    fun selectHost() = copy(
        mode = ParticipationMode.MULTI_DEVICE,
        role = DeviceRole.HOST,
    )

    fun selectController() = copy(
        mode = ParticipationMode.MULTI_DEVICE,
        role = DeviceRole.CONTROLLER,
    )
}
