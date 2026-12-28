package com.suhasofficially.vault.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.R
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers

// Keep the form open until Room accepts the write. Never return an ID on a failed save.
internal class FormWriter(private val scope: CoroutineScope, private val context: Context) {
    var busy by mutableStateOf(false)
        private set

    fun <T> submit(write: suspend () -> T, onSuccess: (T) -> Unit) {
        if (busy) return
        busy = true
        scope.launch(Dispatchers.Main.immediate) {
            val result = try {
                write()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: com.suhasofficially.vault.data.DuplicateCategory) {
                Toast.makeText(context, R.string.category_exists, Toast.LENGTH_LONG).show()
                return@launch
            } catch (_: Exception) {
                Toast.makeText(context, R.string.post_failed, Toast.LENGTH_LONG).show()
                return@launch
            } finally {
                busy = false
            }
            onSuccess(result)
        }
    }
}

@Composable
internal fun rememberFormWriter(): FormWriter {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    return remember(scope, context) { FormWriter(scope, context) }
}

internal enum class SetupField { Account, Destination, Category }

// This window belongs to the draft. The parent dialog and its scroll position stay mounted.
@Composable
internal fun TransactionSetup(
    field: SetupField,
    type: String,
    viewModel: MainViewModel,
    onCancel: () -> Unit,
    onCreated: (String) -> Unit
) {
    val writer = rememberFormWriter()
    val close = { if (!writer.busy) onCancel() }
    Dialog(onDismissRequest = close, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false
    )) {
        if (field == SetupField.Category) {
            AddEditCategoryScreen(
                initialType = type, fixedType = true, saving = writer.busy,
                accentColor = MaterialTheme.colorScheme.primary,
                onDismiss = close, onSave = { category ->
                    writer.submit({ viewModel.createCategory(category) }, onCreated)
                }
            )
        } else AddAccountScreen(viewModel, onBack = close, onCreated = onCreated)
    }
}
