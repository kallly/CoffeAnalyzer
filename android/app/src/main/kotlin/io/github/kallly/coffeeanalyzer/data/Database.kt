package io.github.kallly.coffeeanalyzer.data

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Matériel et paquets, stockés en JSON : ajouter un champ avec valeur par défaut ne demande pas de migration. */
@Entity(tableName = "doc", primaryKeys = ["kind", "id"])
data class DocRow(
    val kind: String,
    val id: String,
    val json: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** Conservé comme trace de suppression pour la synchronisation. */
    val deleted: Boolean = false,
)

@Entity(tableName = "brew", indices = [Index("finished_at"), Index("machine_id")])
data class BrewRow(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "machine_id") val machineId: String,
    @ColumnInfo(name = "type_id") val typeId: String,
    @ColumnInfo(name = "bean_id") val beanId: String?,
    @ColumnInfo(name = "bean_origin") val beanOrigin: String,
    @ColumnInfo(name = "grinder_id") val grinderId: String?,
    val note: String,
    /** Noms de fichiers séparés par des retours à la ligne. */
    val photos: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "finished_at") val finishedAt: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val step: Int,
    @ColumnInfo(name = "carried_from") val carriedFrom: String?,
    @ColumnInfo(name = "base_brew_id") val baseBrewId: String?,
    @ColumnInfo(name = "varied_criteria") val variedCriteria: String,
    val deleted: Boolean = false,
    val zone: String? = null,
    @ColumnInfo(name = "tasted_at") val tastedAt: Long? = null,
    @ColumnInfo(name = "app_version") val appVersion: String? = null,
)

/** Une ligne par case remplie. Pas de ligne = case vide. */
@Entity(
    tableName = "brew_value",
    primaryKeys = ["brew_id", "criterion"],
    foreignKeys = [ForeignKey(BrewRow::class, ["id"], ["brew_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("criterion")],
)
data class ValueRow(
    @ColumnInfo(name = "brew_id") val brewId: String,
    val criterion: String,
    val value: String,
    val origin: String,
)

data class BrewWithValues(
    @Embedded val brew: BrewRow,
    @Relation(parentColumn = "id", entityColumn = "brew_id") val values: List<ValueRow>,
)

@Dao
abstract class CoffeeDao {
    @Query("SELECT * FROM doc WHERE kind = :kind AND deleted = 0")
    abstract fun docs(kind: String): Flow<List<DocRow>>

    /** Suppressions comprises, pour la synchronisation. */
    @Query("SELECT * FROM doc")
    abstract suspend fun allDocs(): List<DocRow>

    @Transaction
    @Query("SELECT * FROM brew")
    abstract suspend fun allBrews(): List<BrewWithValues>

    @Upsert
    abstract suspend fun saveDoc(doc: DocRow)

    @Transaction
    @Query("SELECT * FROM brew WHERE deleted = 0 ORDER BY started_at DESC")
    abstract fun brews(): Flow<List<BrewWithValues>>

    @Transaction
    @Query("SELECT * FROM brew WHERE id = :id AND deleted = 0")
    abstract suspend fun brew(id: String): BrewWithValues?

    @Transaction
    @Query("SELECT * FROM brew WHERE type_id = :typeId AND finished_at IS NOT NULL AND deleted = 0 ORDER BY (machine_id = :machineId) DESC, finished_at DESC LIMIT 1")
    abstract suspend fun previous(machineId: String, typeId: String): BrewWithValues?

    @Upsert
    abstract suspend fun saveBrewRow(brew: BrewRow)

    @Query("DELETE FROM brew_value WHERE brew_id = :brewId")
    abstract suspend fun clearValues(brewId: String)

    @Upsert
    abstract suspend fun saveValues(values: List<ValueRow>)

    @Query("UPDATE brew SET deleted = 1, updated_at = :now WHERE id = :id")
    abstract suspend fun deleteBrew(id: String, now: Long)

    @Transaction
    open suspend fun saveBrew(brew: BrewRow, values: List<ValueRow>) {
        saveBrewRow(brew)
        clearValues(brew.id)
        saveValues(values)
    }
}

@Database(entities = [DocRow::class, BrewRow::class, ValueRow::class], version = 2, autoMigrations = [AutoMigration(1, 2)])
abstract class CoffeeDatabase : RoomDatabase() {
    abstract fun dao(): CoffeeDao
}
