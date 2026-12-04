package ye.qatledger.data.repository

import kotlinx.coroutines.flow.Flow
import ye.qatledger.data.local.QatDatabase
import ye.qatledger.data.local.entity.AuditLogEntity
import ye.qatledger.domain.model.AuditAction

/**
 * سجل التدقيق: كل إنشاء/تعديل/إلغاء/إقفال/توقيع يُسجَّل هنا.
 * لا يُحذف منه أي سجل أبداً — هذا هو الضمانة المطلوبة في الإعدادات.
 */
class AuditRepository(private val db: QatDatabase) {

    fun observeRecent(): Flow<List<AuditLogEntity>> = db.auditDao().observeRecent()

    fun observeByEntity(entity: String): Flow<List<AuditLogEntity>> = db.auditDao().observeByEntity(entity)

    fun observeCount(): Flow<Int> = db.auditDao().observeCount()

    suspend fun log(
        entity: String,
        entityId: Long?,
        action: AuditAction,
        before: String? = null,
        after: String? = null
    ) {
        db.auditDao().insert(
            AuditLogEntity(
                entity = entity,
                entityId = entityId,
                action = action,
                beforeJson = before,
                afterJson = after,
                createdAt = System.currentTimeMillis()
            )
        )
    }
}
