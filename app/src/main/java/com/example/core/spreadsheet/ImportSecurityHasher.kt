package com.example.core.spreadsheet

import java.security.MessageDigest

object ImportSecurityHasher {
    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    fun buildActivationTicketKey(studentNumber: String, activationCode: String): String {
        return sha256Hex("${normalizeStudentNumber(studentNumber)}:${activationCode.trim()}")
    }

    fun hashActivationCode(activationCode: String): String {
        val clean = activationCode.trim()
        return if (clean.isEmpty()) "" else sha256Hex(clean)
    }

    fun normalizeStudentNumber(raw: String): String {
        return normalizeDigits(raw).trim().uppercase()
    }

    fun normalizeDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
