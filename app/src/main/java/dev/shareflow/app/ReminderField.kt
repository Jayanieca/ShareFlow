package dev.shareflow.app

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date

internal fun reminderLabel(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReminderField(value: Long?, enabled: Boolean, onChange: (Long?) -> Unit) {
    val context = LocalContext.current
    var chooseDate by rememberSaveable { mutableStateOf(false) }
    var chosenDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var notifications by remember { mutableStateOf(LinkReminders.notificationsEnabled(context)) }
    var exact by remember { mutableStateOf(LinkReminders.hasExactAccess(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifications = LinkReminders.notificationsEnabled(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notifications = LinkReminders.notificationsEnabled(context)
        exact = LinkReminders.hasExactAccess(context)
    }

    fun openSettings(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            error = "Open your phone’s Settings to change ShareFlow’s reminder permissions."
        }
    }

    val zone = ZoneId.systemDefault()
    val start = value?.let { Instant.ofEpochMilli(it).atZone(zone) }
        ?: ZonedDateTime.now(zone).plusMinutes(5)
    if (chooseDate) {
        DisposableEffect(context) {
            val dialog = DatePickerDialog(
                context,
                { _, year, month, day ->
                    chosenDay = LocalDate.of(year, month + 1, day).toEpochDay()
                    chooseDate = false
                },
                start.year, start.monthValue - 1, start.dayOfMonth,
            )
            dialog.datePicker.minDate = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
            dialog.setOnCancelListener { chooseDate = false }
            dialog.show()
            onDispose { dialog.dismiss() }
        }
    }
    val day = chosenDay
    if (day != null) {
        DisposableEffect(context, day) {
            val dialog = TimePickerDialog(
                context,
                { _, hour, minute ->
                    chosenDay = null
                    val local = LocalDate.ofEpochDay(day).atTime(LocalTime.of(hour, minute))
                    val selected = local.atZone(zone)
                    val timestamp = selected.toInstant().toEpochMilli()
                    error = when {
                        selected.toLocalDateTime() != local ->
                            "That time is skipped by the clock change. Choose another time."
                        timestamp <= System.currentTimeMillis() -> "Choose a date and time in the future."
                        else -> null
                    }
                    if (error == null) {
                        onChange(timestamp)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                start.hour, start.minute, android.text.format.DateFormat.is24HourFormat(context),
            )
            dialog.setOnCancelListener { chosenDay = null }
            dialog.show()
            onDispose { dialog.dismiss() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Reminder (optional)", style = MaterialTheme.typography.titleSmall)
        value?.let { Text(reminderLabel(it)) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = enabled, onClick = {
                error = null
                chooseDate = true
            }) {
                Text(if (value == null) "Set date and time" else "Change date and time")
            }
            if (value != null) {
                TextButton(enabled = enabled, onClick = {
                    error = null
                    onChange(null)
                }) { Text("Remove reminder") }
            }
        }
        if (value != null && !notifications) {
            Text("Turn on ShareFlow notifications to receive this reminder.")
            TextButton(enabled = enabled, onClick = {
                openSettings(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }) { Text("Notification settings") }
        }
        if (value != null && !exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Text("Android may deliver this reminder later without exact alarm access.")
            TextButton(enabled = enabled, onClick = {
                openSettings(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData("package:${context.packageName}".toUri()),
                )
            }) { Text("Allow precise reminders") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
