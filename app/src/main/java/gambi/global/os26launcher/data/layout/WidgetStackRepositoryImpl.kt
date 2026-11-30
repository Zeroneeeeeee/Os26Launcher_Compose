package gambi.global.os26launcher.data.layout

import gambi.global.os26launcher.core.coroutines.IoDispatcher
import gambi.global.os26launcher.data.layout.db.WidgetStackDao
import gambi.global.os26launcher.data.layout.db.WidgetStackEntity
import gambi.global.os26launcher.domain.model.StackState
import gambi.global.os26launcher.domain.repository.WidgetStackRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** SS — [WidgetStackRepository] trên bảng `widget_stacks`. Đọc-sửa-ghi một hàng đi qua [mutex] để hai lần ghi liền nhau không đè nhau. */
@Singleton
class WidgetStackRepositoryImpl @Inject constructor(
    private val dao: WidgetStackDao,
    @IoDispatcher private val io: CoroutineDispatcher
) : WidgetStackRepository {

    private val mutex = Mutex()

    override val states: Flow<Map<Long, StackState>> = dao.observeAll()
        .map { rows -> rows.associate { it.stackId to StackState(it.stackId, it.currentChildId, it.smartRotate, it.manualAt) } }
        .distinctUntilChanged()
        .flowOn(io)

    override suspend fun setCurrent(stackId: Long, childId: Long, manual: Boolean) = update(stackId) { old ->
        old.copy(currentChildId = childId, manualAt = if (manual) System.currentTimeMillis() else old.manualAt)
    }

    override suspend fun setSmartRotate(stackId: Long, enabled: Boolean) = update(stackId) { it.copy(smartRotate = enabled) }

    override suspend fun forget(stackIds: Collection<Long>) {
        if (stackIds.isEmpty()) return
        withContext(io) { mutex.withLock { dao.deleteByIds(stackIds.toList()) } }
    }

    private suspend fun update(stackId: Long, transform: (WidgetStackEntity) -> WidgetStackEntity) {
        withContext(io) {
            mutex.withLock {
                val old = dao.get(stackId) ?: WidgetStackEntity(stackId)
                val new = transform(old)
                if (new != old || dao.get(stackId) == null) dao.upsert(new)
            }
        }
    }
}
