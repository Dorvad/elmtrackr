@file:OptIn(ExperimentalMaterial3Api::class)

package com.elmtrackr.app.ui.settings

import com.elmtrackr.app.ui.design.auroraAnimationSpec
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.MotionPhotosOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.elmtrackr.app.BuildConfig
import com.elmtrackr.app.R
import com.elmtrackr.app.monitoring.CrashReporting
import com.elmtrackr.app.notification.ReminderRule
import com.elmtrackr.app.update.openPlayStoreListing
import com.elmtrackr.app.ui.common.asString
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.ui.design.AuroraEaseOut
import com.elmtrackr.app.domain.model.CurrencyCode
import com.elmtrackr.app.ui.auth.AuthUiState
import com.elmtrackr.app.ui.theme.AuroraAqua
import com.elmtrackr.app.ui.theme.AuroraIndigo
import com.elmtrackr.app.ui.theme.AuroraPeachDeep
import com.elmtrackr.app.ui.theme.auroraSemantics
import com.elmtrackr.app.ui.theme.AuroraPlum
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.Spacing
import com.elmtrackr.app.ui.theme.seasonalPalette
import com.elmtrackr.app.ui.seasonal.GarlandGround
import com.elmtrackr.app.ui.seasonal.LocalSeasonInProgress
import com.elmtrackr.app.ui.seasonal.seasonalLights
import com.elmtrackr.app.wear.WearSyncPublisher
import kotlinx.coroutines.launch

@Composable
internal fun SettingsHub(
    state: SettingsUiState.Ready,
    displayName: String,
    hourlyRateText: String,
    currency: CurrencyCode,
    dailyOtText: String,
    weeklyOtText: String,
    weekendDays: List<Int>,
    timezone: String,
    clockStyle: ClockStyle,
    travelRefunds: Boolean,
    paidProjects: Boolean,
    insights: Boolean,
    clockStyles: Boolean,
    overtimeReminders: Boolean,
    authState: AuthUiState?,
    onNavigate: (SettingsDestination) -> Unit,
    onSignOut: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenH)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { SettingsPageHeader() }
        item {
            SettingsProfileHeroCard(
                displayName = displayName,
                email = state.profile?.email,
                onClick = { onNavigate(SettingsDestination.PROFILE) },
            )
        }
        item {
            SettingsGroupedSection(title = stringResource(R.string.settings_section_tracking_pay)) {
                SettingsHubNavRow(
                    title = stringResource(R.string.settings_pay_overtime),
                    subtitle = payrollSummary(
                        hourlyRateText = hourlyRateText,
                        currency = currency,
                        dailyOtText = dailyOtText,
                        weeklyOtText = weeklyOtText,
                        weekendDays = weekendDays,
                        timezone = timezone,
                    ),
                    onClick = { onNavigate(SettingsDestination.PAY) },
                    showDivider = false,
                    icon = Icons.Filled.CreditCard,
                    iconTint = AuroraIndigo,
                )
            }
        }
        item {
            SettingsGroupedSection(title = stringResource(R.string.settings_section_app)) {
                SettingsHubNavRow(
                    title = stringResource(R.string.settings_appearance_clock),
                    subtitle = appearanceSummary(state.selectedTheme, clockStyle, clockStyles),
                    onClick = { onNavigate(SettingsDestination.APPEARANCE) },
                    icon = Icons.Filled.Schedule,
                    iconTint = AuroraPlum,
                )
                SettingsHubNavRow(
                    title = stringResource(R.string.settings_language),
                    subtitle = languageSummary(),
                    onClick = { onNavigate(SettingsDestination.LANGUAGE) },
                    icon = Icons.Filled.Translate,
                    iconTint = AuroraAqua,
                )
                SettingsHubNavRow(
                    title = stringResource(R.string.settings_features),
                    subtitle = featuresSummary(
                        travelRefunds, paidProjects, insights, clockStyles, overtimeReminders,
                    ),
                    onClick = { onNavigate(SettingsDestination.FEATURES) },
                    icon = Icons.Filled.Tune,
                    iconTint = AuroraAqua,
                )
                SettingsHubNavRow(
                    title = stringResource(R.string.settings_wear_title),
                    subtitle = stringResource(R.string.settings_wear_hub_subtitle),
                    onClick = { onNavigate(SettingsDestination.WEAR) },
                    icon = Icons.Filled.Watch,
                    iconTint = AuroraPeachDeep,
                )
                SettingsHubNavRow(
                    title = stringResource(R.string.settings_security),
                    subtitle = stringResource(R.string.settings_security_subtitle),
                    onClick = { onNavigate(SettingsDestination.SECURITY) },
                    showDivider = false,
                    icon = Icons.Filled.Shield,
                    iconTint = AuroraIndigo,
                )
            }
        }
        item {
            SettingsGroupedSection(title = stringResource(R.string.settings_section_support)) {
                SettingsHubNavRow(
                    title = stringResource(R.string.settings_help_about),
                    subtitle = stringResource(R.string.settings_help_about_subtitle, BuildConfig.VERSION_NAME),
                    onClick = { onNavigate(SettingsDestination.HELP) },
                    showDivider = false,
                    icon = Icons.Outlined.Info,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (authState is AuthUiState.SignedIn) {
            item {
                TextButton(
                    onClick = onSignOut,
                    enabled = !authState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.sm),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(if (authState.isLoading) R.string.settings_signing_out else R.string.settings_sign_out),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProfileDetailScreen(
    state: SettingsUiState.Ready,
    authState: AuthUiState?,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    onBack: () -> Unit,
    onResetPassword: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit = {},
) {
    var showDeleteSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    // Cloud accounts delete the Supabase account; local-only mode deletes the
    // on-device user. Both routes go through the same deleteAccount() flow —
    // only the wording differs.
    val isCloudAccount = authState is AuthUiState.SignedIn

    if (showDeleteSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDeleteSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screenH)
                    .padding(bottom = Spacing.xl),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            MaterialTheme.colorScheme.errorContainer,
                            RoundedCornerShape(CornerRadius.Medium),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(
                        if (isCloudAccount) R.string.settings_delete_account_title
                        else R.string.settings_delete_local_user_title,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(
                        if (isCloudAccount) R.string.settings_delete_account_body
                        else R.string.settings_delete_local_user_body,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        showDeleteSheet = false
                        onDeleteAccount()
                    },
                    enabled = !state.isDeletingAccount,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(CornerRadius.Medium),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(
                        stringResource(
                            when {
                                state.isDeletingAccount -> R.string.settings_deleting_account
                                isCloudAccount -> R.string.settings_delete_account
                                else -> R.string.settings_delete_local_user
                            },
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { showDeleteSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_cancel))
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenH),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { SettingsDetailHeader(title = stringResource(R.string.settings_profile), onBack = onBack) }
        item {
            SettingsSectionCardPlain {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(SettingsAvatarGradient, RoundedCornerShape(percent = 30)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            initial,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
        item {
            SettingsSectionCardPlain {
                SettingsSubsectionLabel(stringResource(R.string.settings_display_name))
                Spacer(Modifier.height(8.dp))
                val displayNameLabel = stringResource(R.string.settings_display_name)
                OutlinedTextField(
                    value = displayName,
                    onValueChange = onDisplayNameChange,
                    singleLine = true,
                    // The visible label above is a separate Text, so the field itself
                    // was announced as an unnamed "edit box". Named here for TalkBack
                    // without repeating the label on screen.
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = displayNameLabel },
                    shape = RoundedCornerShape(CornerRadius.Medium),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.settings_display_name_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            SettingsSectionCardPlain {
                SettingsSubsectionLabel(stringResource(R.string.settings_security))
                Spacer(Modifier.height(8.dp))
                SettingsInfoRow(stringResource(R.string.settings_email), state.profile?.email ?: "—")
                if (authState is AuthUiState.SignedIn) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onResetPassword,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(CornerRadius.Medium),
                    ) {
                        Text(stringResource(R.string.settings_send_password_reset), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        state.passwordResetFeedback?.asString() ?: stringResource(R.string.settings_password_reset_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.passwordResetFeedback != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
        if (authState is AuthUiState.NotConfigured) {
            item {
                Text(
                    stringResource(R.string.settings_local_only_mode),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // Account exit belongs with the rest of the account controls. The hub
        // still has a Sign out control, but users who open Profile (the natural
        // place for "my account") were only offered Delete — and reported that
        // Sign out did not exist.
        if (authState is AuthUiState.SignedIn) {
            item {
                TextButton(
                    onClick = onSignOut,
                    enabled = !authState.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(
                            if (authState.isLoading) R.string.settings_signing_out
                            else R.string.settings_sign_out,
                        ),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        // Deleting the user must be reachable in every mode: cloud accounts
        // delete the Supabase account, local-only mode wipes the on-device user.
        if (isCloudAccount || authState is AuthUiState.NotConfigured) {
            item {
                SettingsSectionCardPlain {
                    Text(
                        stringResource(R.string.settings_danger_zone),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(
                            if (isCloudAccount) R.string.settings_delete_account_warning
                            else R.string.settings_delete_local_user_warning,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { showDeleteSheet = true },
                        enabled = (authState as? AuthUiState.SignedIn)?.isLoading != true &&
                            !state.isDeletingAccount,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(CornerRadius.Medium),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                if (isCloudAccount) R.string.settings_delete_account
                                else R.string.settings_delete_local_user,
                            ),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
internal fun PayDetailScreen(
    state: SettingsUiState.Ready,
    hourlyRateText: String,
    onHourlyRateChange: (String) -> Unit,
    currency: CurrencyCode,
    onCurrencyChange: (CurrencyCode) -> Unit,
    dailyOtText: String,
    onDailyOtChange: (String) -> Unit,
    weeklyOtText: String,
    onWeeklyOtChange: (String) -> Unit,
    weekendDays: List<Int>,
    onWeekendDaysChange: (List<Int>) -> Unit,
    timezone: String,
    onTimezoneChange: (String) -> Unit,
    onBack: () -> Unit,
    onOpenCompensation: () -> Unit,
    onOpenPremiumProfiles: () -> Unit,
    onOpenTasks: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenH),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { SettingsDetailHeader(title = stringResource(R.string.settings_pay_overtime), onBack = onBack) }
        if (state.compensationProfileCount > 1) {
            item {
                // Post-migration, these fields mirror only the DEFAULT job
                // profile; without this note a user editing "daily overtime"
                // here expects it to affect their second job too.
                Text(
                    stringResource(
                        R.string.settings_pay_default_job_note,
                        state.defaultCompensationProfileName.orEmpty(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            SettingsNavRow(
                title = stringResource(R.string.settings_compensation_rules),
                subtitle = stringResource(R.string.settings_compensation_rules_subtitle),
                onClick = onOpenCompensation,
            )
        }
        item {
            SettingsNavRow(
                title = stringResource(R.string.settings_premium_profiles),
                subtitle = stringResource(R.string.settings_premium_profiles_subtitle),
                onClick = onOpenPremiumProfiles,
            )
        }
        item {
            SettingsNavRow(
                title = stringResource(R.string.settings_tasks),
                subtitle = stringResource(R.string.settings_tasks_subtitle),
                onClick = onOpenTasks,
            )
        }
        item {
            Column {
                SettingsSubsectionLabel(stringResource(R.string.settings_pay_rate))
                Spacer(Modifier.height(8.dp))
                HoursField(
                    label = stringResource(R.string.settings_hourly_rate),
                    value = hourlyRateText,
                    onValueChange = onHourlyRateChange,
                    error = state.validationErrors["hourlyRate"]?.asString(),
                )
                Spacer(Modifier.height(12.dp))
                CurrencyDropdown(selected = currency, onSelect = onCurrencyChange)
            }
        }
        item {
            Column {
                SettingsSubsectionLabel(stringResource(R.string.settings_overtime_thresholds))
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.settings_overtime_thresholds_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                HoursField(
                    label = stringResource(R.string.settings_daily_overtime_hours),
                    value = dailyOtText,
                    onValueChange = onDailyOtChange,
                    error = state.validationErrors["dailyOt"]?.asString(),
                )
                Spacer(Modifier.height(8.dp))
                HoursField(
                    label = stringResource(R.string.settings_weekly_overtime_hours),
                    value = weeklyOtText,
                    onValueChange = onWeeklyOtChange,
                    error = state.validationErrors["weeklyOt"]?.asString(),
                )
            }
        }
        item {
            Column {
                SettingsSubsectionLabel(stringResource(R.string.settings_weekend_days))
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.settings_weekend_days_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                WeekendDaysSelector(selected = weekendDays, onChange = onWeekendDaysChange)
            }
        }
        item {
            Column {
                SettingsSubsectionLabel(stringResource(R.string.settings_location))
                Spacer(Modifier.height(8.dp))
                IanaTimezonePicker(selected = timezone, onSelect = onTimezoneChange)
            }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
internal fun AppearanceDetailScreen(
    state: SettingsUiState.Ready,
    clockStyle: ClockStyle,
    onClockStyleChange: (ClockStyle) -> Unit,
    clockStylesEnabled: Boolean,
    onClockStylesEnabledChange: (Boolean) -> Unit,
    reduceMotionEnabled: Boolean,
    onReduceMotionChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onTheme: (String) -> Unit,
    onBrowseAllFaces: () -> Unit,
    onSeasonalTouchesChange: (Boolean) -> Unit = {},
    /**
     * Whether the "Seasonal touches" row has been seen before: null while that is
     * still being read. Defaults to seen, so a caller that does not track it shows
     * no badge.
     */
    seasonalRowSeen: Boolean? = true,
    onSeasonalRowShown: () -> Unit = {},
) {
    // The season the calendar is in, whatever the switch says: the row has to stay
    // while the touches are off, or there would be no way to turn them back on.
    val seasonInProgress = LocalSeasonInProgress.current != null
    // Decided once per visit, from the first value the screen is given. Recording
    // the visit flips the stored flag at once; reading the badge off that flag
    // directly would take it away in the same breath, before anyone had seen it.
    var seasonalRowIsNew by rememberSaveable { mutableStateOf(seasonalRowSeen?.let { !it }) }
    LaunchedEffect(seasonalRowSeen) {
        if (seasonalRowIsNew == null && seasonalRowSeen != null) seasonalRowIsNew = !seasonalRowSeen
    }
    LaunchedEffect(seasonInProgress, seasonalRowIsNew) {
        // Only once the row is actually on screen: opening Appearance in November
        // must not spend the badge on a row that is not there yet.
        if (seasonInProgress && seasonalRowIsNew == true) onSeasonalRowShown()
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenH),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { SettingsDetailHeader(title = stringResource(R.string.settings_appearance_clock), onBack = onBack) }
        item {
            // Language used to sit here. It is not appearance, and burying a
            // top-level preference inside a screen named for the clock is where
            // people stop finding it; it has its own row in the App group now.
            ThemeSegmentedControl(selected = state.selectedTheme, onSelect = onTheme)
        }
        item {
            SettingsToggleRow(
                title = stringResource(R.string.settings_clock_faces),
                description = stringResource(R.string.settings_clock_faces_desc),
                checked = clockStylesEnabled,
                onCheckedChange = onClockStylesEnabledChange,
                icon = Icons.Filled.Schedule,
                iconTint = AuroraPlum,
            )
        }
        if (seasonInProgress) {
            item {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_seasonal_touches),
                    description = stringResource(R.string.settings_seasonal_touches_desc),
                    checked = state.seasonalTouchesEnabled,
                    onCheckedChange = onSeasonalTouchesChange,
                    icon = Icons.Filled.AcUnit,
                    iconTint = seasonalPalette().pine,
                    badge = if (seasonalRowIsNew == true) stringResource(R.string.settings_pack_new) else null,
                )
            }
        }
        item {
            SettingsToggleRow(
                title = stringResource(R.string.settings_reduce_motion),
                description = stringResource(R.string.settings_reduce_motion_desc),
                checked = reduceMotionEnabled,
                onCheckedChange = onReduceMotionChange,
                icon = Icons.Filled.MotionPhotosOff,
                iconTint = AuroraPlum,
            )
        }
        if (clockStylesEnabled) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.settings_preview),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    // An instant swap when motion is reduced — this is the screen with
                    // the switch that reduces it. Resolved outside transitionSpec, which
                    // is not composable.
                    val fadeInSpec = auroraAnimationSpec<Float>(220, AuroraEaseOut)
                    val fadeOutSpec = auroraAnimationSpec<Float>(160, AuroraEaseOut)
                    AnimatedContent(
                        targetState = clockStyle,
                        transitionSpec = {
                            fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec)
                        },
                        label = "appearance-clock-hero",
                    ) { style ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(CornerRadius.Medium),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        ) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                // The face at the dashboard's own proportions,
                                // live: this is the one place the choice is
                                // previewed before it is saved.
                                WatchFacePreview(
                                    style,
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(ClockFaceAspect)
                                        // As on the dashboard: the plain faces
                                        // only, and only while the touches are on.
                                        .then(
                                            when (style) {
                                                ClockStyle.CLASSIC, ClockStyle.MINIMAL -> Modifier.seasonalLights()
                                                ClockStyle.AURORA -> Modifier.seasonalLights(GarlandGround.GRADIENT)
                                                else -> Modifier
                                            },
                                        ),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    clockStyleDisplayName(style),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    watchFaceDescription(style),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
            item {
                ClockFaceQuickPicker(
                    selected = clockStyle,
                    recents = state.recentClockFaces,
                    availableFaces = ClockFacePacks.availableFaces(
                        stored = state.storedClockFacePacks,
                        selected = clockStyle,
                    ),
                    availablePacks = ClockFacePacks.available(
                        stored = state.storedClockFacePacks,
                        selected = clockStyle,
                    ),
                    appVersion = BuildConfig.VERSION_NAME,
                    onSelect = onClockStyleChange,
                    onBrowseAll = onBrowseAllFaces,
                )
            }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
internal fun FeaturesDetailScreen(
    travelRefunds: Boolean,
    onTravelRefundsChange: (Boolean) -> Unit,
    paidProjects: Boolean,
    onPaidProjectsChange: (Boolean) -> Unit,
    insights: Boolean,
    onInsightsChange: (Boolean) -> Unit,
    overtimeReminders: Boolean,
    onOvertimeRemindersChange: (Boolean) -> Unit,
    reminderRules: List<ReminderRule>,
    onAddReminderRule: () -> Unit,
    onUpdateReminderRule: (ReminderRule) -> Unit,
    onRemoveReminderRule: (String) -> Unit,
    onBack: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenH),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { SettingsDetailHeader(title = stringResource(R.string.settings_features), onBack = onBack) }
        item {
            SettingsToggleRow(
                title = stringResource(R.string.settings_travel_refunds),
                description = stringResource(R.string.settings_travel_refunds_desc),
                checked = travelRefunds,
                onCheckedChange = onTravelRefundsChange,
                icon = Icons.Filled.LocalShipping,
                iconTint = AuroraPeachDeep,
            )
            SettingsToggleRow(
                title = stringResource(R.string.settings_paid_projects),
                description = stringResource(R.string.settings_paid_projects_desc),
                checked = paidProjects,
                onCheckedChange = onPaidProjectsChange,
                icon = Icons.Outlined.WorkOutline,
                iconTint = AuroraPlum,
            )
            SettingsToggleRow(
                title = stringResource(R.string.settings_insights_analytics),
                description = stringResource(R.string.settings_insights_analytics_desc),
                checked = insights,
                onCheckedChange = onInsightsChange,
                icon = Icons.AutoMirrored.Filled.ShowChart,
                iconTint = auroraSemantics.successInk,
            )
            SettingsToggleRow(
                title = stringResource(R.string.settings_overtime_reminders),
                description = stringResource(R.string.settings_overtime_reminders_desc),
                checked = overtimeReminders,
                onCheckedChange = onOvertimeRemindersChange,
                icon = Icons.Filled.NotificationsActive,
                iconTint = AuroraIndigo,
            )
        }
        item {
            ReminderScheduleSection(
                enabled = overtimeReminders,
                rules = reminderRules,
                onAddRule = onAddReminderRule,
                onUpdateRule = onUpdateReminderRule,
                onRemoveRule = onRemoveReminderRule,
            )
        }
        item {
            Text(
                stringResource(R.string.settings_features_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
internal fun HelpDetailScreen(
    state: SettingsUiState.Ready,
    authState: AuthUiState?,
    onBack: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenSyncDetails: () -> Unit,
    onSyncNow: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenH),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { SettingsDetailHeader(title = stringResource(R.string.settings_help_about), onBack = onBack) }
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_section_about)) {
                SettingsInfoRow(stringResource(R.string.settings_version), BuildConfig.VERSION_NAME)
                Spacer(Modifier.height(8.dp))
                SettingsNavRow(
                    title = stringResource(R.string.settings_privacy_policy),
                    subtitle = stringResource(R.string.settings_privacy_policy_subtitle),
                    onClick = { openExternalUrl(context, LegalDocuments.PRIVACY_POLICY_URL) },
                )
                if (CrashReporting.isAvailable()) {
                    Spacer(Modifier.height(8.dp))
                    var crashReportsEnabled by remember {
                        mutableStateOf(CrashReporting.isEnabledByUser(context))
                    }
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_crash_reports),
                        description = stringResource(R.string.settings_crash_reports_desc),
                        checked = crashReportsEnabled,
                        onCheckedChange = { enabled ->
                            crashReportsEnabled = enabled
                            CrashReporting.setEnabledByUser(context, enabled)
                            coroutineScope.launch {
                                WearSyncPublisher.publishCrashReportingConsent(context)
                            }
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                SettingsNavRow(
                    title = stringResource(R.string.settings_terms_of_service),
                    subtitle = stringResource(R.string.settings_terms_subtitle),
                    onClick = onOpenTerms,
                )
                Spacer(Modifier.height(8.dp))
                SettingsNavRow(
                    title = stringResource(R.string.settings_replay_onboarding),
                    subtitle = stringResource(R.string.settings_replay_onboarding_subtitle),
                    onClick = onReplayOnboarding,
                )
                Spacer(Modifier.height(8.dp))
                // Always available, unlike the in-app review prompt Play may or
                // may not show: the user decides when to rate.
                SettingsNavRow(
                    title = stringResource(R.string.settings_rate_app),
                    subtitle = stringResource(R.string.settings_rate_app_subtitle),
                    onClick = { openPlayStoreListing(context) },
                )
                Spacer(Modifier.height(8.dp))
                val feedbackSubject = stringResource(R.string.settings_feedback_email_subject)
                SettingsNavRow(
                    title = stringResource(R.string.settings_send_feedback),
                    subtitle = stringResource(R.string.settings_send_feedback_subtitle),
                    onClick = {
                        openSendFeedbackEmail(context, LegalDocuments.CONTACT_EMAIL, feedbackSubject)
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.settings_support_email, LegalDocuments.CONTACT_EMAIL),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (authState != null) {
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_sync)) {
                    val statusLine = when {
                        state.isSyncing -> stringResource(R.string.settings_syncing)
                        state.syncFailedCount > 0 ->
                            stringResource(R.string.settings_sync_pending_failed, state.syncPendingCount, state.syncFailedCount)
                        state.syncPendingCount > 0 -> stringResource(R.string.settings_sync_changes_waiting, state.syncPendingCount)
                        else -> stringResource(R.string.settings_all_changes_synced)
                    }
                    SettingsInfoRow(stringResource(R.string.settings_status), statusLine)
                    state.lastSyncStatus?.let { last ->
                        Spacer(Modifier.height(8.dp))
                        SettingsInfoRow(stringResource(R.string.settings_last_sync), SyncStatusText.format(last)?.asString() ?: last)
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingsNavRow(
                        title = stringResource(R.string.settings_sync_details),
                        subtitle = when {
                            state.syncFailedCount > 0 -> stringResource(R.string.settings_sync_failed_view_rows, state.syncFailedCount)
                            state.syncPendingCount > 0 -> stringResource(R.string.settings_sync_pending_view_breakdown, state.syncPendingCount)
                            else -> stringResource(R.string.settings_sync_details_subtitle)
                        },
                        onClick = onOpenSyncDetails,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = !state.isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(if (state.isSyncing) R.string.settings_syncing else R.string.settings_sync_now))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }
}

/**
 * Language, on a screen of its own.
 *
 * It was previously three chips inside "Appearance & clock" — a top-level
 * preference filed under an unrelated heading, in a control built for
 * multi-select filtering. A screen costs one tap and gives the options room to
 * say what they do.
 */
@Composable
internal fun LanguageDetailScreen(onBack: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenH),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { SettingsDetailHeader(title = stringResource(R.string.settings_language), onBack = onBack) }
        item {
            SettingsSectionCardPlain {
                LanguageChoiceList()
            }
        }
        item {
            Text(
                stringResource(R.string.settings_language_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { Spacer(Modifier.height(Spacing.xxl)) }
    }
}
