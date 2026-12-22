package com.suhasofficially.vault.ui

import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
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

/** Show the source warning as well while translated destructive actions are in preview. */
@Composable
internal fun reviewText(@androidx.annotation.StringRes id: Int): String {
    val context = LocalContext.current
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val message = stringResource(id)
    if (locale.language == "en") return message
    val original = remember(context, id) {
        val configuration = android.content.res.Configuration(context.resources.configuration)
        configuration.setLocale(Locale.ENGLISH)
        context.createConfigurationContext(configuration).getString(id)
    }
    return if (original == message) message else message + "\n\n" + original
}

@Composable
internal fun LanguagePreference(onClick: () -> Unit) {
    val manager = LocalContext.current.getSystemService(LocaleManager::class.java) ?: return
    val locale = manager.applicationLocales[0]
    SettingsDetailItemInGroup(Icons.Default.Translate, stringResource(R.string.app_language),
        locale?.getDisplayName(locale) ?: stringResource(R.string.language_default), onClick = onClick)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageScreen(onBack: () -> Unit) {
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
    val current = manager.applicationLocales.toLanguageTags()
    var requested by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.app_language)) }, navigationIcon = {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.ui_back)) }
        })
    }) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
            Modifier.fillMaxSize().padding(padding).elasticScroll(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(stringResource(R.string.language_preview), Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            items(tags.size, key = { tags[it] }) { index ->
                val tag = tags[index]
                val selected = tag == current
                val native = label(tag)
                val translated = Locale.forLanguageTag(tag).displayName
                Surface(shape = MaterialTheme.shapes.large,
                    color = if (selected) colors.primary.copy(alpha = .13f) else colors.surfaceVariant) {
                    Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                        if (!selected) requested = tag
                    }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(native, style = MaterialTheme.typography.titleMedium)
                            if (selected || (tag.isNotBlank() && native != translated))
                                Text(if (selected) stringResource(R.string.plan_current) else translated,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) colors.primary else colors.onSurfaceVariant)
                        }
                        RadioButton(selected, onClick = null)
                    }
                }
            }
        }
    }
    requested?.let { tag ->
        AlertDialog(onDismissRequest = { requested = null },
            title = { Text(stringResource(R.string.language_switch, label(tag))) },
            text = { Text(stringResource(R.string.language_preview)) },
            confirmButton = { Button(onClick = {
                requested = null
                context.languageHistory().edit().putString("previous",current)
                    .putString("selected",tag).putString("revert",context.getString(R.string.language_revert)).apply()
                manager.applicationLocales = LocaleList.forLanguageTags(tag)
            }) { Text(stringResource(R.string.language_confirm)) } },
            dismissButton = { TextButton(onClick = { requested = null }) { Text(stringResource(R.string.common_cancel)) } })
    }
}

private fun android.content.Context.languageHistory() = getSharedPreferences("language_change",0)

@Composable
internal fun LanguageRevertDialog() {
    val context = LocalContext.current
    val prefs = context.languageHistory()
    val manager = context.getSystemService(LocaleManager::class.java) ?: return
    var requested by remember(prefs) { mutableStateOf(prefs.getString("selected",null)) }
    // Choosing System can leave the effective language unchanged, so recreation alone is insufficient.
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            requested = prefs.getString("selected",null)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    if (!prefs.contains("previous") || requested != manager.applicationLocales.toLanguageTags()) return
    fun finish(revert: Boolean) {
        val old = prefs.getString("previous","").orEmpty()
        prefs.edit().clear().apply()
        requested = null
        if (revert) manager.applicationLocales = LocaleList.forLanguageTags(old)
    }
    AlertDialog(onDismissRequest = { finish(false) },
        title = { Text(stringResource(R.string.language_keep)) },
        text = { Text(stringResource(R.string.language_again)) },
        confirmButton = { Button(onClick = { finish(false) }) { Text(stringResource(R.string.language_stay)) } },
        dismissButton = { TextButton(onClick = { finish(true) }) {
            Text(prefs.getString("revert", null) ?: stringResource(R.string.language_revert))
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
    // Release notifications and their Android channel link live in Vault updates.
    Alert.entries.filterNot { it == Alert.RELEASE }.forEach { kind ->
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
