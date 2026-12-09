package fr.multinfc.cartes.data

enum class CardCategory(val title: String, val prefix: String) {
    PERSONAL("Personnel", "Perso"),
    PROFESSIONAL("Professionnel", "Pro"),
    ASSOCIATIVE("Associatif", "Asso"),
    ;

    fun nextLabel(existing: Collection<String>): String {
        val used = existing.map { it.trim().lowercase() }.toSet()
        var index = 1
        while ("$prefix $index".lowercase() in used) index++
        return "$prefix $index"
    }
}

data class CardContent(
    val category: CardCategory,
    val label: String,
    val firstName: String = "",
    val lastName: String = "",
    val organization: String = "",
    val jobTitle: String = "",
    val phone: String = "",
    val phone2: String = "",
    val email: String = "",
    val website: String = "",
    val street: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "",
    val note: String = "",
) {
    fun personName(): String =
        listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")

    fun displayName(): String =
        personName().ifBlank { organization.ifBlank { label.ifBlank { "Sans nom" } } }

    fun roleLine(): String =
        listOf(jobTitle, organization).filter { it.isNotBlank() }.joinToString(" · ")

    fun contactLine(): String =
        listOf(phone, email).filter { it.isNotBlank() }.joinToString(" · ")

    fun addressLine(): String =
        listOf(street, postalCode, city, country).filter { it.isNotBlank() }.joinToString(", ")

    fun canShare(): Boolean =
        listOf(firstName, lastName, organization, phone, phone2, email).any { it.isNotBlank() }
}
