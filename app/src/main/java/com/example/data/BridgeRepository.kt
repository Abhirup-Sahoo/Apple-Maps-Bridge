package com.example.data

import com.example.engine.AppleMapsParseResult
import kotlinx.coroutines.flow.Flow

class BridgeRepository(private val dao: BridgeLinkDao) {

    val recentLinks: Flow<List<BridgeLinkEntity>> = dao.observeRecentLinks()
    val savedLinks: Flow<List<BridgeLinkEntity>> = dao.observeSavedLinks()

    suspend fun recordInspection(result: AppleMapsParseResult) {
        val existing = dao.findByOriginalUrl(result.originalUrl)
        val entity = BridgeLinkEntity.fromParseResult(
            result = result,
            isSaved = existing?.isSaved ?: false,
            existingId = existing?.id ?: 0L
        )
        dao.upsert(entity)
    }

    suspend fun setSaved(result: AppleMapsParseResult, saved: Boolean) {
        val existing = dao.findByOriginalUrl(result.originalUrl)
        if (existing != null) {
            dao.updateSavedState(result.originalUrl, saved, System.currentTimeMillis())
        } else if (saved) {
            dao.upsert(BridgeLinkEntity.fromParseResult(result = result, isSaved = true))
        }
    }

    suspend fun deleteEntry(entity: BridgeLinkEntity) {
        if (entity.isSaved) {
            dao.updateSavedState(entity.originalUrl, false, entity.updatedAt)
        } else {
            dao.deleteById(entity.id)
        }
    }

    suspend fun removeSaved(entity: BridgeLinkEntity) {
        dao.updateSavedState(entity.originalUrl, false, entity.updatedAt)
    }

    suspend fun clearUnsavedRecents() {
        dao.clearUnsavedRecents()
    }
}
