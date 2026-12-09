package fr.multinfc.cartes.data

import kotlinx.coroutines.flow.Flow

class CardRepository(
    private val dao: CardDao,
    private val store: ActiveCardStore,
) {
    fun observeCards(): Flow<List<BusinessCard>> = dao.observeAll()

    fun observeReceived(): Flow<List<ReceivedCard>> = dao.observeReceived()

    fun observeActiveId(): Flow<Long?> = store.observeId()

    suspend fun get(id: Long): BusinessCard? = dao.get(id)

    suspend fun labels(category: CardCategory): List<String> = dao.labels(category)

    suspend fun save(card: BusinessCard): Long {
        val stored = card.copy(updatedAt = System.currentTimeMillis())
        val id = if (stored.id == 0L) {
            dao.insert(stored)
        } else {
            dao.update(stored)
            stored.id
        }
        if (store.currentId() == id) {
            dao.get(id)?.let(::publish)
        }
        return id
    }

    suspend fun delete(id: Long) {
        dao.deleteById(id)
        if (store.currentId() == id) store.clear()
    }

    suspend fun activate(id: Long): Boolean {
        val card = dao.get(id) ?: return false
        if (!card.toContent().canShare()) return false
        publish(card)
        return true
    }

    suspend fun saveReceived(raw: String) {
        val parsed = VCardCodec.parse(raw)
        val name = parsed.fullName.ifBlank { parsed.organization }.ifBlank { "Carte reçue" }
        dao.insertReceived(
            ReceivedCard(
                rawVCard = raw,
                displayName = name,
                organization = parsed.organization,
                phone = parsed.phone,
                email = parsed.email,
                receivedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteReceived(id: Long) {
        dao.deleteReceived(id)
    }

    suspend fun receivedContent(id: Long): Pair<ParsedVCard, CardContent>? {
        val received = dao.getReceived(id) ?: return null
        val parsed = VCardCodec.parse(received.rawVCard)
        val category = VCardCodec.categoryFromHint(parsed.categoryHint) ?: CardCategory.PERSONAL
        val label = parsed.label.ifBlank { category.nextLabel(dao.labels(category)) }
        return parsed to parsed.toContent(category, label)
    }

    suspend fun importReceived(id: Long, content: CardContent): Long? {
        if (dao.getReceived(id) == null) return null
        return save(content.toEntity())
    }

    private fun publish(card: BusinessCard) {
        val content = card.toContent()
        store.set(card.id, content.toType4File(), content.displayName())
    }
}
