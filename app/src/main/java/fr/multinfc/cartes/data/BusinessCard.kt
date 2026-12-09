package fr.multinfc.cartes.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "business_cards")
data class BusinessCard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    val updatedAt: Long = 0,
) {
    fun toContent(): CardContent = CardContent(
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

fun CardContent.toEntity(id: Long = 0, updatedAt: Long = System.currentTimeMillis()): BusinessCard =
    BusinessCard(
        id = id,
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
        updatedAt = updatedAt,
    )

@Entity(tableName = "received_cards")
data class ReceivedCard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawVCard: String,
    val displayName: String,
    val organization: String,
    val phone: String,
    val email: String,
    val receivedAt: Long,
)
