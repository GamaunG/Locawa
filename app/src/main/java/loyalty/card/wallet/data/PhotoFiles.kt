package loyalty.card.wallet.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Photo files live in their own directory; the wallet keeps file names only. */
class PhotoFiles(
    val dir: File,
    create: Boolean = true,
) {
    init {
        if (create) dir.mkdirs()
    }

    constructor(context: Context) : this(File(context.filesDir, DIR), create = true)

    fun newName(): String = "p-${UUID.randomUUID()}.jpg"

    fun file(name: String): File = File(dir, name)

    fun delete(name: String) {
        if (name.isNotBlank()) file(name).delete()
    }

    /** Deletes files no longer referenced by any photo record. */
    suspend fun sweep(referenced: Set<String>) =
        withContext(Dispatchers.IO) {
            dir.listFiles()?.forEach { f -> if (f.isFile && f.name !in referenced) f.delete() }
        }

    companion object {
        const val DIR = "photos"
    }
}
