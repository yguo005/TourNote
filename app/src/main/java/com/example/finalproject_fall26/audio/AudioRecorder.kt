package com.example.finalproject_fall26.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
/** Thin wrapper around Android's MediaRecorder: records the microphone into an AAC file. */
class AudioRecorder(private val context: Context) {

    //MediaRecorder: Android's built-in audio recorder;
    // The calls must happen in this order: source → format → encoder → file → prepare() → start().
    private var recorder: MediaRecorder? = null

    fun start(outputFile: File) {
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
        r.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)          // record from the microphone
            setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)   // .aac file, which Gemini accepts as "audio/aac"
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16000)                            // 16 kHz is plenty for speech
            setAudioEncodingBitRate(64000)                         // small files: about 0.5 MB per minute
            setOutputFile(outputFile.absolutePath)
            prepare()
            start()
        }
        recorder = r
    }

    fun pause() { recorder?.pause() }
    fun resume() { recorder?.resume() }

    /** Stops and releases the recorder. Returns false if nothing usable was recorded. */
    fun stop(): Boolean {
        val r = recorder ?: return false
        recorder = null
        return try {
            r.stop()
            true
        } catch (e: RuntimeException) {
            false            // stop() throws if you stop right after starting (no audio data yet)
        } finally {
            r.release()      // always free the microphone
        }
    }
}