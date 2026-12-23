package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.feature.dashboard.presentation.CourseFilter

/** One chip per filter, exactly one selected. The chips wrap onto more lines with large fonts. */
@Composable
fun CourseFilterBar(selected: CourseFilter, onSelect: (CourseFilter) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val filters = listOf(
        CourseFilter.ACTIVE to stringResource(R.string.filter_active),
        CourseFilter.PAST to stringResource(R.string.filter_past),
        CourseFilter.ALL to stringResource(R.string.filter_all)
    )
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs)
    ) {
        filters.forEach { (filter, label) ->
            val isSelected = selected == filter
            FilterChip(
                selected = isSelected,
                onClick = {
                    if (!isSelected) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(filter)
                    }
                },
                label = { Text(label) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    }
                } else {
                    null
                },
                // A chip calls itself a checkbox; these exclude each other.
                modifier = Modifier.semantics { role = Role.RadioButton }
            )
        }
    }
}
