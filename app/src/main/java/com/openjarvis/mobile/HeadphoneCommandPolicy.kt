package com.openjarvis.mobile

/** Explicit allowlist: the headphone build must not execute car-only phone/UI commands. */
object HeadphoneCommandPolicy {
    private val allowed = setOf(
        VoiceCommandAction.BLUETOOTH_MUSIC_ON,
        VoiceCommandAction.BLUETOOTH_MUSIC_OFF,
        VoiceCommandAction.MUSIC_ON,
        VoiceCommandAction.MUSIC_OFF,
        VoiceCommandAction.PREVIOUS_TRACK,
        VoiceCommandAction.NEXT_TRACK,
        VoiceCommandAction.VOLUME_UP,
        VoiceCommandAction.VOLUME_DOWN,
        VoiceCommandAction.PLAY,
        VoiceCommandAction.STOP,
        VoiceCommandAction.SOUND_ON,
        VoiceCommandAction.SOUND_OFF
    )

    fun allows(action: VoiceCommandAction?): Boolean = action in allowed
}
