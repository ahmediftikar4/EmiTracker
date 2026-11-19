package com.emitracker.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.core.util.readText
import androidx.core.util.writeText
import com.emitracker.domain.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** The people loans can be attached to, kept in their own small JSON file next to the loans. */
class PeopleRepository(context: Context) {

    private val dir = context.filesDir
    private val file = AtomicFile(File(dir, "people.json"))
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mutex = Mutex()
    private val _people = MutableStateFlow<List<Person>?>(null)

    /** null until the file has been read. */
    val people: StateFlow<List<Person>?> = _people.asStateFlow()

    suspend fun load() {
        mutex.withLock { current() }
    }

    suspend fun add(person: Person) = update { it + person }

    suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    /** Replaces every person (used by Import). */
    suspend fun replaceAll(people: List<Person>) = update { people }

    /** Changes one person; does nothing if they have been deleted. */
    suspend fun updatePerson(id: String, transform: (Person) -> Person) =
        update { list -> list.map { if (it.id == id) transform(it) else it } }

    private suspend fun update(transform: (List<Person>) -> List<Person>) = mutex.withLock {
        val next = transform(current())
        _people.value = next
        withContext(Dispatchers.IO) {
            try {
                file.writeText(json.encodeToString(next))
            } catch (e: Exception) {
                Log.e("PeopleRepository", "Could not save people", e)
            }
        }
    }

    private suspend fun current(): List<Person> {
        _people.value?.let { return it }
        val loaded = withContext(Dispatchers.IO) { readFromDisk() }
        _people.value = loaded
        return loaded
    }

    private fun readFromDisk(): List<Person> {
        if (!file.baseFile.exists()) return emptyList()
        val text = file.readText()
        return try {
            json.decodeFromString<List<Person>>(text)
        } catch (e: Exception) {
            // Keep the unreadable file so the next save can't silently destroy it.
            Log.e("PeopleRepository", "Could not read people.json; keeping a copy", e)
            File(dir, "people.corrupt-${System.currentTimeMillis()}.json").writeText(text)
            emptyList()
        }
    }
}
