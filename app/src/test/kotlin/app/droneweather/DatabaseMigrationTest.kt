package app.droneweather

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.droneweather.data.AppDatabase
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** База першої версії, відтворена зі збереженої схеми. */
    private fun createVersion1(name: String) {
        val schema = Json.parseToJsonElement(File("schemas/app.droneweather.data.AppDatabase/1.json").readText())
            .jsonObject.getValue("database").jsonObject
        val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach {
                val table = it.getValue("tableName").jsonPrimitive.content
                db.execSQL(it.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO place (name, latitude, longitude) VALUES ('Поле', 49.8, 24.0)")
            db.version = 1
        }
    }

    @Test
    fun `places survive the update from version 1`() = runBlocking<Unit> {
        createVersion1("old.db")
        val database = Room.databaseBuilder(context, AppDatabase::class.java, "old.db").build()
        val place = database.placeDao().observeAll().first().single()
        assertEquals("Поле", place.name)
        assertEquals(49.8, place.latitude)
        assertEquals("", place.detail)
        database.close()
    }
}
