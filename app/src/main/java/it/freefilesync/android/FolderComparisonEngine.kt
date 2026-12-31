package it.freefilesync.android

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class DifferenceKind {
    SOURCE_ONLY,
    DESTINATION_ONLY,
    DIFFERENT,
    IDENTICAL
}

internal data class FileMetadata(val size: Long, val modified: Long)

internal fun classifyDifference(
    source: FileMetadata?,
    destination: FileMetadata?
): DifferenceKind = when {
    source == null -> DifferenceKind.DESTINATION_ONLY
    destination == null -> DifferenceKind.SOURCE_ONLY
    source.size != destination.size -> DifferenceKind.DIFFERENT
    source.modified <= 0L || destination.modified <= 0L -> DifferenceKind.IDENTICAL
    kotlin.math.abs(source.modified - destination.modified) <= 2_000L -> DifferenceKind.IDENTICAL
    else -> DifferenceKind.DIFFERENT
}

internal data class ComparedFile(
    val relativePath: String,
    val kind: DifferenceKind,
    val sourceSize: Long?,
    val destinationSize: Long?
)

internal data class FolderComparison(
    val files: List<ComparedFile>,
    val sourceFileCount: Int,
    val destinationFileCount: Int
) {
    val sourceOnlyCount: Int get() = files.count { it.kind == DifferenceKind.SOURCE_ONLY }
    val destinationOnlyCount: Int get() = files.count { it.kind == DifferenceKind.DESTINATION_ONLY }
    val differentCount: Int get() = files.count { it.kind == DifferenceKind.DIFFERENT }
    val identicalCount: Int get() = files.count { it.kind == DifferenceKind.IDENTICAL }
}

/**
 * First Android comparison pass: recursive relative-path matching using file size
 * and modification time. It is read-only and never creates, changes or deletes files.
 */
internal object FolderComparisonEngine {
    suspend fun compare(
        context: Context,
        sourceUri: Uri,
        destinationUri: Uri
    ): FolderComparison = withContext(Dispatchers.IO) {
        val sourceRoot = DocumentFile.fromTreeUri(context, sourceUri)
            ?: error("La cartella sorgente non è disponibile.")
        val destinationRoot = DocumentFile.fromTreeUri(context, destinationUri)
            ?: error("La cartella destinazione non è disponibile.")

        check(sourceRoot.canRead()) { "La cartella sorgente non è leggibile." }
        check(destinationRoot.canRead()) { "La cartella destinazione non è leggibile." }

        val sourceFiles = linkedMapOf<String, DocumentFile>()
        val destinationFiles = linkedMapOf<String, DocumentFile>()
        collectFiles(sourceRoot, "", sourceFiles)
        collectFiles(destinationRoot, "", destinationFiles)

        val allPaths = (sourceFiles.keys + destinationFiles.keys).toSortedSet()
        val compared = allPaths.map { path ->
            val source = sourceFiles[path]
            val destination = destinationFiles[path]
            val kind = classifyDifference(
                source?.let { FileMetadata(it.length(), it.lastModified()) },
                destination?.let { FileMetadata(it.length(), it.lastModified()) }
            )
            ComparedFile(
                relativePath = path,
                kind = kind,
                sourceSize = source?.length(),
                destinationSize = destination?.length()
            )
        }

        FolderComparison(
            files = compared,
            sourceFileCount = sourceFiles.size,
            destinationFileCount = destinationFiles.size
        )
    }

    private fun collectFiles(
        directory: DocumentFile,
        parentPath: String,
        output: MutableMap<String, DocumentFile>
    ) {
        directory.listFiles()
            .sortedBy { it.name.orEmpty().lowercase() }
            .forEach { child ->
                val name = child.name ?: "(nome non disponibile)"
                val relativePath = if (parentPath.isEmpty()) name else "$parentPath/$name"
                when {
                    child.isDirectory -> collectFiles(child, relativePath, output)
                    child.isFile -> output[relativePath] = child
                }
            }
    }

}
