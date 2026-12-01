package com.akreutz.knitting.data

import android.content.Context

/**
 * The app's database and repositories, one of each per process. Not held by a custom Application class, because
 * Android may start the process without it during a backup or restore.
 */
class DataContainer private constructor(context: Context) {
    private val db = KnittingDatabase.build(context)
    val projects = ProjectRepository(db)
    val counters = CounterRepository(db)

    companion object {
        @Volatile
        private var instance: DataContainer? = null

        fun get(context: Context): DataContainer =
            instance ?: synchronized(this) {
                instance ?: DataContainer(context.applicationContext).also { instance = it }
            }
    }
}
