package com.openjarvis.mobile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadphoneCommandPolicyTest {
    @Test fun allowsHeadphoneMediaCommands() {
        assertTrue(HeadphoneCommandPolicy.allows(VoiceCommandAction.NEXT_TRACK))
        assertTrue(HeadphoneCommandPolicy.allows(VoiceCommandAction.PREVIOUS_TRACK))
        assertTrue(HeadphoneCommandPolicy.allows(VoiceCommandAction.VOLUME_UP))
        assertTrue(HeadphoneCommandPolicy.allows(VoiceCommandAction.VOLUME_DOWN))
        assertTrue(HeadphoneCommandPolicy.allows(VoiceCommandAction.PLAY))
        assertTrue(HeadphoneCommandPolicy.allows(VoiceCommandAction.STOP))
        assertTrue(HeadphoneCommandPolicy.allows(VoiceCommandAction.BLUETOOTH_MUSIC_ON))
        assertTrue(HeadphoneCommandPolicy.allows(VoiceCommandAction.BLUETOOTH_MUSIC_OFF))
    }

    @Test fun blocksCarOnlyCommands() {
        assertFalse(HeadphoneCommandPolicy.allows(VoiceCommandAction.RADIO_ON))
        assertFalse(HeadphoneCommandPolicy.allows(VoiceCommandAction.NAVIGATOR_ON))
        assertFalse(HeadphoneCommandPolicy.allows(VoiceCommandAction.CAMERA_ON))
        assertFalse(HeadphoneCommandPolicy.allows(VoiceCommandAction.TIRE_PRESSURE))
        assertFalse(HeadphoneCommandPolicy.allows(null))
    }
}
