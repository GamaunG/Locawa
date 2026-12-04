package loyalty.card.wallet.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

/**
 * Single source of truth for cards, codes and photo metadata.
 * Everything is kept in one JSON document written atomically (temp file + rename,
 * previous copy kept as .bak); photo files are cleaned up from the record diff.
 */
class WalletStore(
    context: Context,
    scope: CoroutineScope,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private val dataFile = File(context.filesDir, DATA_FILE)
    private val backupFile = File(context.filesDir, BACKUP_FILE)
    private val mutex = Mutex()
    private val _state = MutableStateFlow<WalletData?>(null)
    val state: StateFlow<WalletData?> = _state.asStateFlow()
    val photos = PhotoFiles(context)

    init {
        scope.launch(Dispatchers.IO) {
            val loaded = load()
            photos.sweep(loaded.photoFileNames())
            _state.value = loaded
        }
    }

    /** Suspends until the initial load finished. */
    suspend fun awaitLoaded(): WalletData = state.first { it != null }!!

    private fun load(): WalletData {
        val fromMain = readData(dataFile)
        if (fromMain != null) return fromMain
        val fromBackup = readData(backupFile)
        if (fromBackup != null) {
            Log.w(TAG, "Main data file unreadable, restored from backup")
            // The in-memory copy is usable even if the disk is full right now;
            // the next successful update rewrites the main file anyway.
            runCatching { writeAtomically(dataFile, json.encodeToString(WalletData.serializer(), fromBackup)) }
                .onFailure { Log.e(TAG, "Could not restore the main data file", it) }
            return fromBackup
        }
        return WalletData()
    }

    private fun readData(file: File): WalletData? {
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString(WalletData.serializer(), file.readText()).sanitized()
        }.onFailure { Log.e(TAG, "Failed to read ${file.name}", it) }.getOrNull()
    }

    private fun writeAtomically(
        target: File,
        text: String,
    ) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(tmp).use {
            it.write(text.toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        if (target.exists()) target.copyTo(backupFile, overwrite = true)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    /**
     * Applies [block] under a lock and persists the result. Returns the set of
     * photo files that are no longer referenced.
     */
    suspend fun update(block: (WalletData) -> WalletData): Set<String> {
        awaitLoaded()
        return mutex.withLock {
            val before = _state.value ?: return emptySet()
            val after = block(before)
            if (after === before) return emptySet()
            withContext(Dispatchers.IO) {
                writeAtomically(dataFile, json.encodeToString(WalletData.serializer(), after))
            }
            _state.value = after
            before.photoFileNames() - after.photoFileNames()
        }
    }

    private suspend fun updateAndClean(block: (WalletData) -> WalletData) {
        val removed = update(block)
        if (removed.isNotEmpty()) withContext(Dispatchers.IO) { removed.forEach(photos::delete) }
    }

    /** Rewrites positions so the list is numbered 0..n-1 in its current order. */
    private fun <T> List<T>.renumbered(index: (T, Int) -> T): List<T> = mapIndexed { i, item -> index(item, i) }

    /** Next free position of a list that may contain gaps. */
    private fun nextIndex(items: List<Card>): Int = (items.maxOfOrNull { it.sortIndex } ?: -1) + 1

    // ---- Cards ----

    suspend fun addCard(
        name: String,
        color: Long,
        folderId: Long? = null,
    ): Long {
        var id = 0L
        update {
            id = it.nextId
            // A folder that vanished meanwhile must not orphan the new card.
            val parent = folderId?.takeIf { fid -> it.card(fid)?.isFolder == true }
            it.copy(
                nextId = id + 1,
                cards =
                    it.cards +
                        Card(
                            id = id,
                            name = name,
                            color = color,
                            folderId = parent,
                            sortIndex = nextIndex(it.itemsIn(parent)),
                            createdAt = System.currentTimeMillis(),
                        ),
            )
        }
        return id
    }

    suspend fun renameCard(
        id: Long,
        name: String,
    ) = update { d -> d.copy(cards = d.cards.map { if (it.id == id) it.copy(name = name) else it }) }

    suspend fun setCardColor(
        id: Long,
        color: Long,
    ) = update { d -> d.copy(cards = d.cards.map { if (it.id == id) it.copy(color = color) else it }) }

    /**
     * Deletes a card, or a folder together with everything inside it. When the
     * card leaves its folder with at most one card remaining, that folder is
     * dissolved the same way [moveCard] does and its last card returns to the
     * root at the folder's position. The dissolved folder id is returned.
     */
    suspend fun deleteCard(id: Long): Long? {
        var dissolved: Long? = null
        updateAndClean { d ->
            val card = d.card(id) ?: return@updateAndClean d
            if (card.isFolder) {
                val removed = setOf(id) + d.cards.filter { it.folderId == id }.map { it.id }
                val withoutFolder =
                    d.copy(
                        cards = d.cards.filter { it.id !in removed },
                        codes = d.codes.filter { it.cardId !in removed },
                        photos = d.photos.filter { it.cardId !in removed },
                    )
                return@updateAndClean withoutFolder
            }
            val byId = d.cards.associateBy { it.id }.toMutableMap()
            byId.remove(id)
            if (card.folderId != null) dissolved = dissolveFolder(byId, card.folderId, excludedId = id)
            d.copy(
                cards = byId.values.toList(),
                codes = d.codes.filter { it.cardId != id },
                photos = d.photos.filter { it.cardId != id },
            )
        }
        return dissolved
    }

    /**
     * Removes a folder that holds at most one card (besides [excludedId]) and puts
     * that card back into the root where the folder was. Root indexes are
     * recomputed because folders and root cards share one order. Returns the
     * dissolved folder id, or null when the folder still has enough cards.
     */
    private fun dissolveFolder(
        byId: MutableMap<Long, Card>,
        folderId: Long,
        excludedId: Long?,
    ): Long? {
        val remaining = byId.values.filter { !it.isFolder && it.folderId == folderId && it.id != excludedId }
        if (remaining.size > 1) return null
        val folder = byId[folderId] ?: return null
        byId.remove(folderId)
        val root =
            byId.values
                .filter { it.isFolder || it.folderId == null }
                .sortedBy { it.sortIndex }
                .toMutableList()
        if (remaining.size == 1) {
            root.add(folder.sortIndex.coerceIn(0, root.size), remaining[0].copy(folderId = null))
        }
        root.renumbered { c, i -> c.copy(sortIndex = i) }.forEach { byId[it.id] = it }
        return folderId
    }

    /** Rewrites sortIndex of all items in [parentId] to follow [orderedIds]. */
    suspend fun reorder(
        parentId: Long?,
        orderedIds: List<Long>,
    ) = update { d ->
        val position = orderedIds.withIndex().associate { it.value to it.index }
        d.copy(
            cards =
                d.cards.map { c ->
                    val inScope = if (c.isFolder) parentId == null else c.folderId == parentId
                    if (inScope && c.id in position) c.copy(sortIndex = position.getValue(c.id)) else c
                },
        )
    }

    /**
     * Moves a card into [targetFolderId] (null = root) at [targetIndex]. When the
     * source folder is left with at most one card it is dissolved and that card
     * returns to the root; the dissolved folder id is returned for navigation.
     */
    suspend fun moveCard(
        cardId: Long,
        targetFolderId: Long?,
        targetIndex: Int,
    ): Long? {
        var dissolved: Long? = null
        updateAndClean { d ->
            val card = d.card(cardId) ?: return@updateAndClean d
            if (card.isFolder || card.folderId == targetFolderId) return@updateAndClean d
            val sourceFolderId = card.folderId
            val byId = d.cards.associateBy { it.id }.toMutableMap()
            val moved = card.copy(folderId = targetFolderId)
            byId[cardId] = moved

            // Root lists mix folders and cards in one index space, so both lists
            // are taken from itemsIn() and renumbered as a whole.
            val target = d.itemsIn(targetFolderId).filter { it.id != cardId }.toMutableList()
            target.add(targetIndex.coerceIn(0, target.size), moved)
            target.renumbered { c, i -> c.copy(sortIndex = i) }.forEach { byId[it.id] = it }

            val source = d.itemsIn(sourceFolderId).filter { it.id != cardId }
            if (sourceFolderId != null && source.size <= 1) {
                dissolved = dissolveFolder(byId, sourceFolderId, excludedId = cardId)
            } else {
                source.renumbered { c, i -> c.copy(sortIndex = i) }.forEach { byId[it.id] = it }
            }
            d.copy(cards = byId.values.toList())
        }
        return dissolved
    }

    /** Creates a folder at the position of [targetId] containing [targetId] and [draggedId]. */
    suspend fun createFolderFromDrag(
        draggedId: Long,
        targetId: Long,
    ): Long? {
        var folderId: Long? = null
        updateAndClean { d ->
            val dragged = d.card(draggedId)
            val target = d.card(targetId)
            if (
                dragged == null ||
                target == null ||
                draggedId == targetId ||
                dragged.isFolder ||
                target.isFolder ||
                dragged.folderId != null ||
                target.folderId != null
            ) {
                return@updateAndClean d
            }
            val id = d.nextId
            folderId = id
            val folder = Card(id = id, isFolder = true, sortIndex = target.sortIndex, createdAt = System.currentTimeMillis())
            d.copy(
                nextId = id + 1,
                cards =
                    d.cards.map { c ->
                        when (c.id) {
                            draggedId -> c.copy(folderId = id, sortIndex = 1)
                            targetId -> c.copy(folderId = id, sortIndex = 0)
                            else -> c
                        }
                    } + folder,
            )
        }
        return folderId
    }

    // ---- Codes ----

    suspend fun addCode(
        cardId: Long,
        content: String,
        format: String,
    ): Long {
        var id = 0L
        update { d ->
            id = d.nextId
            val own = d.codes.filter { it.cardId == cardId }
            d.copy(
                nextId = id + 1,
                codes =
                    d.codes +
                        Code(
                            id = id,
                            cardId = cardId,
                            content = content,
                            format = format,
                            sortIndex = (own.maxOfOrNull { it.sortIndex } ?: -1) + 1,
                            createdAt = System.currentTimeMillis(),
                        ),
            )
        }
        return id
    }

    suspend fun updateCode(
        id: Long,
        content: String,
        format: String,
    ) = update { d -> d.copy(codes = d.codes.map { if (it.id == id) it.copy(content = content, format = format) else it }) }

    suspend fun deleteCode(id: Long) =
        update { d ->
            val code = d.codes.firstOrNull { it.id == id } ?: return@update d
            val rest = d.codes.filter { it.cardId == code.cardId && it.id != id }.renumbered { c, i -> c.copy(sortIndex = i) }
            d.copy(codes = d.codes.filter { it.cardId != code.cardId } + rest)
        }

    suspend fun reorderCodes(
        cardId: Long,
        orderedIds: List<Long>,
    ) = update { d ->
        val position = orderedIds.withIndex().associate { it.value to it.index }
        d.copy(codes = d.codes.map { c -> if (c.cardId == cardId && c.id in position) c.copy(sortIndex = position.getValue(c.id)) else c })
    }

    // ---- Photos ----

    /**
     * Inserts or replaces a photo. Codes previously scanned from this photo are
     * replaced by [scannedCodes] at the position of the first old one; manually
     * created codes are untouched.
     */
    suspend fun savePhoto(
        cardId: Long,
        photoId: Long?,
        file: String,
        original: String,
        edit: PhotoEdit,
        scannedCodes: List<Pair<String, String>>,
    ): Long {
        var id = photoId ?: 0L
        updateAndClean { d ->
            val now = System.currentTimeMillis()
            val existing = d.photos.firstOrNull { it.id == photoId }
            val ownPhotos = d.photos.filter { it.cardId == cardId }
            val oldCodes = d.codes.filter { it.cardId == cardId }.sortedBy { it.sortIndex }
            val firstOld =
                if (existing == null) {
                    oldCodes.size
                } else {
                    oldCodes.indexOfFirst { it.photoId == existing.id }.let { if (it < 0) oldCodes.size else it }
                }
            val kept = oldCodes.filter { existing == null || it.photoId != existing.id }
            val newCodes =
                scannedCodes.mapIndexed { i, (content, format) ->
                    Code(
                        id = d.nextId + i,
                        cardId = cardId,
                        content = content,
                        format = format,
                        photoId = d.nextId,
                        sortIndex = 0,
                        createdAt = now,
                    )
                }
            val split = firstOld.coerceIn(0, kept.size)
            val ordered = (kept.subList(0, split) + newCodes + kept.subList(split, kept.size)).renumbered { c, i -> c.copy(sortIndex = i) }
            val otherCodes = d.codes.filter { it.cardId != cardId }
            val nextId = d.nextId + newCodes.size
            id = existing?.id ?: nextId
            val photo =
                Photo(
                    id = id,
                    cardId = cardId,
                    file = file,
                    original = original,
                    edit = edit,
                    sortIndex = existing?.sortIndex ?: (ownPhotos.maxOfOrNull { it.sortIndex } ?: -1) + 1,
                    createdAt = existing?.createdAt ?: now,
                )
            d.copy(
                nextId = nextId + if (existing == null) 1 else 0,
                codes = otherCodes + ordered.map { c -> if (c.id >= d.nextId) c.copy(photoId = id) else c },
                photos = if (existing == null) d.photos + photo else d.photos.map { if (it.id == id) photo else it },
            )
        }
        return id
    }

    suspend fun deletePhoto(id: Long) =
        updateAndClean { d ->
            val photo = d.photos.firstOrNull { it.id == id } ?: return@updateAndClean d
            val rest = d.photos.filter { it.cardId == photo.cardId && it.id != id }.renumbered { p, i -> p.copy(sortIndex = i) }
            d.copy(
                photos = d.photos.filter { it.cardId != photo.cardId } + rest,
                codes = d.codes.filter { it.photoId != id },
            )
        }

    suspend fun reorderPhotos(
        cardId: Long,
        orderedIds: List<Long>,
    ) = update { d ->
        val position = orderedIds.withIndex().associate { it.value to it.index }
        d.copy(
            photos =
                d.photos.map { p ->
                    if (p.cardId == cardId && p.id in position) p.copy(sortIndex = position.getValue(p.id)) else p
                },
        )
    }

    // ---- Import ----

    /** Inserts records exported from another installation with fresh ids; photo names are already remapped. */
    suspend fun insertImported(
        cards: List<Card>,
        codes: List<Code>,
        photos: List<Photo>,
    ) {
        if (cards.isEmpty()) return
        update { d ->
            val cardIdMap = mutableMapOf<Long, Long>()
            val photoIdMap = mutableMapOf<Long, Long>()
            var next = d.nextId
            val newCards =
                cards.sortedByDescending { it.isFolder }.map { c ->
                    val nid = next++
                    cardIdMap[c.id] = nid
                    c.copy(id = nid, folderId = c.folderId?.let { cardIdMap[it] })
                }
            // A folder whose cards were not selected would be imported empty; skip it.
            val keptCards = newCards.filter { c -> !c.isFolder || newCards.any { !it.isFolder && it.folderId == c.id } }
            val rootBase = nextIndex(d.itemsIn(null))
            var rootIndex = rootBase
            val positioned =
                keptCards
                    .sortedBy { it.sortIndex }
                    .map { c ->
                        when {
                            c.folderId != null -> c
                            // Folders and cards share the root order: number them in sequence.
                            else -> c.copy(sortIndex = rootIndex++)
                        }
                    }
            // Cards inside imported folders keep their relative order, numbered from zero.
            val inFolders = positioned.filter { it.folderId != null }.groupBy { it.folderId }
            val renumbered =
                positioned.map { c ->
                    val group = inFolders[c.folderId] ?: return@map c
                    c.copy(sortIndex = group.indexOfFirst { it.id == c.id })
                }
            val newPhotos =
                photos.filter { it.cardId in cardIdMap }.map { p ->
                    val nid = next++
                    photoIdMap[p.id] = nid
                    val cardId = cardIdMap.getValue(p.cardId)
                    p.copy(id = nid, cardId = cardId, sortIndex = p.sortIndex)
                }
            val newCodes =
                codes.filter { it.cardId in cardIdMap }.map { c ->
                    val nid = next++
                    c.copy(
                        id = nid,
                        cardId = cardIdMap.getValue(c.cardId),
                        photoId = c.photoId?.let { photoIdMap[it] },
                    )
                }
            d.copy(nextId = next, cards = d.cards + renumbered, codes = d.codes + newCodes, photos = d.photos + newPhotos)
        }
    }

    companion object {
        private const val TAG = "WalletStore"
        const val DATA_FILE = "wallet.json"
        const val BACKUP_FILE = "wallet.json.bak"
    }
}
