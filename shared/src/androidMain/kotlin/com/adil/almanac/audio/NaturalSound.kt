package com.adil.almanac.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** The voice is softer than other sound on a phone. */
private const val LOUDER = 1.7f

/**
 * The part with words in it. The voice puts about half a second of silence on both sides, which would
 * leave a hole between two pieces. A short pause stays, as between two sentences.
 */
internal fun spokenPart(samples: FloatArray, rate: Int): IntRange {
    val first = samples.indexOfFirst { abs(it) > 0.01f }
    if (first < 0) return samples.indices
    val last = samples.indexOfLast { abs(it) > 0.01f }
    return (first - rate / 20).coerceAtLeast(0)..(last + rate * 3 / 10).coerceAtMost(samples.lastIndex)
}

/** A WAV file with one channel of 16 bits. Returns its length in milliseconds. */
internal fun writeSound(samples: FloatArray, rate: Int, to: File): Long {
    val part = spokenPart(samples, rate)
    val count = part.last - part.first + 1
    val bytes = ByteBuffer.allocate(44 + count * 2).order(ByteOrder.LITTLE_ENDIAN)
    bytes.put("RIFF".encodeToByteArray()).putInt(36 + count * 2).put("WAVEfmt ".encodeToByteArray())
    bytes.putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
    bytes.put("data".encodeToByteArray()).putInt(count * 2)
    for (i in part) bytes.putShort((samples[i] * LOUDER * 32767).toInt().coerceIn(-32767, 32767).toShort())
    to.writeBytes(bytes.array())
    return count * 1000L / rate
}
