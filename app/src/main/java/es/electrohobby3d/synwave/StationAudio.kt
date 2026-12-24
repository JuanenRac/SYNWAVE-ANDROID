// =============================================================================
// SYNWAVE - StationAudio.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The sound of one station on this phone, read from the server with the session or the token. Only while the page is open.
package es.electrohobby3d.synwave

import es.electrohobby3d.synwave.network.Target
import es.electrohobby3d.synwave.model.*
import es.electrohobby3d.synwave.network.*
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** More than this waiting to be read is dropped, so that the delay does not grow. */
private const val AHEAD_MAX = AUDIO_RATE * FRAME_BYTES * 3 / 2
private const val PIECE = 9_600

class PhonePlayer(private val http: Http) : StationPlayer {
    /** Each start and each stop takes a new number: a thread with an old one ends. */
    private val turn = AtomicInteger()

    override fun start(target: Target, bearer: String, station: Int, ended: (failed: Boolean) -> Unit) {
        val mine = turn.incrementAndGet()
        thread(name = "station-audio") {
            val failed = runCatching {
                val reply = http.stream(target, "/api/stations/$station/listen", bearer) { play(it, mine) }
                reply !is Reply.Got || reply.status != 200
            }.getOrDefault(true)
            if (turn.get() == mine) ended(failed)
        }
    }

    override fun stop() {
        turn.incrementAndGet()
    }

    private fun play(input: InputStream, mine: Int) {
        val format = AudioFormat.Builder().setSampleRate(AUDIO_RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val least = AudioTrack.getMinBufferSize(AUDIO_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(format)
            // A quarter of a second, or what the phone needs when that is more.
            .setBufferSizeInBytes(maxOf(least, AUDIO_RATE * FRAME_BYTES / 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        try {
            track.play()
            val cutter = FrameCutter()
            val piece = ByteArray(PIECE)
            while (turn.get() == mine) {
                val read = input.read(piece)
                if (read < 0) return
                val frames = cutter.cut(piece, read)
                if (input.available() <= AHEAD_MAX && frames.isNotEmpty()) track.write(frames, 0, frames.size)
            }
        } finally {
            track.release()
        }
    }
}
