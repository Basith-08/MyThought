package com.asfine.mythought.ui.auth

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.asfine.mythought.R
import com.asfine.mythought.core.AppSettingsStore
import com.asfine.mythought.data.JournalGraph
import com.asfine.mythought.reminders.*
import com.asfine.mythought.ui.components.JournalCard
import com.asfine.mythought.ui.components.WrappingRow
import java.time.*
import java.time.format.*
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun JournalPreferences() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val store = remember { AppSettingsStore(context.applicationContext) }
    val prompts by store.promptsEnabled.collectAsState(initial=false)
    val configFlow = remember { ReminderScheduler.config(context.applicationContext) }
    val config by configFlow.collectAsState(initial=null)
    var canNotify by remember { mutableStateOf(ReminderScheduler.canNotify(context)) }
    var promptFailed by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun update(transform: (ReminderConfig) -> ReminderConfig) {
        JournalGraph.scope.launch {
            try { ReminderScheduler.update(context.applicationContext,transform); failed=false }
            catch (_: Exception) { failed=true }
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify=ReminderScheduler.canNotify(context)
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if(event == Lifecycle.Event.ON_RESUME) canNotify=ReminderScheduler.canNotify(context)
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    val promptLabel=stringResource(R.string.opening_prompt)
    JournalCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.opening_prompt),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.opening_prompt_description))
            Switch(checked=prompts,onCheckedChange={ enabled ->
                JournalGraph.scope.launch {
                    try { store.setPromptsEnabled(enabled); promptFailed=false }
                    catch (_: Exception) { promptFailed=true }
                }
            },modifier=Modifier.heightIn(min=48.dp).semantics { contentDescription=promptLabel })
            if(promptFailed) Text(stringResource(R.string.preference_save_failed),color=MaterialTheme.colorScheme.error)
        }
    }
    val reminderLabel=stringResource(R.string.reminder_setting)
    val c = config
    if(c != null) JournalCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.reminder_setting),style=MaterialTheme.typography.titleMedium)
            Switch(checked=c.enabled,onCheckedChange={ enabled ->
                update { it.copy(enabled=enabled,permissionAsked=it.permissionAsked || enabled) }
                if(enabled && Build.VERSION.SDK_INT >= 33 && !canNotify && !c.permissionAsked) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },modifier=Modifier.heightIn(min=48.dp).semantics { contentDescription=reminderLabel })
            Text(stringResource(R.string.reminder_approximate),style=MaterialTheme.typography.bodySmall)
            TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={
                TimePickerDialog(context,{ _, hour, minute -> update { it.copy(hour=hour,minute=minute) } },
                    c.hour,c.minute,true).show()
            }) { Text(stringResource(R.string.reminder_time,"%02d:%02d".format(c.hour,c.minute))) }
            FilterChip(modifier=Modifier.heightIn(min=48.dp),selected=c.days.size == 7,onClick={ update { it.copy(days=(1..7).toSet()) } },
                label={ Text(stringResource(R.string.reminder_daily)) })
            FilterChip(modifier=Modifier.heightIn(min=48.dp),selected=c.days.size != 7,onClick={
                if(c.days.size == 7) update { it.copy(days=setOf(LocalDate.now().dayOfWeek.value)) }
            },label={ Text(stringResource(R.string.reminder_custom)) })
            if(c.days.size != 7) {
                WrappingRow(Modifier.fillMaxWidth()) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(modifier=Modifier.heightIn(min=48.dp),selected=day.value in c.days,onClick={
                        update { value ->
                            val days = if(day.value in value.days) value.days - day.value else value.days + day.value
                            value.copy(days=days.ifEmpty { value.days })
                        }
                    },label={ Text(day.getDisplayName(TextStyle.FULL,Locale.forLanguageTag("id"))) })
                }
                }
            }
            if(!c.enabled) Text(stringResource(R.string.reminder_off))
            else if(!canNotify) {
                Text(stringResource(R.string.reminder_blocked))
                TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))
                }) { Text(stringResource(R.string.notification_settings)) }
            }
            if(c.enabled && c.next > 0) {
                Text(stringResource(R.string.reminder_next,Instant.ofEpochMilli(c.next).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("EEEE, d MMM HH:mm z",Locale.forLanguageTag("id")))))
            }
            if(failed) Text(stringResource(R.string.reminder_save_error),color=MaterialTheme.colorScheme.error)
        }
    }
}
