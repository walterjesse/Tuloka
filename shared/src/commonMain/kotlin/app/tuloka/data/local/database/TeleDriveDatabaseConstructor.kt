package app.tuloka.data.local.database

import androidx.room.RoomDatabaseConstructor

@Suppress("KotlinNoActualForExpect")
expect object TulokaDatabaseConstructor : RoomDatabaseConstructor<TulokaDatabase> {
    override fun initialize(): TulokaDatabase
}
