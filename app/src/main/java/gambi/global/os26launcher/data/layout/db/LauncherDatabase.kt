package gambi.global.os26launcher.data.layout.db

import androidx.room.Database
import androidx.room.RoomDatabase

// exportSchema = true: file schema commit vào app/schemas/. Mỗi lần đổi entity là một Migration viết tay (dự án không có test đỡ
// migration, A7). Ngoại lệ duy nhất: v1 -> v2 (CF, 2026-11-17, app chưa phát hành) phá dữ liệu cũ (`DatabaseModule`); từ v2 trở đi không
// được dùng fallbackToDestructiveMigration nữa.
@Database(
    entities = [LauncherItemEntity::class, HomePageEntity::class, AppOverrideEntity::class, WidgetStackEntity::class],
    version = 4,
    exportSchema = true
)
abstract class LauncherDatabase : RoomDatabase() {
    companion object {
        /** TF: cột `offHome` ("Xóa khỏi Màn hình chính" mà không ẩn). Dữ liệu cũ giữ nguyên, cờ mặc định 0. */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_overrides ADD COLUMN offHome INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * SS: bảng `widget_stacks` (trạng thái ngăn xếp widget). Không đụng bảng cũ. Cột không khai DEFAULT vì entity không khai
         * `@ColumnInfo(defaultValue)`: Room so schema sau migration với entity, lệch là ném lỗi lúc mở DB.
         */
        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `widget_stacks` (`stackId` INTEGER NOT NULL, `currentChildId` INTEGER NOT NULL, " +
                        "`smartRotate` INTEGER NOT NULL, `manualAt` INTEGER NOT NULL, PRIMARY KEY(`stackId`))"
                )
            }
        }
    }

    abstract fun launcherItemDao(): LauncherItemDao
    abstract fun homePageDao(): HomePageDao

    // M7: app ẩn. CF (v2): đọc/ghi cột `hidden` của bảng `app_overrides`.
    abstract fun hiddenAppDao(): HiddenAppDao

    // CF (v2): tên riêng (và sau này icon riêng) của từng app.
    abstract fun appOverrideDao(): AppOverrideDao

    // SS (v4): trạng thái ngăn xếp widget.
    abstract fun widgetStackDao(): WidgetStackDao
}
