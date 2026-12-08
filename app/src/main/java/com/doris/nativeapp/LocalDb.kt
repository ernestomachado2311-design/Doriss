
package com.doris.nativeapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class FamilyOption(
    val id: Int,
    val name: String,
    val groupId: Int
)

data class SectionOption(
    val id: Int,
    val name: String
)

data class InventoryItem(
    val articleId: Int,
    val code: Int,
    val description: String,
    val unit: String,
    val familyId: Int,
    val familyName: String,
    val groupName: String,
    val sectionId: Int,
    val sectionName: String,
    val quantity: Int,
    val price: Double
)

class LocalDb private constructor(
    private val appContext: Context
) : SQLiteOpenHelper(appContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "doris.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: LocalDb? = null

        fun get(context: Context): LocalDb =
            instance ?: synchronized(this) {
                instance ?: LocalDb(context.applicationContext)
                    .also { instance = it }
            }
    }

    init {
        copySeedIfNeeded(appContext)
    }

    private fun copySeedIfNeeded(context: Context) {
        val target = context.getDatabasePath(DB_NAME)

        if (target.exists()) return

        target.parentFile?.mkdirs()

        context.assets.open("doris_seed.db").use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output)
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        // La base original se copia como asset.
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // No borrar los datos existentes.
    }

    private fun now(): String =
        SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale.US
        ).format(Date())

    fun tables(): List<String> =
        readableDatabase.rawQuery(
            """
            SELECT name FROM sqlite_master
            WHERE type='table'
            AND name NOT LIKE 'sqlite_%'
            ORDER BY name
            """.trimIndent(),
            null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(c.getString(0))
                }
            }
        }

    fun count(table: String): Int {
        require(table in tables())

        return readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM \"$table\"",
            null
        ).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun rows(table: String, limit: Int = 100): List<Map<String, String>> {
        require(table in tables())

        val db = readableDatabase

        val columns = db.rawQuery(
            "PRAGMA table_info(\"$table\")",
            null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(c.getString(1))
                }
            }
        }

        if (columns.isEmpty()) return emptyList()

        return db.rawQuery(
            "SELECT * FROM \"$table\" LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val row = linkedMapOf<String, String>()

                    columns.forEachIndexed { index, name ->
                        row[name] =
                            if (c.isNull(index)) ""
                            else c.getString(index)
                    }

                    add(row)
                }
            }
        }
    }

    fun families(): List<FamilyOption> =
        readableDatabase.rawQuery(
            """
            SELECT id, nombre, grupo_id
            FROM familia
            WHERE activa = 1
            ORDER BY nombre
            """.trimIndent(),
            null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        FamilyOption(
                            c.getInt(0),
                            c.getString(1),
                            c.getInt(2)
                        )
                    )
                }
            }
        }

    fun sections(): List<SectionOption> =
        readableDatabase.rawQuery(
            """
            SELECT id, nombre
            FROM seccion
            WHERE activa = 1
            ORDER BY nombre
            """.trimIndent(),
            null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        SectionOption(
                            c.getInt(0),
                            c.getString(1)
                        )
                    )
                }
            }
        }

    fun inventoryRows(search: String = ""): List<InventoryItem> {
        val term = "%$search%"

        val sql = """
            SELECT
                a.ida,
                a.codigo,
                a.descripcion,
                COALESCE(a.unidadmedida, ''),
                COALESCE(a.familia_id, 0),
                COALESCE(f.nombre, ''),
                COALESCE(g.nombre, ''),
                COALESCE(i.seccion_id, 0),
                COALESCE(s.nombre, 'Sin asignar'),
                COALESCE(i.existencia, 0),
                COALESCE(i.precio, a.precio_venta, 0)
            FROM articulo a
            LEFT JOIN familia f
                ON f.id = a.familia_id
            LEFT JOIN grupo g
                ON g.id = a.grupo_id
            LEFT JOIN inventario i
                ON i.idarti = a.ida
            LEFT JOIN seccion s
                ON s.id = i.seccion_id
            WHERE a.activo = 1
              AND (
                a.descripcion LIKE ?
                OR CAST(a.codigo AS TEXT) LIKE ?
              )
            ORDER BY a.descripcion, s.nombre
        """.trimIndent()

        return readableDatabase.rawQuery(
            sql,
            arrayOf(term, term)
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        InventoryItem(
                            articleId = c.getInt(0),
                            code = c.getInt(1),
                            description = c.getString(2),
                            unit = c.getString(3),
                            familyId = c.getInt(4),
                            familyName = c.getString(5),
                            groupName = c.getString(6),
                            sectionId = c.getInt(7),
                            sectionName = c.getString(8),
                            quantity = c.getInt(9),
                            price = c.getDouble(10)
                        )
                    )
                }
            }
        }
    }

    fun saveArticle(
        articleId: Int?,
        code: Int,
        description: String,
        unit: String,
        familyId: Int
    ) {
        require(code > 0) {
            "El código debe ser mayor que cero."
        }

        require(description.isNotBlank()) {
            "La descripción es obligatoria."
        }

        val db = writableDatabase

        val duplicate = db.rawQuery(
            """
            SELECT COUNT(*) FROM articulo
            WHERE codigo = ?
            AND (? IS NULL OR ida != ?)
            """.trimIndent(),
            arrayOf(
                code.toString(),
                articleId?.toString(),
                articleId?.toString()
            )
        ).use { c ->
            c.moveToFirst()
            c.getInt(0) > 0
        }

        require(!duplicate) {
            "Ya existe un artículo con ese código."
        }

        val groupId = db.rawQuery(
            "SELECT grupo_id FROM familia WHERE id = ?",
            arrayOf(familyId.toString())
        ).use { c ->
            if (c.moveToFirst()) c.getInt(0)
            else throw IllegalArgumentException(
                "Selecciona una familia válida."
            )
        }

        val values = ContentValues().apply {
            put("codigo", code)
            put("descripcion", description.trim())
            put("unidadmedida", unit.trim())
            put("familia_id", familyId)
            put("grupo_id", groupId)
            put("activo", 1)
            put("fecha_actualizacion", now())
        }

        if (articleId == null) {
            values.put("uuid", UUID.randomUUID().toString())
            values.put("fecha_creacion", now())

            db.insertOrThrow(
                "articulo",
                null,
                values
            )
        } else {
            db.update(
                "articulo",
                values,
                "ida = ?",
                arrayOf(articleId.toString())
            )
        }
    }

    fun saveStock(
        articleId: Int,
        sectionId: Int,
        quantity: Int,
        price: Double
    ) {
        require(quantity >= 0) {
            "La existencia no puede ser negativa."
        }

        require(price >= 0.0) {
            "El precio no puede ser negativo."
        }

        val db = writableDatabase

        db.beginTransaction()

        try {
            var inventoryId: Int? = null
            var oldQuantity = 0
            var oldPrice = 0.0

            db.rawQuery(
                """
                SELECT idi, existencia, precio
                FROM inventario
                WHERE idarti = ? AND seccion_id = ?
                ORDER BY idi LIMIT 1
                """.trimIndent(),
                arrayOf(
                    articleId.toString(),
                    sectionId.toString()
                )
            ).use { c ->
                if (c.moveToFirst()) {
                    inventoryId = c.getInt(0)
                    oldQuantity = c.getInt(1)
                    oldPrice = c.getDouble(2)
                }
            }

            val stock = ContentValues().apply {
                put("idarti", articleId)
                put("seccion_id", sectionId)
                put("existencia", quantity)
                put("precio", price)
                put("saldo", quantity * price)
            }

            if (inventoryId == null) {
                db.insertOrThrow(
                    "inventario",
                    null,
                    stock
                )
            } else {
                db.update(
                    "inventario",
                    stock,
                    "idi = ?",
                    arrayOf(inventoryId.toString())
                )
            }

            if (oldQuantity != quantity || oldPrice != price) {
                val movement = ContentValues().apply {
                    put("uuid", UUID.randomUUID().toString())
                    put("idarti", articleId)
                    put("tipo_movimiento", "AJUSTE")
                    put("seccion_origen_id", sectionId)
                    put("seccion_destino_id", sectionId)
                    put(
                        "cantidad",
                        kotlin.math.abs(quantity - oldQuantity)
                    )
                    put("existencia_anterior", oldQuantity)
                    put("existencia_nueva", quantity)
                    put("precio_anterior", oldPrice)
                    put("precio_nuevo", price)
                    put("fecha", now())
                    put("usuario", "local")
                    put(
                        "observaciones",
                        "Ajuste desde módulo Inventario"
                    )
                }

                db.insert(
                    "movimientos_inventario",
                    null,
                    movement
                )
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun integrityCheck(): String =
        readableDatabase.rawQuery(
            "PRAGMA integrity_check",
            null
        ).use { c ->
            if (c.moveToFirst()) c.getString(0)
            else "sin resultado"
        }

    fun databaseFile(): File =
        appContext.getDatabasePath(DB_NAME)
}
