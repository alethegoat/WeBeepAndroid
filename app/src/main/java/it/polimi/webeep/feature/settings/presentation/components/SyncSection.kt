package it.polimi.webeep.feature.settings.presentation.components

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListGap
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.SettingsRow
import it.polimi.webeep.core.ui.components.SettingsSectionTitle
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.isLargeText
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.feature.sync.domain.SyncRunStatus

/**
 * Wi-Fi only, how often to check, the manual "check now", when to be reminded of a deadline (no row without [deadlineReminder])
 * and whether all of this can be notified.
 */
@Composable
fun SyncSection(
    wifiOnlySync: Boolean,
    syncFrequency: SyncFrequency,
    lastCheckAt: Long?,
    checkStatus: SyncRunStatus,
    onWifiOnlyChange: (Boolean) -> Unit,
    onFrequencySelect: (SyncFrequency) -> Unit,
    onCheckNowClick: () -> Unit,
    deadlineReminder: DeadlineReminder?,
    onReminderSelect: (DeadlineReminder) -> Unit,
    notificationsEnabled: Boolean,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GroupedListGap)) {
        SettingsSectionTitle(stringResource(R.string.settings_section_sync))
        GroupedListItem(position = GroupPosition.TOP) {
            SettingsSwitchItem(
                icon = Icons.Rounded.Wifi,
                title = stringResource(R.string.settings_wifi_only_title),
                subtitle = stringResource(R.string.settings_wifi_only_subtitle),
                checked = wifiOnlySync,
                onCheckedChange = onWifiOnlyChange
            )
        }
        GroupedListItem(position = GroupPosition.MIDDLE) {
            SyncFrequencyItem(selectedFrequency = syncFrequency, onFrequencySelect = onFrequencySelect)
        }
        GroupedListItem(position = GroupPosition.MIDDLE) {
            LastCheckItem(
                lastCheckAt = lastCheckAt,
                checkStatus = checkStatus,
                onCheckNowClick = onCheckNowClick
            )
        }
        if (deadlineReminder != null) {
            GroupedListItem(position = GroupPosition.MIDDLE) {
                DeadlineReminderItem(selected = deadlineReminder, onSelect = onReminderSelect)
            }
        }
        GroupedListItem(position = GroupPosition.BOTTOM) {
            NotificationsItem(enabled = notificationsEnabled, onClick = onNotificationsClick)
        }
    }
}

@Composable
private fun SyncFrequencyItem(selectedFrequency: SyncFrequency, onFrequencySelect: (SyncFrequency) -> Unit) {
    val options = listOf(
        SyncFrequency.FIFTEEN_MINUTES to stringResource(R.string.settings_sync_freq_15m),
        SyncFrequency.ONE_HOUR to stringResource(R.string.settings_sync_freq_1h),
        SyncFrequency.TWELVE_HOURS to stringResource(R.string.settings_sync_freq_12h),
        SyncFrequency.DAILY to stringResource(R.string.settings_sync_freq_daily),
        SyncFrequency.NEVER to stringResource(R.string.settings_sync_freq_never)
    )
    SettingsDropdownRow(
        icon = Icons.Rounded.Sync,
        title = stringResource(R.string.update_frequency),
        options = options,
        selected = options.firstOrNull { it.first == selectedFrequency }?.second.orEmpty(),
        onSelect = onFrequencySelect
    )
}

@Composable
private fun DeadlineReminderItem(selected: DeadlineReminder, onSelect: (DeadlineReminder) -> Unit) {
    val options = listOf(
        DeadlineReminder.OFF to stringResource(R.string.settings_reminder_off),
        DeadlineReminder.ONE_DAY to stringResource(R.string.settings_reminder_one_day),
        DeadlineReminder.THREE_HOURS to stringResource(R.string.settings_reminder_three_hours),
        DeadlineReminder.ONE_DAY_AND_THREE_HOURS to stringResource(R.string.settings_reminder_both)
    )
    SettingsDropdownRow(
        icon = Icons.Rounded.Alarm,
        title = stringResource(R.string.settings_reminder_title),
        options = options,
        selected = options.first { it.first == selected }.second,
        onSelect = onSelect
    )
}

@Composable
private fun LastCheckItem(lastCheckAt: Long?, checkStatus: SyncRunStatus, onCheckNowClick: () -> Unit) {
    val status = when {
        checkStatus == SyncRunStatus.RUNNING -> stringResource(R.string.settings_check_started)
        checkStatus == SyncRunStatus.QUEUED -> stringResource(R.string.settings_check_queued)
        lastCheckAt != null -> stringResource(
            R.string.settings_last_check_at,
            DateUtils.getRelativeTimeSpanString(lastCheckAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
        )
        else -> stringResource(R.string.settings_last_check_never)
    }
    // A queued check can be asked again: it then starts at once.
    val canCheck = checkStatus != SyncRunStatus.RUNNING
    val largeText = isLargeText()
    Column {
        SettingsRow(
            icon = Icons.Rounded.Notifications,
            title = stringResource(R.string.settings_last_check_title),
            subtitle = status
        ) {
            if (!largeText) CheckNowButton(enabled = canCheck, onClick = onCheckNowClick)
        }
        if (largeText) {
            CheckNowButton(
                enabled = canCheck,
                onClick = onCheckNowClick,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = WeBeepSpacing.xs, bottom = WeBeepSpacing.xs)
            )
        }
    }
}

@Composable
private fun CheckNowButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = WeBeepSpacing.touchTarget)) {
        Text(stringResource(R.string.settings_check_now))
    }
}

@Composable
private fun NotificationsItem(enabled: Boolean, onClick: () -> Unit) {
    SettingsRow(
        icon = if (enabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
        title = stringResource(R.string.settings_notifications_title),
        subtitle = stringResource(if (enabled) R.string.settings_notifications_on else R.string.settings_notifications_off),
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
    )
}
