package it.freefilesync.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.launch

private const val PREFERENCES_NAME = "freefilesync_android"
private const val KEY_SOURCE_TREE_URI = "source_tree_uri"
private const val KEY_DESTINATION_TREE_URI = "destination_tree_uri"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ProjectHome()
                }
            }
        }
    }
}

@Composable
private fun ProjectHome() {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()

    var sourceUri by remember {
        mutableStateOf(preferences.getString(KEY_SOURCE_TREE_URI, null)?.let(Uri::parse))
    }
    var destinationUri by remember {
        mutableStateOf(preferences.getString(KEY_DESTINATION_TREE_URI, null)?.let(Uri::parse))
    }
    var sourceName by remember { mutableStateOf(sourceUri?.let { folderName(context, it) }) }
    var destinationName by remember { mutableStateOf(destinationUri?.let { folderName(context, it) }) }
    var comparison by remember { mutableStateOf<FolderComparison?>(null) }
    var status by remember { mutableStateOf("Seleziona le due cartelle da confrontare.") }
    var isComparing by remember { mutableStateOf(false) }

    fun saveFolder(uri: Uri, isSource: Boolean) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val name = folderName(context, uri)
            if (isSource) {
                sourceUri = uri
                sourceName = name
                preferences.edit().putString(KEY_SOURCE_TREE_URI, uri.toString()).apply()
            } else {
                destinationUri = uri
                destinationName = name
                preferences.edit().putString(KEY_DESTINATION_TREE_URI, uri.toString()).apply()
            }
            comparison = null
            status = "Cartella " + (if (isSource) "sorgente" else "destinazione") + " selezionata."
        } catch (error: Exception) {
            status = "Autorizzazione non acquisita: ${error.localizedMessage ?: error.javaClass.simpleName}"
        }
    }

    val sourcePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) saveFolder(uri, true) }

    val destinationPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) saveFolder(uri, false) }

    fun startComparison() {
        val source = sourceUri
        val destination = destinationUri
        if (source == null || destination == null) {
            status = "Seleziona prima entrambe le cartelle."
            return
        }
        isComparing = true
        comparison = null
        status = "Confronto in corso…"
        scope.launch {
            try {
                comparison = FolderComparisonEngine.compare(context, source, destination)
                status = "Anteprima completata. Nessun file è stato modificato."
            } catch (error: Exception) {
                status = "Confronto non riuscito: ${error.localizedMessage ?: error.javaClass.simpleName}"
            } finally {
                isComparing = false
            }
        }
    }

    Scaffold { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("FreeFileSync Android", style = MaterialTheme.typography.headlineSmall)
            Text("Confronto cartelle", style = MaterialTheme.typography.titleMedium)

            FolderSelectorCard(
                title = "SORGENTE",
                folderName = sourceName,
                buttonText = if (sourceUri == null) "Seleziona sorgente" else "Cambia sorgente",
                onClick = { sourcePicker.launch(null) }
            )
            FolderSelectorCard(
                title = "DESTINAZIONE",
                folderName = destinationName,
                buttonText = if (destinationUri == null) "Seleziona destinazione" else "Cambia destinazione",
                onClick = { destinationPicker.launch(null) }
            )

            Button(
                onClick = ::startComparison,
                enabled = sourceUri != null && destinationUri != null && !isComparing,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 11.dp)
            ) {
                if (isComparing) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 10.dp),
                        strokeWidth = 2.dp
                    )
                    Text("Confronto…")
                } else {
                    Text("Confronta e mostra anteprima")
                }
            }

            Text(status, style = MaterialTheme.typography.bodySmall)

            comparison?.let { result ->
                ComparisonSummary(result)
                if (result.files.isEmpty()) {
                    Text("Le due cartelle non contengono file.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(result.files, key = { it.relativePath }) { item ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(item.relativePath, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        differenceLabel(item),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            } ?: Text(
                "Il confronto è soltanto di anteprima: per ora legge nomi, percorsi relativi, dimensioni e date dei file. Non copia, sovrascrive o elimina nulla.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FolderSelectorCard(
    title: String,
    folderName: String?,
    buttonText: String,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(folderName ?: "Nessuna cartella selezionata", style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 7.dp)
            ) {
                Text(buttonText)
            }
        }
    }
}

@Composable
private fun ComparisonSummary(result: FolderComparison) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text("RIEPILOGO ANTEPRIMA", style = MaterialTheme.typography.labelLarge)
            Text("Solo nella sorgente: ${result.sourceOnlyCount}")
            Text("Solo nella destinazione: ${result.destinationOnlyCount}")
            Text("Differenti: ${result.differentCount}")
            Text("Identici: ${result.identicalCount}")
            Text(
                "File rilevati: sorgente ${result.sourceFileCount} · destinazione ${result.destinationFileCount}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun differenceLabel(item: ComparedFile): String = when (item.kind) {
    DifferenceKind.SOURCE_ONLY -> "Solo nella sorgente · ${item.sourceSize ?: 0L} byte"
    DifferenceKind.DESTINATION_ONLY -> "Solo nella destinazione · ${item.destinationSize ?: 0L} byte"
    DifferenceKind.DIFFERENT ->
        "Differente · sorgente ${item.sourceSize ?: 0L} B / destinazione ${item.destinationSize ?: 0L} B"
    DifferenceKind.IDENTICAL -> "Metadati corrispondenti"
}

private fun folderName(context: Context, uri: Uri): String =
    DocumentFile.fromTreeUri(context, uri)?.name ?: "Cartella non disponibile"
