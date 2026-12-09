package fr.multinfc.cartes.data

object VCardCodec {
    fun toVCard(card: CardContent): String {
        val lines = mutableListOf<String>()
        lines += "BEGIN:VCARD"
        lines += "VERSION:3.0"
        lines += "N:${escape(card.lastName)};${escape(card.firstName)};;;"
        val fullName = card.personName().ifBlank {
            card.organization.ifBlank { card.label }
        }
        lines += "FN:${escape(fullName)}"
        if (card.organization.isNotBlank()) lines += "ORG:${escape(card.organization)}"
        if (card.jobTitle.isNotBlank()) lines += "TITLE:${escape(card.jobTitle)}"
        if (card.phone.isNotBlank()) lines += "TEL;TYPE=CELL:${escape(card.phone)}"
        if (card.phone2.isNotBlank()) lines += "TEL;TYPE=VOICE:${escape(card.phone2)}"
        if (card.email.isNotBlank()) lines += "EMAIL;TYPE=INTERNET:${escape(card.email)}"
        if (card.website.isNotBlank()) {
            val url = card.website.trim()
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) {
                url
            } else {
                "https://$url"
            }
            lines += "URL:${escape(normalized)}"
        }
        if (listOf(card.street, card.city, card.postalCode, card.country).any { it.isNotBlank() }) {
            lines += "ADR;TYPE=WORK:;;${escape(card.street)};${escape(card.city)};;${escape(card.postalCode)};${escape(card.country)}"
        }
        if (card.note.isNotBlank()) lines += "NOTE:${escape(card.note)}"
        lines += "CATEGORIES:${escape(card.category.title)}"
        if (card.label.isNotBlank()) lines += "X-MULTINFC-LABEL:${escape(card.label)}"
        lines += "END:VCARD"
        return lines.joinToString("\r\n") { fold(it) } + "\r\n"
    }

    fun parse(raw: String): ParsedVCard {
        val props = mutableListOf<Property>()
        for (line in unfold(raw).lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.equals("BEGIN:VCARD", ignoreCase = true)) continue
            if (trimmed.equals("END:VCARD", ignoreCase = true)) continue
            val separator = trimmed.indexOf(':')
            if (separator <= 0) continue
            val left = trimmed.substring(0, separator)
            val rawName = left.substringBefore(';')
            val name = rawName.substringAfterLast('.').uppercase()
            props += Property(name, trimmed.substring(separator + 1))
        }

        fun raw(name: String): String? = props.firstOrNull { it.name == name }?.rawValue
        fun text(name: String): String = raw(name)?.let(::unescape).orEmpty()
        fun structured(name: String): List<String> {
            val value = raw(name) ?: return emptyList()
            return splitUnescaped(value, ';').map(::unescape)
        }

        val nameParts = structured("N")
        var firstName = nameParts.getOrElse(1) { "" }
        var lastName = nameParts.getOrElse(0) { "" }
        val formatted = text("FN")
        if (firstName.isBlank() && lastName.isBlank() && formatted.isNotBlank()) {
            val bits = formatted.trim().split(Regex("\\s+"), limit = 2)
            firstName = bits.getOrElse(0) { "" }
            lastName = bits.getOrElse(1) { "" }
        }
        val phones = props.filter { it.name == "TEL" }.map { unescape(it.rawValue) }
        val address = structured("ADR")
        return ParsedVCard(
            label = text("X-MULTINFC-LABEL"),
            firstName = firstName,
            lastName = lastName,
            organization = structured("ORG").filter { it.isNotBlank() }.joinToString(" · "),
            jobTitle = text("TITLE"),
            phone = phones.getOrElse(0) { "" },
            phone2 = phones.getOrElse(1) { "" },
            email = text("EMAIL"),
            website = text("URL"),
            street = address.getOrElse(2) { "" },
            city = address.getOrElse(3) { "" },
            postalCode = address.getOrElse(5) { "" },
            country = address.getOrElse(6) { "" },
            note = text("NOTE"),
            categoryHint = text("CATEGORIES"),
            fullName = formatted.ifBlank {
                listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
            },
        )
    }

    fun categoryFromHint(hint: String): CardCategory? = when {
        hint.contains("asso", ignoreCase = true) -> CardCategory.ASSOCIATIVE
        hint.contains("pro", ignoreCase = true) || hint.contains("work", ignoreCase = true) ->
            CardCategory.PROFESSIONAL
        hint.contains("perso", ignoreCase = true) || hint.contains("home", ignoreCase = true) ->
            CardCategory.PERSONAL
        else -> null
    }

    internal fun escape(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .replace(",", "\\,")
            .replace(";", "\\;")

    internal fun unescape(value: String): String {
        val out = StringBuilder()
        var index = 0
        while (index < value.length) {
            if (value[index] == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    'n', 'N' -> out.append('\n')
                    '\\', ',', ';' -> out.append(value[index + 1])
                    else -> out.append(value[index + 1])
                }
                index += 2
            } else {
                out.append(value[index])
                index++
            }
        }
        return out.toString()
    }

    private fun unfold(raw: String): String =
        raw.replace("\r\n", "\n").replace('\r', '\n').replace(Regex("\n[ \t]"), "")

    private fun fold(line: String): String {
        if (line.length <= 75) return line
        val out = StringBuilder()
        var index = 0
        var first = true
        while (index < line.length) {
            val width = if (first) 75 else 74
            val end = minOf(index + width, line.length)
            if (!first) out.append("\r\n ")
            out.append(line, index, end)
            index = end
            first = false
        }
        return out.toString()
    }

    internal fun splitUnescaped(value: String, separator: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (character in value) {
            when {
                escaped -> {
                    current.append('\\').append(character)
                    escaped = false
                }
                character == '\\' -> escaped = true
                character == separator -> {
                    parts += current.toString()
                    current.clear()
                }
                else -> current.append(character)
            }
        }
        if (escaped) current.append('\\')
        parts += current.toString()
        return parts
    }

    private data class Property(val name: String, val rawValue: String)
}

data class ParsedVCard(
    val label: String,
    val firstName: String,
    val lastName: String,
    val organization: String,
    val jobTitle: String,
    val phone: String,
    val phone2: String,
    val email: String,
    val website: String,
    val street: String,
    val postalCode: String,
    val city: String,
    val country: String,
    val note: String,
    val categoryHint: String,
    val fullName: String,
) {
    fun toContent(category: CardCategory, label: String): CardContent = CardContent(
        category = category,
        label = label,
        firstName = firstName,
        lastName = lastName,
        organization = organization,
        jobTitle = jobTitle,
        phone = phone,
        phone2 = phone2,
        email = email,
        website = website,
        street = street,
        postalCode = postalCode,
        city = city,
        country = country,
        note = note,
    )
}
