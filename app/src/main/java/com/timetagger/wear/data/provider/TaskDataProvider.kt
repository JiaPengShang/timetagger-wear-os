package com.timetagger.wear.data.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.timetagger.wear.data.storage.CrossProcessDataReader
import androidx.core.net.toUri

/**
 * ContentProvider data provider
 * Provides current task data for standalone watch face app
 */
class TaskDataProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.timetagger.wear.provider"
        val CONTENT_URI: Uri = "content://$AUTHORITY/current_task".toUri()
        
        const val COLUMN_PRIORITY = "priority"
        const val COLUMN_TAG = "tag"
        const val COLUMN_REST_TIME = "rest_time"
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val context = context ?: return null
        
        // Read current task data
        val dataReader = CrossProcessDataReader(context)
        val currentTask = dataReader.getCurrentTask()
        
        // Build cursor to return data
        val columns = arrayOf(COLUMN_PRIORITY, COLUMN_TAG, COLUMN_REST_TIME)
        val cursor = MatrixCursor(columns)
        
        cursor.addRow(arrayOf(
            currentTask.priority,
            currentTask.tag,
            currentTask.restTime
        ))
        
        return cursor
    }

    override fun getType(uri: Uri): String {
        return "vnd.android.cursor.item/vnd.$AUTHORITY.current_task"
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
