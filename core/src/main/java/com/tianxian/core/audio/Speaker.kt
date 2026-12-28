package com.tianxian.core.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

enum class SpeechProblem { NO_ENGINE, NO_VOICE, NO_NETWORK, NO_OUTPUT, ENGINE_FAILED }

class Speaker(context: Context, private val onProblem: (SpeechProblem, String) -> Unit) {
    private enum class State { CONNECTING, READY, FAILED }
    private class Utterance(val text: String, val rate: Float, val index: Int?)
    private class Failure(val problem: SpeechProblem, val detail: String)

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var state = State.FAILED
    private var connection = 0
    private var engineName = ""
    private var voiceName = ""

    private var active: Utterance? = null
    private var request = 0
    private val triedVoices = mutableSetOf<String>()
    private val triedEngines = mutableSetOf<String>()
    private var firstFailure: Failure? = null

    private var items: List<String> = emptyList()
    private var current = 0
    private var onIndex: ((Int) -> Unit)? = null
    private var onFinished: (() -> Unit)? = null
    private var onUnavailable: (() -> Unit)? = null
    private var spokeAny = false
    private var skippedInARow = 0
    private var sequenceRate = 1.0f

    fun speak(text: String) {
        if (text.isBlank()) return
        main.post {
            forgetFailures()
            play(Utterance(text, 1.0f, null))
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
        this.items = items
        this.onIndex = onIndex
        this.onFinished = onDone
        this.onUnavailable = onUnavailable
        spokeAny = false
        skippedInARow = 0
        forgetFailures()
        speakAt(startAt.coerceIn(0, items.lastIndex))
    }

    fun skipBy(delta: Int) {
        main.post {
            if (items.isNotEmpty()) speakAt((current + delta).coerceIn(0, items.lastIndex))
        }
    }

    fun stop() {
        clear()
        if (state == State.READY) tts?.stop()
    }

    private fun speakAt(i: Int) {
        current = i
        play(Utterance(items[i], sequenceRate, i))
    }

    private fun play(utterance: Utterance) {
        active = utterance
        when (state) {
            State.CONNECTING -> Unit
            State.READY -> if (!issue()) connect(engineName)
            State.FAILED -> connect("")
        }
    }

    private fun issue(): Boolean {
        val utterance = active ?: return true
        val engine = tts ?: return false
        request++
        engine.setSpeechRate(utterance.rate)
        return engine.speak(utterance.text, TextToSpeech.QUEUE_FLUSH, null, "$request") == TextToSpeech.SUCCESS
    }

    private fun connect(engine: String) {
        val id = ++connection
        state = State.CONNECTING
        voiceName = ""
        tts?.shutdown()
        val listener = TextToSpeech.OnInitListener { status -> main.post { onConnected(id, status) } }
        val connecting = if (engine.isEmpty()) TextToSpeech(app, listener) else TextToSpeech(app, listener, engine)
        tts = connecting
        engineName = engine.ifEmpty { connecting.defaultEngine.orEmpty() }
        main.postDelayed({ onConnected(id, TextToSpeech.ERROR) }, CONNECT_TIMEOUT_MS)
    }

    private fun onConnected(id: Int, status: Int) {
        if (id != connection || state != State.CONNECTING) return
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            state = State.FAILED
            note(SpeechProblem.NO_ENGINE, status)
            tryNextEngine()
            return
        }
        engine.setOnUtteranceProgressListener(progress)
        state = State.READY
        if (!selectVoice(engine)) {
            note(SpeechProblem.NO_VOICE, status)
            tryNextEngine()
            return
        }
        if (!issue()) failed(TextToSpeech.ERROR)
    }

    private fun selectVoice(engine: TextToSpeech): Boolean {
        for (voice in chineseVoices(engine)) {
            if (!triedVoices.add(voiceKey(voice.name))) continue
            if (engine.setVoice(voice) == TextToSpeech.SUCCESS) {
                voiceName = voice.name
                return true
            }
        }
        return false
    }

    private fun chineseVoices(engine: TextToSpeech): List<Voice> {
        val preferred = listOf(Locale.SIMPLIFIED_CHINESE, Locale.CHINESE)
            .firstOrNull { engine.setLanguage(it) >= TextToSpeech.LANG_AVAILABLE }
            ?.let { engine.voice }
        val others = runCatching { engine.voices }.getOrNull().orEmpty()
            .filter { it.locale.language in MANDARIN && it.locale.country !in CANTONESE_REGIONS }
        return (listOfNotNull(preferred) + others)
            .distinctBy { it.name }
            .sortedBy { voice ->
                val missing = voice.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                when {
                    missing -> 4
                    voice.name == preferred?.name -> 0
                    voice.locale.country in TAIWAN -> 3
                    voice.isNetworkConnectionRequired -> 2
                    else -> 1
                }
            }
    }

    private fun failed(errorCode: Int) {
        note(problemFor(errorCode), errorCode)
        triedVoices += voiceKey(voiceName)
        val engine = tts
        if (engine != null && selectVoice(engine)) {
            if (!issue()) failed(TextToSpeech.ERROR)
            return
        }
        tryNextEngine()
    }

    private fun tryNextEngine() {
        triedEngines += engineName
        val next = tts?.engines.orEmpty().map { it.name }.firstOrNull { it !in triedEngines }
        when {
            active == null -> Unit
            next != null -> connect(next)
            else -> giveUp()
        }
    }

    private fun giveUp() {
        val index = active?.index
        if (index != null && spokeAny && index < items.lastIndex && ++skippedInARow < MAX_SKIPPED_IN_A_ROW) {
            triedVoices.clear()
            triedEngines.clear()
            speakAt(index + 1)
            return
        }
        val failure = firstFailure
        val unavailable = onUnavailable
        state = State.FAILED
        clear()
        unavailable?.invoke()
        if (failure != null) onProblem(failure.problem, failure.detail)
    }

    private fun note(problem: SpeechProblem, code: Int) {
        if (firstFailure == null) firstFailure = Failure(problem, "$engineName, $voiceName, $code")
    }

    private fun forgetFailures() {
        triedVoices.clear()
        triedEngines.clear()
        firstFailure = null
    }

    private fun clear() {
        request++
        active = null
        items = emptyList()
        onIndex = null
        onFinished = null
        onUnavailable = null
    }

    private fun voiceKey(name: String) = "$engineName/$name"

    private fun problemFor(errorCode: Int) = when (errorCode) {
        TextToSpeech.ERROR_NOT_INSTALLED_YET -> SpeechProblem.NO_VOICE
        TextToSpeech.ERROR_NETWORK, TextToSpeech.ERROR_NETWORK_TIMEOUT -> SpeechProblem.NO_NETWORK
        TextToSpeech.ERROR_OUTPUT -> SpeechProblem.NO_OUTPUT
        else -> SpeechProblem.ENGINE_FAILED
    }

    private val progress = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = whenCurrent(utteranceId) { utterance ->
            utterance.index?.let { onIndex?.invoke(it) }
        }

        override fun onDone(utteranceId: String?) = whenCurrent(utteranceId) { finished(it) }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = onError(utteranceId, TextToSpeech.ERROR)

        override fun onError(utteranceId: String?, errorCode: Int) = whenCurrent(utteranceId) { failed(errorCode) }
    }

    private fun whenCurrent(utteranceId: String?, action: (Utterance) -> Unit) {
        main.post {
            val utterance = active
            if (utterance != null && utteranceId == "$request") action(utterance)
        }
    }

    private fun finished(utterance: Utterance) {
        forgetFailures()
        val index = utterance.index
        if (index == null) {
            active = null
            return
        }
        spokeAny = true
        skippedInARow = 0
        if (index < items.lastIndex) {
            speakAt(index + 1)
            return
        }
        val done = onFinished
        clear()
        done?.invoke()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000L
        const val MAX_SKIPPED_IN_A_ROW = 3
        val MANDARIN = setOf("zh", "zho", "chi", "cmn")
        val CANTONESE_REGIONS = setOf("HK", "HKG", "MO", "MAC")
        val TAIWAN = setOf("TW", "TWN")
    }
}
