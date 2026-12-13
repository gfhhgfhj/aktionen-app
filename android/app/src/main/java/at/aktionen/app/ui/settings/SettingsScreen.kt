package at.aktionen.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.settings.AppLanguage
import at.aktionen.app.ui.common.NotificationAccess
import at.aktionen.app.ui.common.rememberNotificationAccess
import at.aktionen.app.ui.format.hourText

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val notificationsOn by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val notifyHour by viewModel.notifyHour.collectAsStateWithLifecycle()
    val access = rememberNotificationAccess()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        // Messages first: the setting people look for most.
        SectionTitle(stringResource(R.string.settings_notifications))
        NotificationSettings(
            enabled = notificationsOn,
            hour = notifyHour,
            access = access,
            onEnabledChange = viewModel::setNotificationsEnabled,
            onHourChange = viewModel::setNotifyHour,
        )
        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        SectionTitle(stringResource(R.string.settings_language))
        Column(Modifier.selectableGroup()) {
            LanguageOption(AppLanguage.SYSTEM, stringResource(R.string.settings_language_system), language, viewModel::setLanguage)
            // Language names are shown in their own language, so they are
            // findable whatever language the app is in right now.
            LanguageOption(AppLanguage.GERMAN, stringResource(R.string.language_name_german), language, viewModel::setLanguage)
            LanguageOption(AppLanguage.ENGLISH, stringResource(R.string.language_name_english), language, viewModel::setLanguage)
        }
        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        SectionTitle(stringResource(R.string.settings_text_size))
        Text(
            stringResource(R.string.settings_text_size_hint),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun LanguageOption(
    option: AppLanguage,
    label: String,
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) })
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = option == selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationSettings(
    enabled: Boolean,
    hour: Int,
    access: NotificationAccess,
    onEnabledChange: (Boolean) -> Unit,
    onHourChange: (Int) -> Unit,
) {
    // On = the app sends messages AND the phone allows them; one switch for both.
    val on = enabled && access.granted
    val onChange: (Boolean) -> Unit = { wanted ->
        onEnabledChange(wanted)
        if (wanted && !access.granted) access.request()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.settings_notifications_switch),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 16.dp),
        )
        Switch(checked = on, onCheckedChange = null)
    }
    if (!on) return

    Text(
        stringResource(R.string.settings_notifications_time),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
    )
    FlowRow(
        Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingsViewModel.HOURS.forEach { h ->
            FilterChip(
                selected = h == hour,
                onClick = { onHourChange(h) },
                label = { Text(hourText(h), style = MaterialTheme.typography.bodyLarge) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}
