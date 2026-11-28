package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.ThemePreference
import com.example.ui.theme.LocalMarketColors

@Composable
fun TerminalOverflowMenu(
    themePreference: ThemePreference,
    isDarkTheme: Boolean,
    showFnoActivities: Boolean,
    onSelectThemePreference: (ThemePreference) -> Unit,
    onToggleDarkLight: () -> Unit,
    onToggleFnoActivities: (Boolean) -> Unit,
    onRefresh: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_more_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.settings_more_desc),
                tint = iconTint
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .width(276.dp)
                .border(1.dp, marketColors.cardBorder, RoundedCornerShape(18.dp))
                .testTag("settings_overflow_menu")
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = marketColors.cyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.settings_menu_title).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = marketColors.cyan
                )
            }

            HorizontalDivider(color = marketColors.cardBorder)

            // Dark / Light Switch Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleDarkLight() }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = if (isDarkTheme) marketColors.violet else marketColors.amber,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_dark_theme),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isDarkTheme) "Obsidian Quant Dark" else "Dalal Street Light",
                                style = MaterialTheme.typography.labelSmall,
                                color = marketColors.mutedText
                            )
                        }
                    }

                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleDarkLight() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = marketColors.onBullish,
                            checkedTrackColor = marketColors.bullish,
                            uncheckedThumbColor = marketColors.amber,
                            uncheckedTrackColor = marketColors.surfaceElevated
                        ),
                        modifier = Modifier.testTag("settings_theme_switch")
                    )
                }

                // Quick 3-mode Theme Selector (Auto / Dark / Light)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemePreference.entries.forEach { option ->
                        val selected = themePreference == option
                        val chipBg = if (selected) marketColors.cyan.copy(alpha = 0.18f) else marketColors.surfaceElevated
                        val chipBorder = if (selected) marketColors.cyan else marketColors.cardBorder
                        val chipText = if (selected) marketColors.cyan else marketColors.mutedText
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(chipBg)
                                .border(1.dp, chipBorder, RoundedCornerShape(10.dp))
                                .clickable { onSelectThemePreference(option) }
                                .testTag("settings_theme_chip_${option.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = chipText
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = marketColors.cardBorder)

            // F&O Activities Switch Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleFnoActivities(!showFnoActivities) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = marketColors.amber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.settings_show_fno),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Option Chain • VIX • Lot Activity",
                            style = MaterialTheme.typography.labelSmall,
                            color = marketColors.mutedText
                        )
                    }
                }

                Switch(
                    checked = showFnoActivities,
                    onCheckedChange = onToggleFnoActivities,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = marketColors.onBullish,
                        checkedTrackColor = marketColors.bullish
                    ),
                    modifier = Modifier.testTag("settings_fno_switch")
                )
            }

            if (onRefresh != null || onSignOut != null) {
                HorizontalDivider(color = marketColors.cardBorder)
            }

            if (onRefresh != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.settings_refresh_feeds),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = marketColors.bullish
                        )
                    },
                    onClick = {
                        expanded = false
                        onRefresh()
                    },
                    modifier = Modifier.testTag("settings_refresh_item")
                )
            }

            if (onSignOut != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.settings_sign_out),
                            style = MaterialTheme.typography.bodyMedium,
                            color = marketColors.bearish
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = marketColors.bearish
                        )
                    },
                    onClick = {
                        expanded = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("settings_sign_out_item")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
