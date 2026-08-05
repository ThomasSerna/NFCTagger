package com.app.nfctagger.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.app.nfctagger.shared.NfcCatalogValidator
import com.app.nfctagger.shared.NfcContent
import com.app.nfctagger.shared.NfcContentType
import com.app.nfctagger.shared.NfcNdefEncoder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewModel = ViewModelProvider(this)[MobileCatalogViewModel::class.java]

        setContent {
            MaterialTheme {
                val state by viewModel.uiState.collectAsState()
                CatalogScreen(
                    state = state,
                    onAdd = viewModel::add,
                    onUpdate = viewModel::update,
                    onDelete = viewModel::delete,
                    onMove = viewModel::move
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogScreen(
    state: MobileCatalogUiState,
    onAdd: (String, NfcContentType, String) -> Unit,
    onUpdate: (String, String, NfcContentType, String) -> Unit,
    onDelete: (String) -> Unit,
    onMove: (Int, Int) -> Unit
) {
    var editing by remember { mutableStateOf<NfcContent?>(null) }
    var showNewEditor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<NfcContent?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("NFC Tagger") })
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.syncMessage,
                        color = if (state.hasError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = { showNewEditor = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isLoading
                    ) {
                        Text("Add content")
                    }
                }
            }
        }
    ) { padding ->
        if (!state.isLoading && state.catalog.items.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Your catalog is empty",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Add links or text here and they will appear on the watch.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(
                    items = state.catalog.items,
                    key = { _, item -> item.id }
                ) { index, item ->
                    CatalogItemCard(
                        item = item,
                        canMoveUp = index > 0,
                        canMoveDown = index < state.catalog.items.lastIndex,
                        onMoveUp = { onMove(index, index - 1) },
                        onMoveDown = { onMove(index, index + 1) },
                        onEdit = { editing = item },
                        onDelete = { deleting = item }
                    )
                }
            }
        }
    }

    if (showNewEditor) {
        ContentEditorDialog(
            existing = null,
            onDismiss = { showNewEditor = false },
            onConfirm = { name, type, value ->
                onAdd(name, type, value)
                showNewEditor = false
            }
        )
    }

    editing?.let { item ->
        ContentEditorDialog(
            existing = item,
            onDismiss = { editing = null },
            onConfirm = { name, type, value ->
                onUpdate(item.id, name, type, value)
                editing = null
            }
        )
    }

    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${item.name}") },
            text = { Text("This content will also disappear from the watch after syncing.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(item.id)
                        deleting = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CatalogItemCard(
    item: NfcContent,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (item.type == NfcContentType.URI) "LINK" else "TEXT",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Text(
                text = item.value,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = onMoveUp, enabled = canMoveUp) { Text("↑") }
                TextButton(onClick = onMoveDown, enabled = canMoveDown) { Text("↓") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
private fun ContentEditorDialog(
    existing: NfcContent?,
    onDismiss: () -> Unit,
    onConfirm: (String, NfcContentType, String) -> Unit
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember(existing?.id) {
        mutableStateOf(existing?.type ?: NfcContentType.URI)
    }
    var value by remember(existing?.id) { mutableStateOf(existing?.value.orEmpty()) }
    var error by remember(existing?.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New content" else "Edit content") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text("Type", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = type == NfcContentType.URI,
                        onClick = { type = NfcContentType.URI }
                    )
                    Text("Link")
                    RadioButton(
                        selected = type == NfcContentType.TEXT,
                        onClick = { type = NfcContentType.TEXT }
                    )
                    Text("Text")
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = {
                        Text(if (type == NfcContentType.URI) "URL or URI" else "Text")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = if (type == NfcContentType.TEXT) 3 else 1
                )
                if (type == NfcContentType.URI) {
                    Text(
                        text = "Include the scheme, for example https://, tel:, or mailto:.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = NfcContent(
                        id = existing?.id ?: "draft",
                        name = name.trim(),
                        type = type,
                        value = value.trim()
                    )
                    error = validateDraft(normalized)
                    if (error == null) {
                        onConfirm(normalized.name, normalized.type, normalized.value)
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun validateDraft(content: NfcContent): String? {
    if (content.name.isBlank()) {
        return "Enter a name."
    }
    if (content.value.isBlank()) {
        return "Enter the content."
    }

    return runCatching {
        NfcCatalogValidator.validate(content)
        NfcNdefEncoder.encode(content)
    }.exceptionOrNull()?.let {
        if (content.type == NfcContentType.URI) {
            "The link must include a valid scheme and fit in the NFC tag."
        } else {
            "The text is too large for the NFC tag."
        }
    }
}
