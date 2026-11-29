package com.splitrupee.data

import android.util.Log
import com.splitrupee.domain.Group
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Keeps all groups in memory and saves them to one JSON file in the app's private storage.
 * The data is small (a few hundred expenses at most), so a single file is plenty.
 */
class Repository(private val file: File) {

    private val _groups = MutableStateFlow(load())
    val groups: StateFlow<List<Group>> = _groups.asStateFlow()

    @Synchronized
    fun update(transform: (List<Group>) -> List<Group>) {
        val updated = transform(_groups.value)
        _groups.value = updated
        save(updated)
    }

    private fun load(): List<Group> = try {
        if (file.exists()) JsonCodec.decodeAll(file.readText()) else emptyList()
    } catch (e: Exception) {
        Log.e("SplitRupee", "Could not read saved data", e)
        // Keep a copy of the unreadable file instead of overwriting it.
        runCatching { file.copyTo(File(file.parentFile, "data-broken-${System.currentTimeMillis()}.json")) }
        emptyList()
    }

    private fun save(groups: List<Group>) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(JsonCodec.encodeAll(groups))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}
