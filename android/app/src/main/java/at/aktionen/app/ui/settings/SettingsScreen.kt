package at.aktionen.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.settings.AppLanguage
import at.aktionen.app.data.update.UpdateRepository
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.common.BandEnd
import at.aktionen.app.ui.common.NotificationAccess
import at.aktionen.app.ui.common.rememberNotificationAccess
import at.aktionen.app.ui.format.hourText
import at.aktionen.app.ui.theme.AppTheme

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val notificationsOn by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val notifyHour by viewModel.notifyHour.collectAsStateWithLifecycle()
    val access = rememberNotificationAccess()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        BandEnd()
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        // Messages first: the setting people look for most.
        SettingsCard(Icons.Filled.Notifications, stringResource(R.string.settings_notifications)) {
            NotificationSettings(
                enabled = notificationsOn,
                hour = notifyHour,
                access = access,
                onEnabledChange = viewModel::setNotificationsEnabled,
                onHourChange = viewModel::setNotifyHour,
            )
        }
        SettingsCard(ImageVector.vectorResource(R.drawable.ic_language), stringResource(R.string.settings_language)) {
            Column(Modifier.selectableGroup()) {
                LanguageOption(AppLanguage.SYSTEM, stringResource(R.string.settings_language_system), language, viewModel::setLanguage)
                // Language names are shown in their own language, so they are
                // findable whatever language the app is in right now.
                LanguageOption(AppLanguage.GERMAN, stringResource(R.string.language_name_german), language, viewModel::setLanguage)
                LanguageOption(AppLanguage.ENGLISH, stringResource(R.string.language_name_english), language, viewModel::setLanguage)
            }
        }
        SettingsCard(Icons.Filled.Info, stringResource(R.string.settings_text_size)) {
            Text(
                stringResource(R.string.settings_text_size_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
        Text(
            stringResource(R.string.settings_version, UpdateRepository.installedVersion(LocalContext.current)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

}
/** A rounded card with an icon in a soft circle and a title. */
@Composable
private fun SettingsCard(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = AppTheme.colors.card, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun LanguageOption(
    option: AppLanguage,
    label: String,
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    val isSelected = option == selected
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        Tick(isSelected)
    }
}

@Composable
private fun Tick(checked: Boolean) {
    val fill by animateColorAsState(if (checked) MaterialTheme.colorScheme.primary else Color.Transparent, label = "tick")
    Box(
        Modifier
            .size(28.dp)
            .background(fill, CircleShape)
            .border(2.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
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
    Column(Modifier.padding(bottom = 8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.settings_notifications_switch),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(end = 16.dp),
            )
            Switch(checked = on, onCheckedChange = null)
        }
        AnimatedVisibility(on, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
                Text(
                    stringResource(R.string.settings_notifications_time),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
                FlowRow(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsViewModel.HOURS.forEach { h -> HourPill(hourText(h), selected = h == hour, onClick = { onHourChange(h) }) }
                }
            }
        }
    }
}

@Composable
private fun HourPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "hour",
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold)
        }
    }
}
