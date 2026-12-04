package com.example.btmedia
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.media.AudioManager
class JarvisListener(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var recognizer: SpeechRecognizer? = null
    private var commandMode = false
    private val stopCommandMode = Runnable {
        commandMode = false
        startWakeWordListening()
    }
    fun start() {
        audio.startBluetoothSco()
        audio.isBluetoothScoOn = true
        startWakeWordListening()
    }
    fun stop() {
        handler.removeCallbacks(stopCommandMode)
        recognizer?.destroy()
        audio.stopBluetoothSco()
        audio.isBluetoothScoOn = false
    }
    private fun startWakeWordListening() {
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.lowercase() ?: ""
                    if (!commandMode && text.contains("джарвис")) {
                        openCommandWindow()
                    } else {
                        startWakeWordListening()
                    }
                }
                override fun onError(error: Int) {
                    startWakeWordListening()
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        recognizer?.startListening(intent())
    }
    private fun openCommandWindow() {
        commandMode = true
        handler.removeCallbacks(stopCommandMode)
        handler.postDelayed(stopCommandMode, 15_000)
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull() ?: ""
                    handleCommand(text)
                    handler.removeCallbacks(stopCommandMode)
                    stopCommandMode.run()
                }
                override fun onError(error: Int) {
                    handler.removeCallbacks(stopCommandMode)
                    stopCommandMode.run()
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        recognizer?.startListening(intent())
    }
    private fun handleCommand(text: String) {
        val t = text.lowercase()
        when {
            t.contains("следующ") -> sendKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT)
            t.contains("предыдущ") -> sendKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            t.contains("пауза") || t.contains("стоп") -> sendKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            t.contains("громче") -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
            t.contains("тише") -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
        }
    }
    private fun sendKey(code: Int) {
        audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code))
    }
    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
    }
}