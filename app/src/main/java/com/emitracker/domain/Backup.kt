package com.emitracker.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Everything the app stores, as one file: every loan (with its paid EMIs and comments) and every
 * person (with their other dues). Written by Export, read back by Import.
 */
@Serializable
data class Backup(
    /** Marks the file as ours, so Import can turn away some other JSON file. */
    val app: String = BACKUP_APP,
    /** Layout of this file; raised only if a later version changes it incompatibly. */
    val format: Int = BACKUP_FORMAT,
    /** The app version that wrote it ("1.4.0"), for information. */
    val appVersion: String = "",
    /** When it was written, in epoch milliseconds. */
    val exportedAt: Long = 0L,
    val loans: List<Loan> = emptyList(),
    val people: List<Person> = emptyList(),
)

const val BACKUP_APP = "EMI Tracker"
const val BACKUP_FORMAT = 1

private val backupJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
}

fun encodeBackup(backup: Backup): String = backupJson.encodeToString(backup)

/** Why a file can't be imported, in words for the user. */
class BackupException(message: String) : Exception(message)

/** Reads a backup file; throws [BackupException] when it isn't one this version can import. */
fun decodeBackup(text: String): Backup {
    val backup = try {
        backupJson.decodeFromString<Backup>(text)
    } catch (e: Exception) {
        throw BackupException("This file isn't an EMI Tracker backup.")
    }
    if (backup.app != BACKUP_APP) throw BackupException("This file isn't an EMI Tracker backup.")
    if (backup.format > BACKUP_FORMAT) {
        throw BackupException("This backup was made by a newer version of EMI Tracker. Update the app, then import it.")
    }
    return backup
}

/** The data after an import, and what the import did, for the confirmation and the result message. */
data class ImportResult(
    val loans: List<Loan>,
    val people: List<Person>,
    val loansAdded: Int,
    val loansReplaced: Int,
    val peopleAdded: Int,
    val peopleReplaced: Int,
)

private fun nameKey(name: String) = cleanPersonName(name).lowercase()

/**
 * Merges [backup] into the existing data. An imported loan or person replaces an existing one with
 * the same id or, failing that, the same name (ignoring case and extra spaces); everything else in
 * the backup is added. Existing data that isn't in the backup is kept as it is.
 *
 * A replaced item keeps its existing id, so loans already attached to a replaced person stay
 * attached to them, and imported loans are re-pointed at the person they now belong to.
 */
fun mergeBackup(existingLoans: List<Loan>, existingPeople: List<Person>, backup: Backup): ImportResult {
    // People first: imported loans need to know which id each imported person ends up with.
    val people = existingPeople.toMutableList()
    val personIdMap = mutableMapOf<String, String>()
    var peopleAdded = 0
    var peopleReplaced = 0
    for (imported in backup.people) {
        val index = people.indexOfFirst { it.id == imported.id }
            .takeIf { it >= 0 } ?: people.indexOfFirst { nameKey(it.name) == nameKey(imported.name) }
        if (index >= 0) {
            val kept = people[index]
            people[index] = imported.copy(id = kept.id, createdAt = kept.createdAt)
            personIdMap[imported.id] = kept.id
            peopleReplaced++
        } else {
            people += imported
            personIdMap[imported.id] = imported.id
            peopleAdded++
        }
    }
    val personIds = people.map { it.id }.toSet()

    val loans = existingLoans.toMutableList()
    var loansAdded = 0
    var loansReplaced = 0
    for (incoming in backup.loans) {
        // Point the loan at its person's id here; drop the link if that person exists nowhere.
        val personId = incoming.personId?.let { personIdMap[it] ?: it }?.takeIf { it in personIds }
        val imported = incoming.copy(personId = personId)
        val index = loans.indexOfFirst { it.id == imported.id }
            .takeIf { it >= 0 } ?: loans.indexOfFirst { nameKey(it.name) == nameKey(imported.name) }
        if (index >= 0) {
            val kept = loans[index]
            loans[index] = imported.copy(id = kept.id, createdAt = kept.createdAt)
            loansReplaced++
        } else {
            loans += imported
            loansAdded++
        }
    }
    return ImportResult(loans, people, loansAdded, loansReplaced, peopleAdded, peopleReplaced)
}
