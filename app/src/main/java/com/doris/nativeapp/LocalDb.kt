package com.doris.nativeapp

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.io.FileOutputStream

class LocalDb private constructor(private val appContext: Context) : SQLiteOpenHelper(appContext, DB_NAME, null, DB_VERSION) {
    companion object {
        private const val DB_NAME = "doris.db"
        private const val DB_VERSION = 1
        @Volatile private var instance: LocalDb? = null
        fun get(context: Context): LocalDb = instance ?: synchronized(this) {
            instance ?: LocalDb(context.applicationContext).also { instance = it }
        }
    }

    init { copySeedIfNeeded(appContext) }

    private fun copySeedIfNeeded(context: Context) {
        val target = context.getDatabasePath(DB_NAME)
        if (target.exists()) return
        target.parentFile?.mkdirs()
        context.assets.open("doris_seed.db").use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        }
    }

    override fun onCreate(db: SQLiteDatabase) { /* La base original se copia como asset. */ }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Las migraciones se agregan de forma incremental; nunca se elimina la base del usuario.
    }

    fun tables(): List<String> = readableDatabase.rawQuery(
        "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name", null
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    fun count(table: String): Int {
        require(table in tables())
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM \"$table\"", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    }

    fun rows(table: String, limit: Int = 100): List<Map<String, String>> {
        require(table in tables())
        val db = readableDatabase
        val cols = db.rawQuery("PRAGMA table_info(\"$table\")", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(1)) }
        }
        if (cols.isEmpty()) return emptyList()
        return db.rawQuery("SELECT * FROM \"$table\" LIMIT ?", arrayOf(limit.toString())).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val row = linkedMapOf<String, String>()
                    cols.forEachIndexed { i, name -> row[name] = if (c.isNull(i)) "" else c.getString(i) }
                    add(row)
                }
            }
        }
    }

    fun integrityCheck(): String = readableDatabase.rawQuery("PRAGMA integrity_check", null).use {
        if (it.moveToFirst()) it.getString(0) else "sin resultado"
    }

    fun databaseFile(): File = appContext.getDatabasePath(DB_NAME)
}
