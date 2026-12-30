package com.minhtu.myfamily.config

/**
 * Strips single-line and block comments from JSONC text using a small
 * character state machine so strings containing URLs, regex escapes (`\\s`),
 * or comment-like sequences remain untouched.
 */
object JsoncUtils {

    fun stripComments(input: String): String {
        val out = StringBuilder(input.length)
        var i = 0
        val n = input.length
        var inString = false
        var inLineComment = false
        var inBlockComment = false
        var escaped = false

        while (i < n) {
            val c = input[i]
            val next = if (i + 1 < n) input[i + 1] else '\u0000'

            when {
                inLineComment -> {
                    if (c == '\n') {
                        inLineComment = false
                        out.append(c)
                    } else if (c == '\r') {
                        inLineComment = false
                        out.append(c)
                        if (next == '\n') {
                            out.append(next)
                            i++
                        }
                    }
                }
                inBlockComment -> {
                    if (c == '*' && next == '/') {
                        inBlockComment = false
                        i++
                    } else if (c == '\n' || c == '\r') {
                        out.append(c)
                    }
                }
                inString -> {
                    out.append(c)
                    if (escaped) {
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == '"') {
                        inString = false
                    }
                }
                else -> {
                    if (c == '/' && next == '/') {
                        inLineComment = true
                        i++
                    } else if (c == '/' && next == '*') {
                        inBlockComment = true
                        i++
                    } else {
                        if (c == '"') inString = true
                        out.append(c)
                    }
                }
            }
            i++
        }
        return out.toString()
    }
}
