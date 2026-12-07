package loyalty.card.wallet.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Zip archive layout:
 * ```
 * manifest.json   format marker, schema version, app version
 * settings.json   optional settings
 * wallet.json     optional cards / codes / photos metadata
 * photos/<id>.jpg, originals/<id>.jpg   photo files referenced by wallet.json
 * ```
 */
object Backup {
    const val FORMAT = "locawa-backup"
    private const val MANIFEST = "manifest.json"
    private const val SETTINGS = "settings.json"
    private const val WALLET = "wallet.json"
    private const val PHOTOS_DIR = "photos/"
    private const val ORIGINALS_DIR = "originals/"

    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }

    @Serializable
    data class Manifest(
        val format: String = FORMAT,
        val schemaVersion: Int = SCHEMA_VERSION,
        val appVersion: String = "",
        val createdAt: Long = 0L,
        val hasSettings: Boolean = false,
        val hasData: Boolean = false,
    )

    @Serializable
    data class WalletExport(
        val cards: List<Card> = emptyList(),
        val codes: List<Code> = emptyList(),
        val photos: List<Photo> = emptyList(),
    )

    /** What the user may pick from an archive before importing. */
    data class ArchiveInfo(
        val schemaVersion: Int,
        val hasSettings: Boolean,
        val cards: List<Card>,
        val coverPhotos: List<Photo> = emptyList(),
        val previewDir: File? = null,
        val unsupportedSchema: Boolean,
    )

    data class ExportScope(
        val settings: Boolean,
        /** null = everything; otherwise these cards, their parent folders and everything inside selected folders. */
        val cardIds: Set<Long>?,
    )

    class ImportPayload internal constructor(
        val settings: SettingsJson?,
        val cards: List<Card>,
        val codes: List<Code>,
        val photos: List<Photo>,
        /** Archive entry name -> extracted temp file. */
        val files: Map<String, File>,
        private val tempDir: File?,
    ) {
        fun cleanup() {
            tempDir?.deleteRecursively()
        }
    }

    fun inspect(
        archive: File,
        previewDir: File? = null,
    ): ArchiveInfo? {
        val manifest = readEntry(archive, MANIFEST) ?: return null
        val m = runCatching { json.decodeFromString(Manifest.serializer(), manifest) }.getOrNull() ?: return null
        if (m.format != FORMAT) return null
        val unsupported = m.schemaVersion > SCHEMA_VERSION
        val wallet =
            if (unsupported) {
                null
            } else {
                readEntry(archive, WALLET)?.let { runCatching { json.decodeFromString(WalletExport.serializer(), it) }.getOrNull() }
            }
        val coverPhotos =
            wallet
                ?.photos
                ?.groupBy { it.cardId }
                ?.mapNotNull { (_, list) -> list.minByOrNull { it.sortIndex } }
                .orEmpty()
        var activePreviewDir: File? = null
        val extractedCovers = mutableListOf<Photo>()
        if (!unsupported && previewDir != null && coverPhotos.isNotEmpty()) {
            val byEntry = coverPhotos.associateBy { PHOTOS_DIR + "${it.id}.jpg" }
            try {
                ZipInputStream(FileInputStream(archive).buffered()).use { zip ->
                    var entry: ZipEntry? = zip.nextEntry
                    while (entry != null) {
                        val photo = if (!entry.isDirectory) byEntry[entry.name] else null
                        if (photo != null) {
                            if (activePreviewDir == null) {
                                previewDir.mkdirs()
                                activePreviewDir = previewDir
                            }
                            val fileName = "${photo.id}.jpg"
                            File(previewDir, fileName).outputStream().use { zip.copyTo(it) }
                            extractedCovers += photo.copy(file = fileName)
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } catch (e: Exception) {
                previewDir.deleteRecursively()
                throw e
            }
        }
        return ArchiveInfo(
            schemaVersion = m.schemaVersion,
            hasSettings = m.hasSettings,
            cards = wallet?.cards?.sortedWith(compareBy({ it.isFolder }, { it.sortIndex })) ?: emptyList(),
            coverPhotos = extractedCovers,
            previewDir = activePreviewDir,
            unsupportedSchema = unsupported,
        )
    }

    fun export(
        appVersion: String,
        out: File,
        scope: ExportScope,
        settings: SettingsJson?,
        data: WalletData,
        photoFiles: PhotoFiles,
    ) {
        var export = WalletExport(data.cards, data.codes, data.photos)
        scope.cardIds?.let { selected ->
            // Selecting a folder explicitly exports it with all of its cards.
            val explicitFolderCards =
                data.cards
                    .filter { !it.isFolder && it.folderId in selected }
                    .map { it.id }
                    .toSet()
            val selectedCards = (selected + explicitFolderCards).filter { data.card(it)?.isFolder == false }.toSet()
            // Keep a folder only when at least two of its cards are exported;
            // a single selected card becomes a standalone root card instead of a 1-card folder.
            val folderIds =
                data.cards
                    .filter { it.id in selectedCards && it.folderId != null }
                    .groupBy { it.folderId!! }
                    .filterValues { it.size >= 2 }
                    .keys
            val cardIds = selectedCards + folderIds
            val photoIds =
                data.photos
                    .filter { it.cardId in cardIds }
                    .map { it.id }
                    .toSet()
            export =
                WalletExport(
                    cards =
                        data.cards
                            .filter { it.id in cardIds }
                            .map { c -> if (!c.isFolder && c.folderId != null && c.folderId !in folderIds) c.copy(folderId = null) else c },
                    codes = data.codes.filter { it.cardId in cardIds && (it.photoId == null || it.photoId in photoIds) },
                    photos = data.photos.filter { it.id in photoIds },
                )
        }
        FileOutputStream(out).use { fos ->
            ZipOutputStream(fos).use { zip ->
                val manifest =
                    Manifest(
                        appVersion = appVersion,
                        createdAt = System.currentTimeMillis(),
                        hasSettings = scope.settings && settings != null,
                        hasData = true,
                    )
                zip.writeEntry(MANIFEST, json.encodeToString(Manifest.serializer(), manifest))
                if (scope.settings && settings != null) {
                    zip.writeEntry(SETTINGS, json.encodeToString(SettingsJson.serializer(), settings))
                }
                zip.writeEntry(WALLET, json.encodeToString(WalletExport.serializer(), export))
                export.photos.forEach { p ->
                    zip.writeFileIfPresent(photoFiles.file(p.file), PHOTOS_DIR + "${p.id}.jpg")
                    p.original?.let { zip.writeFileIfPresent(photoFiles.file(it), ORIGINALS_DIR + "${p.id}.jpg") }
                }
            }
        }
    }

    private fun ZipOutputStream.writeEntry(
        name: String,
        text: String,
    ) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun ZipOutputStream.writeFileIfPresent(
        file: File,
        name: String,
    ) {
        if (!file.exists()) return
        putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(this) }
        closeEntry()
    }

    /**
     * Extracts the chosen parts of an archive. Photo files are unpacked to a temp
     * directory and referenced by [ImportPayload.files]; the caller moves them
     * into the photos directory under fresh names and calls [ImportPayload.cleanup].
     */
    fun read(
        context: Context,
        archive: File,
        includeSettings: Boolean,
        cardIds: Set<Long>?,
    ): ImportPayload {
        val settings =
            if (includeSettings) {
                readEntry(archive, SETTINGS)?.let { json.decodeFromString(SettingsJson.serializer(), it) }
            } else {
                null
            }
        val wallet =
            readEntry(archive, WALLET)?.let { json.decodeFromString(WalletExport.serializer(), it) } ?: WalletExport()
        val selected = cardIds ?: wallet.cards.map { it.id }.toSet()
        val photoIds =
            wallet.photos
                .filter { it.cardId in selected }
                .map { it.id }
                .toSet()
        val cards = wallet.cards.filter { it.id in selected }
        val codes = wallet.codes.filter { it.cardId in selected && (it.photoId == null || it.photoId in photoIds) }
        val photos = wallet.photos.filter { it.id in photoIds }
        val tempDir = File(context.cacheDir, "import-${System.currentTimeMillis()}").apply { mkdirs() }
        val files = mutableMapOf<String, File>()
        try {
            if (photos.isNotEmpty()) {
                ZipInputStream(FileInputStream(archive).buffered()).use { zip ->
                    var entry: ZipEntry? = zip.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory && (name.startsWith(PHOTOS_DIR) || name.startsWith(ORIGINALS_DIR))) {
                            val target = File(tempDir, name.replace('/', '_'))
                            target.outputStream().use { zip.copyTo(it) }
                            files[name] = target
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }
        } catch (e: Exception) {
            // A damaged archive must not leave extracted files behind.
            tempDir.deleteRecursively()
            throw e
        }
        return ImportPayload(settings, cards, codes, photos, files, tempDir)
    }

    /** Copies extracted files into the photos directory under fresh names. */
    suspend fun stagePhotos(
        payload: ImportPayload,
        photoFiles: PhotoFiles,
    ): List<Photo> =
        withContext(Dispatchers.IO) {
            payload.photos.map { p ->
                val baked = photoFiles.newName()
                payload.files[PHOTOS_DIR + "${p.id}.jpg"]?.copyTo(photoFiles.file(baked), overwrite = true)
                val originalEntry = payload.files[ORIGINALS_DIR + "${p.id}.jpg"]
                val original =
                    if (originalEntry != null) {
                        photoFiles.newName().also { originalEntry.copyTo(photoFiles.file(it), overwrite = true) }
                    } else {
                        null
                    }
                p.copy(file = baked, original = original)
            }
        }

    private fun readEntry(
        archive: File,
        name: String,
    ): String? {
        ZipInputStream(FileInputStream(archive).buffered()).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name == name) return zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return null
    }
}
