package com.example.data

/**
 * Encodes alphanumeric text into International Morse Code pulses synchronized with character index.
 */
object MorseEncoder {

    const val UNIT_MS = 180L

    data class Pulse(
        val charIndex: Int,
        val displaySymbol: String,
        val isOn: Boolean,
        val durationUnits: Int
    )

    private val table: Map<Char, String> = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".",
        'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---",
        'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---",
        'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
        'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--",
        'Z' to "--..",
        '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
        '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----."
    )

    fun sanitize(raw: String): String {
        return raw.uppercase()
            .filter { it in table || it == ' ' }
            .take(40)
    }

    fun formatCodeForChar(ch: Char): String {
        val code = table[ch.uppercaseChar()] ?: return ""
        return code.replace('.', '·').replace('-', '—')
    }

    fun encode(raw: String): List<Pulse> {
        val text = sanitize(raw).trim()
        if (text.isEmpty()) return emptyList()

        return buildList {
            text.forEachIndexed { idx, ch ->
                if (ch == ' ') {
                    add(Pulse(idx, " ", isOn = false, durationUnits = 4))
                    return@forEachIndexed
                }
                val pattern = table[ch] ?: return@forEachIndexed
                val pretty = pattern.replace('.', '·').replace('-', '—')
                pattern.forEachIndexed { symIdx, sym ->
                    val units = if (sym == '-') 3 else 1
                    add(Pulse(idx, pretty, isOn = true, durationUnits = units))
                    if (symIdx < pattern.lastIndex) {
                        add(Pulse(idx, pretty, isOn = false, durationUnits = 1))
                    }
                }
                val nextIsSpace = idx < text.lastIndex && text[idx + 1] == ' '
                add(Pulse(idx, pretty, isOn = false, durationUnits = if (nextIsSpace) 3 else 3))
            }
            // Trailing pause before loop restart
            add(Pulse(-1, "", isOn = false, durationUnits = 7))
        }
    }
}
