package com.suhasofficially.vault.ui

import android.app.LocaleManager
import android.app.NotificationManager
import android.content.Intent
import android.os.LocaleList
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.suhasofficially.vault.R
import com.suhasofficially.vault.worker.*
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

@Composable
internal fun LanguagePreference() {
    val context = LocalContext.current
    val manager = context.getSystemService(LocaleManager::class.java) ?: return
    val tags = remember {
        buildList {
            add("")
            context.resources.getXml(R.xml.locales_config).use { xml ->
                while (xml.next() != XmlPullParser.END_DOCUMENT) {
                    if (xml.eventType == XmlPullParser.START_TAG && xml.name == "locale")
                        add(xml.getAttributeValue("http://schemas.android.com/apk/res/android", "name"))
                }
            }
        }
    }
    val system = stringResource(R.string.language_default)
    fun label(tag: String) = if (tag.isBlank()) system else Locale.forLanguageTag(tag).let { it.getDisplayName(it) }
    var visible by remember { mutableStateOf(false) }
    SettingsDetailItemInGroup(Icons.Default.Translate, stringResource(R.string.app_language),
        label(manager.applicationLocales.toLanguageTags())) { visible = true }
    if (visible) AlertDialog(onDismissRequest = { visible = false },
        title = { Text(stringResource(R.string.app_language)) }, confirmButton = {},
        text = { Column {
            tags.forEach { tag ->
                TextButton(onClick = {
                    visible = false
                    manager.applicationLocales = LocaleList.forLanguageTags(tag)
                }) { Text(label(tag)) }
            }
            Text(stringResource(R.string.translation_note))
        } })
}

@Composable
internal fun NotificationControls() {
    val context = LocalContext.current
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    var quiet by remember { mutableStateOf(quietBackup(context)) }
    var channels by remember { mutableStateOf(manager.notificationChannels) }
    LifecycleResumeEffect(context) {
        registerChannels(context)
        channels = manager.notificationChannels
        onPauseOrDispose { }
    }
    ListItem(headlineContent = { Text(stringResource(R.string.quiet_backup)) },
        supportingContent = { Text(stringResource(R.string.quiet_info)) },
        trailingContent = { Switch(checked = quiet, onCheckedChange = {
            quiet = it
            context.getSharedPreferences("vault_prefs", 0).edit().putBoolean(QUIET_BACKUP, it).apply()
        }) })
    Text(stringResource(R.string.alert_settings), style = MaterialTheme.typography.bodySmall)
    Alert.entries.forEach { kind ->
        val channel = channels.find { it.id == kind.channel } ?: return@forEach
        val muted = kind == Alert.BACKUP && quiet
        val on = stringResource(R.string.channel_on)
        val off = stringResource(R.string.channel_off)
        val detail = if (!manager.areNotificationsEnabled() || channel.importance == NotificationManager.IMPORTANCE_NONE)
            stringResource(R.string.blocked_channel)
        else stringResource(R.string.channel_state, if (channel.sound != null && !muted) on else off,
            if (channel.shouldVibrate() && !muted) on else off)
        SettingsDetailItemInGroup(Icons.Default.Notifications, stringResource(kind.label), detail) {
            val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, kind.channel)
            if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
            else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }
    }
}
