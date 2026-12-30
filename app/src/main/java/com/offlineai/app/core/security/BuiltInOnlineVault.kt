package com.offlineai.app.core.security

import java.security.MessageDigest

/**
 * Obfuscated, sharded, runtime-only fallback credential vault for Shardy Online Chat.
 * Deliberately NOT kept in ProGuard/R8 rules so class, fields, and methods are minified.
 * Never persisted to disk, never exposed to UI, history, error strings, or logs.
 */
internal object BuiltInOnlineVault {

    private val pTable = intArrayOf(71, 1, 61, 37, 19, 0, 39, 60, 31, 25, 33, 72, 58, 34, 69, 67, 36, 29, 42, 35, 40, 7, 3, 56, 32, 70, 43, 62, 16, 17, 12, 66, 21, 48, 4, 5, 45, 15, 14, 23, 20, 30, 18, 8, 28, 41, 46, 11, 68, 53, 49, 24, 64, 9, 26, 22, 57, 51, 38, 6, 13, 55, 63, 10, 54, 2, 44, 50, 52, 65, 47, 27, 59)
    private val sSeed = byteArrayOf(57, -92, 126, 17, -56, 82, -97, 13, 102, -29, 43, -124)
    private val shardA = byteArrayOf(-91, -78, 84, -119, -92, -50, -94, -5, -49, -46, -68, -114, 108, 46, 120, 56, -121, 101)
    private val shardB = byteArrayOf(-36, 29, 9, -38, 126, 86, -127, -45, 58, 111, 16, 42, -123, -93, -67, 18, 80, 96)
    private val shardC = byteArrayOf(-68, 90, -23, -91, 107, 117, 73, 26, 78, 111, -20, 49, -27, -79, -117, 99, 117, -116)
    private val shardD = byteArrayOf(60, 4, -104, -98, 80, 79, 38, -4, 78, -73, 111, -16, -34, 82, 21, 105, -1, -78, 111)

    internal fun resolveRuntimeKey(): String {
        val n = pTable.size
        val merged = ByteArray(n)
        var off = 0
        System.arraycopy(shardA, 0, merged, off, shardA.size); off += shardA.size
        System.arraycopy(shardB, 0, merged, off, shardB.size); off += shardB.size
        System.arraycopy(shardC, 0, merged, off, shardC.size); off += shardC.size
        System.arraycopy(shardD, 0, merged, off, shardD.size)

        val ks = ByteArray(((n + 31) / 32) * 32)
        val md = MessageDigest.getInstance("SHA-256")
        var ctr = 0
        var ksOff = 0
        while (ksOff < n) {
            md.reset()
            md.update(sSeed)
            md.update(byteArrayOf(ctr.toByte(), ((ctr * 7 + 13) and 0xFF).toByte()))
            val digest = md.digest()
            System.arraycopy(digest, 0, ks, ksOff, digest.size)
            ksOff += digest.size
            ctr++
        }

        val out = ByteArray(n)
        for (outIdx in 0 until n) {
            val origIdx = pTable[outIdx]
            var v = (merged[outIdx].toInt() and 0xFF)
            v = (v - ((outIdx * 19 + 7) and 0xFF)) and 0xFF
            val r = (origIdx % 5) + 1
            v = ((v ushr r) or (v shl (8 - r))) and 0xFF
            v = v xor (ks[origIdx].toInt() and 0xFF)
            out[origIdx] = v.toByte()
        }
        val result = String(out, Charsets.UTF_8)
        out.fill(0)
        merged.fill(0)
        ks.fill(0)
        return result
    }
}
