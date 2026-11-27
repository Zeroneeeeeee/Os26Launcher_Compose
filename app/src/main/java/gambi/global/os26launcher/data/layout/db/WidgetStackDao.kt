package gambi.global.os26launcher.data.layout.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** SS — bảng `widget_stacks` (xem [WidgetStackEntity]). */
@Dao
interface WidgetStackDao {
    @Query("SELECT * FROM widget_stacks")
    fun observeAll(): Flow<List<WidgetStackEntity>>

    @Query("SELECT * FROM widget_stacks WHERE stackId = :stackId")
    suspend fun get(stackId: Long): WidgetStackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WidgetStackEntity)

    @Query("DELETE FROM widget_stacks WHERE stackId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
