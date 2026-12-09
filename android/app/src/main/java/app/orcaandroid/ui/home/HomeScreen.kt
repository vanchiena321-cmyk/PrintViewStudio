package app.orcaandroid.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.orcaandroid.R
import app.orcaandroid.ui.AppViewModel
import app.orcaandroid.ui.Screen
import app.orcaandroid.ui.UiState

private val Navy = Color(0xFF082A46)
private val Teal = Color(0xFF19B5A5)

@Composable
fun HomeScreen(state: UiState, vm: AppViewModel) {
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) vm.files.openModels(it)
    }
    var calculator by remember { mutableStateOf(false) }
    var confirmNew by remember { mutableStateOf(false) }
    fun newProject() { vm.files.newProject(); vm.setScreen(Screen.PREPARE) }
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(stringResource(R.string.home_welcome), color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.home_tagline), color = Color(0xFFD5E7F2), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(20.dp))
                    HomePrimaryActions(
                        onOpen = { open.launch(arrayOf("*/*")) },
                        onNew = { if (!state.workspace.scene.isEmpty || state.workspace.projectDirty) confirmNew = true else newProject() },
                    )
                }
            }
        }
        item {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 320.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomeActionCard(Modifier.weight(1f), Icons.Default.ViewInAr, stringResource(R.string.home_workspace)) { vm.setScreen(Screen.PREPARE) }
                        HomeActionCard(Modifier.weight(1f), Icons.Default.Calculate, stringResource(R.string.home_cost_calculator)) { calculator = true }
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeActionCard(Modifier.fillMaxWidth(), Icons.Default.ViewInAr, stringResource(R.string.home_workspace)) { vm.setScreen(Screen.PREPARE) }
                        HomeActionCard(Modifier.fillMaxWidth(), Icons.Default.Calculate, stringResource(R.string.home_cost_calculator)) { calculator = true }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Print, null, tint = Teal)
                    Spacer(Modifier.width(12.dp))
                    Column { Text(stringResource(R.string.home_selected_printer), style = MaterialTheme.typography.labelMedium); Text(state.device.printer ?: stringResource(R.string.home_no_printer), fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        item { app.orcaandroid.ui.studio.StudioBetaPanel(state, vm) }
        if (app.orcaandroid.core.PRINTER_CONNECTIONS_ENABLED) item { FilledTonalButton(onClick = { vm.setScreen(Screen.DEVICE) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.tab_device)) } }
        if (state.chrome.recents.isNotEmpty()) item { Text(stringResource(R.string.home_recent), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        items(state.chrome.recents.take(6), key = { it.uri }) { recent ->
            Card(Modifier.fillMaxWidth().clickable { vm.files.openRecent(recent) }) { Text(recent.name, Modifier.padding(16.dp), maxLines = 1) }
        }
    }
    if (calculator) {
        androidx.compose.material3.AlertDialog(onDismissRequest = { calculator = false },
            title = { Text(stringResource(R.string.home_cost_calculator)) },
            text = { app.orcaandroid.ui.PrintViewCostButton(state.slicing.shownResult?.filamentGrams, state.slicing.shownResult?.printTimeSeconds) },
            confirmButton = { TextButton(onClick = { calculator = false }) { Text(stringResource(R.string.close)) } })
    }
    if (confirmNew) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmNew = false },
        title = { Text(stringResource(R.string.new_project)) },
        text = { Text(stringResource(R.string.discard_changes)) },
        confirmButton = { TextButton(onClick = { confirmNew = false; newProject() }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = { confirmNew = false }) { Text(stringResource(R.string.cancel)) } })
}

@Composable private fun HomeActionCard(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = Teal.copy(alpha = .14f))) { Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, null, tint = Teal); Spacer(Modifier.height(8.dp)); Text(label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold) } }
}


@Composable
private fun HomePrimaryActions(onOpen: () -> Unit, onNew: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 440.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomePrimaryButton(Modifier.weight(1f), Icons.Default.FolderOpen, stringResource(R.string.home_open_model), onOpen)
                HomePrimaryButton(Modifier.weight(1f), Icons.Default.Add, stringResource(R.string.home_new_project), onNew)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HomePrimaryButton(Modifier.fillMaxWidth(), Icons.Default.FolderOpen, stringResource(R.string.home_open_model), onOpen)
                HomePrimaryButton(Modifier.fillMaxWidth(), Icons.Default.Add, stringResource(R.string.home_new_project), onNew)
            }
        }
    }
}

@Composable
private fun HomePrimaryButton(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(onClick = onClick, modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(label, textAlign = TextAlign.Center)
    }
}
