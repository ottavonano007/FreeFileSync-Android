package it.freefilesync.android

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile

private const val PREFERENCES_NAME = "freefilesync_android"
private const val KEY_SOURCE_TREE_URI = "source_tree_uri"

private data class FolderEntry(
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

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
        context.getSharedPreferences(PREFERENCES_NAME, ComponentActivity.MODE_PRIVATE)
    }

    var selectedTreeUri by remember {
        mutableStateOf(preferences.getString(KEY_SOURCE_TREE_URI, null)?.let(Uri::parse))
    }
    var entries by remember { mutableStateOf<List<FolderEntry>>(emptyList()) }
    var status by remember { mutableStateOf("Seleziona una cartella per verificare l'accesso tramite Android.") }
    var selectedFolderName by remember { mutableStateOf<String?>(null) }

    fun readSelectedFolder(uri: Uri) {
        try {
            val root = DocumentFile.fromTreeUri(context, uri)
                ?: throw IllegalStateException("Il provider Android non ha restituito la cartella.")
            if (!root.canRead()) {
                throw SecurityException("L'app non dispone del permesso di lettura per questa cartella.")
            }
            selectedFolderName = root.name ?: "Cartella selezionata"
            entries = root.listFiles()
                .map { child ->
                    FolderEntry(
                        name = child.name ?: "(nome non disponibile)",
                        isDirectory = child.isDirectory,
                        sizeBytes = if (child.isFile) child.length() else 0L
                    )
                }
                .sortedWith(compareByDescending<FolderEntry> { it.isDirectory }
                    .thenBy { it.name.lowercase() })
            status = "Accesso riuscito. Elementi rilevati: ${entries.size}."
        } catch (error: Exception) {
            entries = emptyList()
            selectedFolderName = null
            status = "Impossibile leggere la cartella: ${error.localizedMessage ?: error.javaClass.simpleName}"
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                preferences.edit().putString(KEY_SOURCE_TREE_URI, uri.toString()).apply()
                selectedTreeUri = uri
                readSelectedFolder(uri)
            } catch (error: Exception) {
                status = "Non è stato possibile conservare l'autorizzazione: ${error.localizedMessage ?: error.javaClass.simpleName}"
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(selectedTreeUri) {
        selectedTreeUri?.let(::readSelectedFolder)
    }

    Scaffold { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("FreeFileSync Android", style = MaterialTheme.typography.headlineSmall)
            Text("Accesso alle cartelle del telefono", style = MaterialTheme.typography.titleMedium)

            Button(
                onClick = { folderPicker.launch(null) },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Text(if (selectedTreeUri == null) "Seleziona cartella" else "Cambia cartella")
            }

            selectedFolderName?.let { name ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Cartella autorizzata", style = MaterialTheme.typography.labelLarge)
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            Text(status, style = MaterialTheme.typography.bodyMedium)

            if (entries.isNotEmpty()) {
                Text("Contenuto", style = MaterialTheme.typography.titleSmall)
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(entries, key = { "${it.isDirectory}:${it.name}" }) { entry ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    (if (entry.isDirectory) "Cartella  " else "File  ") + entry.name,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (!entry.isDirectory) {
                                    Text(
                                        "${entry.sizeBytes} byte",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    "La selezione della cartella e la lettura del suo contenuto sono il primo test operativo. Le funzioni di confronto e sincronizzazione verranno aggiunte dopo questa verifica.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
