package com.tianxian.core.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

enum class SpeechProblem { NO_ENGINE, NO_VOICE, PLAYBACK_FAILED }

class Speaker(context: Context, private val onProblem: (SpeechProblem) -> Unit) {
    private enum class State { CONNECTING, READY, FAILED }

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var state = State.FAILED
    private var connection = 0
    private var pending: ((TextToSpeech) -> Boolean)? = null

    private var items: List<String> = emptyList()
    private var current = 0
    private var onIndex: ((Int) -> Unit)? = null
    private var onFinished: (() -> Unit)? = null
    private var onUnavailable: (() -> Unit)? = null
    private var token = 0
    private var isSpeaking = false
    private var spokeAny = false
    private var failuresInARow = 0
    private var sequenceRate = 1.0f

    fun speak(text: String) {
        if (text.isBlank()) return
        main.post {
            withEngine { engine ->
                engine.setSpeechRate(1.0f)
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, SINGLE) == TextToSpeech.SUCCESS
            }
        }
    }

    fun setRate(rate: Float) { sequenceRate = rate }

    fun speakSequence(
        items: List<String>,
        startAt: Int = 0,
        onIndex: (Int) -> Unit,
        onDone: () -> Unit,
        onUnavailable: () -> Unit,
    ) {
        if (items.isEmpty()) { onDone(); return }
        token++
        this.items = items
        this.onIndex = onIndex
        this.onFinished = onDone
        this.onUnavailable = onUnavailable
        isSpeaking = true
        spokeAny = false
        failuresInARow = 0
        speakAt(startAt.coerceIn(0, items.lastIndex))
    }

    fun skipBy(delta: Int) {
        main.post {
            if (!isSpeaking || items.isEmpty()) return@post
            token++
            speakAt((current + delta).coerceIn(0, items.lastIndex))
        }
    }

    fun stop() {
        clearSequence()
        pending = null
        if (state == State.READY) tts?.stop()
    }

    private fun withEngine(action: (TextToSpeech) -> Boolean) {
        val engine = tts
        if (state == State.READY && engine != null && action(engine)) return
        pending = action
        if (state != State.CONNECTING) connect()
    }

    private fun connect() {
        val id = ++connection
        state = State.CONNECTING
        tts?.shutdown()
        tts = TextToSpeech(app) { status -> main.post { onConnected(id, status) } }
        main.postDelayed({ onConnected(id, TextToSpeech.ERROR) }, CONNECT_TIMEOUT_MS)
    }

    private fun onConnected(id: Int, status: Int) {
        if (id != connection || state != State.CONNECTING) return
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            connectionFailed(SpeechProblem.NO_ENGINE)
            return
        }
        if (!selectChinese(engine)) {
            connectionFailed(SpeechProblem.NO_VOICE)
            return
        }
        engine.setOnUtteranceProgressListener(progress)
        state = State.READY
        val action = pending ?: return
        pending = null
        if (!action(engine)) connectionFailed(SpeechProblem.PLAYBACK_FAILED, requested = true)
    }

    private fun selectChinese(engine: TextToSpeech): Boolean =
        listOf(Locale.SIMPLIFIED_CHINESE, Locale.CHINESE)
            .any { engine.setLanguage(it) >= TextToSpeech.LANG_AVAILABLE }

    private fun connectionFailed(problem: SpeechProblem, requested: Boolean = pending != null) {
        state = State.FAILED
        if (requested) report(problem)
    }

    private fun report(problem: SpeechProblem) {
        pending = null
        val unavailable = onUnavailable
        clearSequence()
        unavailable?.invoke()
        onProblem(problem)
    }

    private fun clearSequence() {
        token++
        isSpeaking = false
        onIndex = null
        onFinished = null
        onUnavailable = null
        items = emptyList()
    }

    private fun speakAt(i: Int) {
        current = i
        val text = items[i]
        val tk = token
        withEngine { engine ->
            if (tk != token) return@withEngine true
            engine.setSpeechRate(sequenceRate)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "$tk:$i") == TextToSpeech.SUCCESS
        }
    }

    private val progress = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = inSequence(utteranceId) { i -> onIndex?.invoke(i) }

        override fun onDone(utteranceId: String?) = inSequence(utteranceId) { i ->
            spokeAny = true
            failuresInARow = 0
            advanceAfter(i)
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = onError(utteranceId, TextToSpeech.ERROR)

        override fun onError(utteranceId: String?, errorCode: Int) {
            val problem = if (errorCode == TextToSpeech.ERROR_NOT_INSTALLED_YET) SpeechProblem.NO_VOICE
                else SpeechProblem.PLAYBACK_FAILED
            if (utteranceId == SINGLE) {
                main.post { onProblem(problem) }
                return
            }
            inSequence(utteranceId) { i ->
                failuresInARow++
                val nothingSpoken = i >= items.lastIndex && !spokeAny
                if (failuresInARow >= MAX_FAILURES_IN_A_ROW || nothingSpoken) report(problem) else advanceAfter(i)
            }
        }
    }

    private fun inSequence(utteranceId: String?, action: (Int) -> Unit) {
        val (tk, i) = parse(utteranceId) ?: return
        main.post { if (tk == token && isSpeaking) action(i) }
    }

    private fun advanceAfter(i: Int) {
        if (i < items.lastIndex) {
            speakAt(i + 1)
            return
        }
        val finished = onFinished
        clearSequence()
        finished?.invoke()
    }

    private fun parse(utteranceId: String?): Pair<Int, Int>? {
        val parts = utteranceId?.split(':') ?: return null
        if (parts.size != 2) return null
        val tk = parts[0].toIntOrNull() ?: return null
        val i = parts[1].toIntOrNull() ?: return null
        return tk to i
    }

    private companion object {
        const val SINGLE = "single"
        const val CONNECT_TIMEOUT_MS = 10_000L
        const val MAX_FAILURES_IN_A_ROW = 3
    }
}
