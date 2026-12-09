package app.orcaandroid.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.orcaandroid.R
import app.orcaandroid.ui.FeatureLevel

/** Compact workspace-mode choices shared by Settings and first-run setup. */
@Composable
fun FeatureLevelPicker(level: FeatureLevel, onPick: (FeatureLevel) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FeatureLevel.entries.forEach { l ->
            val selected = l == level
            val description = when (l) {
                FeatureLevel.SIMPLE -> R.string.pv_mode_basic_description
                FeatureLevel.STANDARD -> R.string.pv_mode_standard_description
                FeatureLevel.EVERYTHING -> R.string.pv_mode_advanced_description
            }
            OutlinedCard(
                Modifier.fillMaxWidth(),
                border = BorderStroke(if (selected) 2.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = { onPick(l) }).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RadioButton(selected, onClick = null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(l.label), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(description),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (l == FeatureLevel.STANDARD) {
                            Text(stringResource(R.string.pv_mode_recommended),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The one-screen first-run question, shown while `featureLevelAsked` is false. [initial] (Standard on a new install) is
 * preselected. Continue, Back and a tap outside all hand the current selection to [onChoose], so it never comes back.
 */
@Composable
fun FeatureLevelDialog(initial: FeatureLevel, onChoose: (FeatureLevel) -> Unit) {
    var selected by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = { onChoose(selected) },
        title = { Text(stringResource(R.string.feature_level_dialog_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureLevelPicker(selected, { selected = it })
                Text(stringResource(R.string.feature_level_dialog_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton({ onChoose(selected) }) { Text(stringResource(R.string.feature_level_continue)) } },
    )
}
