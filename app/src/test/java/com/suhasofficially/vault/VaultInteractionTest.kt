package com.suhasofficially.vault

import android.app.Activity
import android.content.Intent
import android.graphics.Rect
import android.provider.DocumentsContract
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import com.suhasofficially.vault.data.model.Account
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayOutputStream
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.utils.BackupPreferences
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "w450dp-h1000dp-256dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VaultInteractionTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as VaultApplication

    @Test fun bottomActionIsInsideTheActualDisplayEvenWhenItsParentExtendsPastIt() {
        var tapped = 0
        rule.setContent {
            VaultTheme {
                Box(Modifier.fillMaxSize().offset(y = 112.dp)) {
                    FloatingForm(action = {
                        FloatingAction({ tapped++ }, Modifier.testTag("action")) { Text("Save") }
                    }) {
                        Spacer(Modifier.height(1600.dp))
                        Text("Final field")
                    }
                }
            }
        }
        rule.onNodeWithText("Final field").performScrollTo().assertIsDisplayed()
        val action = rule.onNodeWithTag("action").assertIsDisplayed()
        val bounds = action.getUnclippedBoundsInRoot()
        val screen = rule.runOnIdle {
            val decor = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
            val frame = Rect()
            decor.getWindowVisibleDisplayFrame(frame)
            val origin = IntArray(2)
            decor.getLocationOnScreen(origin)
            with(rule.density) { (frame.bottom - origin[1]).toDp() }
        }
        assertTrue("Action $bounds must clear the screen edge $screen", bounds.bottom + 47.dp <= screen)
        assertTrue(rule.onNodeWithText("Final field").getUnclippedBoundsInRoot().bottom <= bounds.top)
        action.performTouchInput { click() }
        rule.runOnIdle { assertEquals(1, tapped) }
    }

    @Test fun tourIsInteractiveAndNeverPostsAPayment() {
        var finished = false
        rule.setContent { VaultTheme { OnboardingScreen({ fail() }, { finished = true }) } }
        fun next() {
            rule.onNodeWithTag("tourNext").performClick()
            rule.waitForIdle()
        }
        rule.onNodeWithTag("tourMask").performClick()
        rule.onNodeWithText("•••••").assertExists()
        next()
        rule.onNodeWithTag("tourRecord").performClick()
        rule.onNodeWithTag("tourBalance").assertTextContains("4,880", substring = true)
        next()
        rule.onNodeWithTag("tourLeft").assertTextContains("480", substring = true)
        rule.onNodeWithTag("tourLimit").performSemanticsAction(SemanticsActions.SetProgress) { it(1000f) }
        rule.onNodeWithTag("tourLeft").assertTextContains("880", substring = true)
        rule.onNodeWithTag("tourRecord").performClick()
        rule.onNodeWithTag("tourLeft").assertTextContains("1,000", substring = true)
        next()
        rule.onNodeWithText(app.getString(R.string.ui_backup_your_data)).performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.ui_create_local_backups_anytime_enable_scheduled_automatic)).assertExists()
        next()
        assertTrue(finished)
        assertTrue(runBlocking { app.database.transactionDao().getAll().first().isEmpty() })
    }

    @Test fun skipOpensSetupAndDoesNotCompleteConsent() {
        var skipped = false
        rule.setContent { VaultTheme(darkTheme = false) { OnboardingScreen({ skipped = true }, { fail() }) } }
        rule.onNodeWithTag("tourSkip").performClick()
        assertTrue(skipped)
        assertFalse(com.suhasofficially.vault.utils.OnboardingManager.isOnboardingCompleted(app))
    }

    @Test fun destinationButtonsLaunchTheCorrectPickerAndCancellationPreservesPreferences() {
        val prefs = BackupPreferences(app)
        val old = "content://example/tree/Documents"
        prefs.backupFolderUri = old
        val launches = mutableListOf<Intent>()
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                    input: I, options: ActivityOptionsCompat?) {
                    launches += contract.createIntent(app, input)
                    dispatchResult(requestCode, Activity.RESULT_CANCELED, null)
                }
            }
        }
        val vm = MainViewModel(app)
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                VaultTheme { DataBackupScreen(vm, {}, {}) }
            }
        }
        showSchedule()
        rule.onNodeWithTag("scheduleFolder").performScrollTo().performClick()
        rule.onNodeWithTag("backupDestination").performClick()
        assertEquals(listOf(Intent.ACTION_OPEN_DOCUMENT_TREE, Intent.ACTION_OPEN_DOCUMENT_TREE),
            launches.map { it.action })
        assertEquals(old, prefs.backupFolderUri)
        rule.onNode(hasText("Google Drive") and hasClickAction()).assertDoesNotExist()
        rule.onNode(hasText(app.getString(R.string.drive_local)) and hasClickAction()).assertDoesNotExist()
        rule.onNodeWithTag("folderOptions").performScrollTo().performClick()
        rule.onNodeWithTag("scheduleDrive").performClick()
        assertEquals(3, launches.size)
        assertNotEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, launches.last().action)
        assertFalse(prefs.isScheduledBackupEnabled)
        assertNull(prefs.driveAccount)
        assertFalse(prefs.useDrive)
        assertEquals(old, prefs.backupFolderUri)
    }

    @Test fun setupKeepsTheNameAndRequiresEveryPrivacyAcknowledgement() {
        val vm = MainViewModel(app)
        var finished = false
        rule.setContent { VaultTheme { OnboardingSetupScreen(vm, { finished = true }, {}) } }
        rule.onNodeWithText(app.getString(R.string.ui_next)).assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextInput("Sam")
        rule.onNodeWithText(app.getString(R.string.ui_next)).assertIsEnabled().performClick()
        rule.onNodeWithText(app.getString(R.string.ui_i_agree)).assertIsNotEnabled()
        rule.onNodeWithContentDescription(app.getString(R.string.ui_back)).performClick()
        rule.onNodeWithText("Sam").assertExists()
        rule.onNodeWithText(app.getString(R.string.ui_next)).performClick()
        val acknowledgements = rule.onAllNodes(isToggleable()).assertCountEquals(3)
        for (i in 0..2) acknowledgements[i].performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.ui_i_agree)).assertIsEnabled().performClick()
        rule.onNodeWithText(app.getString(R.string.extra_get_started)).assertIsDisplayed().performClick()
        assertTrue(finished)
        assertTrue(com.suhasofficially.vault.utils.OnboardingManager.isOnboardingCompleted(app))
    }

    private fun showSchedule() {
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("backupSwitch"))
        rule.onNodeWithTag("backupSwitch").performScrollTo()
    }

    private fun awaitProfile(condition: () -> Boolean) {
        // Resume viewModelScope callbacks queued by Room and image IO on the paused Android looper.
        rule.waitUntil(8000) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            condition()
        }
    }

    @Test fun firstRunRestoresAStandalonePhotoAndProfileOnlyAfterConfirmation() {
        val vm = MainViewModel(app)
        val image = java.io.File(app.cacheDir, "source.jpg")
        val avatar = android.graphics.Bitmap.createBitmap(1200, 800, android.graphics.Bitmap.Config.ARGB_8888)
        avatar.eraseColor(0xFF87AF19.toInt())
        image.outputStream().use { assertTrue(avatar.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)) }
        avatar.recycle()
        var saved = false
        vm.updateProfile("ಸಹಸ್ Rao", Uri.fromFile(image).toString()) { saved = true }
        awaitProfile { saved }
        val owned = java.io.File(requireNotNull(Uri.parse(vm.userPhoto.value).path))
        assertNotEquals(image, owned)
        assertTrue(image.delete())
        val file = java.io.File(app.cacheDir, "first-run.vault")
        runBlocking { vm.writeZipBackupToStream(file.outputStream(), app) }
        java.util.zip.ZipFile(file).use { archive ->
            val data = archive.getInputStream(archive.getEntry("backup_data.json")).bufferedReader().use { it.readText() }
            val profile = org.json.JSONObject(data).getJSONObject("profile")
            assertEquals("ಸಹಸ್ Rao", profile.getString("name"))
            assertTrue(profile.getString("photoJpeg").isNotEmpty())
            assertFalse(data.contains(owned.name))
        }
        assertTrue(owned.delete())
        vm.updateProfile("New install", "")
        var finished = false
        var pick = false
        backupPicker(vm, content = { FirstRun(vm) { finished = true } }) { request ->
            assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.action)
            if (pick) Uri.fromFile(file) else null
        }
        rule.onNodeWithTag("tourRestore").assertIsDisplayed().performClick()
        rule.onNodeWithTag("tourNext").assertIsDisplayed()
        assertFalse(finished)
        pick = true
        rule.onNodeWithTag("tourRestore").performClick()
        rule.onNodeWithText(app.getString(R.string.ui_i_agree)).assertIsNotEnabled()
        val checks = rule.onAllNodes(isToggleable()).assertCountEquals(3)
        for (index in 0..2) checks[index].performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.ui_i_agree)).performClick()
        assertEquals("New install", vm.userName.value)
        assertFalse(com.suhasofficially.vault.utils.OnboardingManager.isOnboardingCompleted(app))
        rule.onNodeWithTag("reviewBackup").performClick()
        rule.waitUntil(8000) { rule.onAllNodesWithTag("confirmRestore").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("confirmRestore").performClick()
        awaitProfile { vm.setupRestore.value != com.suhasofficially.vault.viewmodel.SetupRestore.WORKING }
        assertEquals(com.suhasofficially.vault.viewmodel.SetupRestore.COMPLETE, vm.setupRestore.value)
        rule.waitForIdle()
        assertTrue(finished)
        assertTrue(com.suhasofficially.vault.utils.OnboardingManager.isOnboardingCompleted(app))
        val reopened = MainViewModel(app)
        assertEquals("ಸಹಸ್ Rao", reopened.userName.value)
        val restored = requireNotNull(android.graphics.BitmapFactory.decodeFile(Uri.parse(reopened.userPhoto.value).path))
        assertEquals(640, restored.width)
        assertTrue(restored.height in 425..428)
        assertTrue(android.graphics.Color.green(restored.getPixel(30, 30)) > 150)
        restored.recycle()
    }

    @Test fun corruptAvatarLeavesSetupOpenAndLegacyPhotoLinksAreNeverOpened() {
        val vm = MainViewModel(app)
        vm.updateProfile("Keep me", "")
        val file = java.io.File(app.cacheDir, "legacy.vault")
        val profile = org.json.JSONObject().put("name", "Restored").put("photoJpeg", "dGVzdA==")
        val data = org.json.JSONObject().put("accounts", org.json.JSONArray())
            .put("transactions", org.json.JSONArray()).put("profile", profile)
        file.writeText(data.toString())
        vm.restoreData(Uri.fromFile(file), app, duringSetup = true)
        awaitProfile { vm.setupRestore.value == com.suhasofficially.vault.viewmodel.SetupRestore.FAILED }
        assertFalse(com.suhasofficially.vault.utils.OnboardingManager.isOnboardingCompleted(app))
        assertEquals("Keep me", vm.userName.value)
        profile.remove("photoJpeg")
        profile.put("photo", "content://other.device/missing")
        file.writeText(data.toString())
        vm.restoreData(Uri.fromFile(file), app, duringSetup = true)
        awaitProfile { vm.setupRestore.value == com.suhasofficially.vault.viewmodel.SetupRestore.COMPLETE }
        assertEquals("Restored", vm.userName.value)
        assertEquals("", vm.userPhoto.value)
    }

    @Test fun emptyHomeCanPreloadBeforeComposeSubscribes() {
        val vm = MainViewModel(app)
        val placeholder = vm.budgetSnapshot.value
        runBlocking(kotlinx.coroutines.Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(8_000L) { vm.primeHome() }
        }
        assertTrue(vm.isLedgerLoaded(vm.ledger.value))
        assertNotSame(placeholder, vm.budgetSnapshot.value)
        assertTrue(vm.accounts.value.isEmpty())
        val cached = vm.ledger.value
        val target = LaunchTarget()
        rule.setContent { CompositionLocalProvider(LocalLaunchTarget provides target) { HomeScreen(vm) } }
        awaitProfile { target.dataReady }
        assertSame(cached, vm.ledger.value)
    }

    @Test fun emptyHomeReachesTheLaunchDestinationAfterRoomLoads() {
        val vm = MainViewModel(app)
        val target = LaunchTarget()
        val placeholder = vm.budgetSnapshot.value
        rule.setContent { CompositionLocalProvider(LocalLaunchTarget provides target) { HomeScreen(vm) } }
        awaitProfile { target.dataReady }
        assertTrue(target.size > 0f)
        assertNotSame(placeholder, vm.budgetSnapshot.value)
        assertTrue(vm.ledger.value.transactions.isEmpty())
    }

    @Test fun populatedHomeUsesSavedLedgerBeforeRevealingTheHeader() {
        val account = Account("launch", "Savings", "bank", 90.0, "wallet", "#336699")
        val entry = com.suhasofficially.vault.data.model.VaultTransaction(
            "launch-row", "Coffee", amount = 10.0, type = "expense", category = "Food",
            accountId = account.id, date = System.currentTimeMillis().toString()
        )
        runBlocking {
            app.database.accountDao().insert(account)
            app.database.transactionDao().restore(entry)
        }
        val vm = MainViewModel(app)
        val target = LaunchTarget()
        rule.setContent { CompositionLocalProvider(LocalLaunchTarget provides target) { HomeScreen(vm) } }
        awaitProfile { target.dataReady }
        assertEquals(account, vm.accounts.value.single())
        assertEquals(entry, vm.ledger.value.transactions.single())
        assertEquals(10.0, vm.budgetSnapshot.value.spentByCategory.getValue("Food"), .001)
    }

    @Test fun swipingBetweenAccountsUpdatesTheAccessiblePageIndicator() {
        val first = Account("a", "Savings", "bank", 90.0, "wallet", "#336699")
        val second = first.copy(id = "b", name = "Travel")
        runBlocking {
            app.database.accountDao().insert(first)
            app.database.accountDao().insert(second)
        }
        val vm = MainViewModel(app)
        val target = LaunchTarget()
        rule.setContent { CompositionLocalProvider(LocalLaunchTarget provides target) { HomeScreen(vm) } }
        awaitProfile { target.dataReady && vm.accounts.value.size == 2 }
        rule.onNodeWithContentDescription(app.getString(R.string.display_account_of, 1, 2)).assertIsDisplayed()
        val pager = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange)
        rule.onNode(pager and hasScrollToIndexAction()).performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithContentDescription(app.getString(R.string.display_account_of, 2, 2)).assertIsDisplayed()
        rule.onNodeWithText(vm.accounts.value.last().name).assertIsDisplayed()
    }

    @Test fun draggingPastEitherEndRevealsAnEdgeAndReleasingClosesIt() {
        lateinit var host: android.view.View
        rule.setContent {
            host = androidx.compose.ui.platform.LocalView.current
            Box(Modifier.size(200.dp).testTag("edgeList").background(Color.Black)) {
                LazyColumn(Modifier.fillMaxSize().elasticScroll()) {
                    items(12) { Box(Modifier.fillMaxWidth().height(50.dp).background(Color.Red)) }
                }
            }
        }
        val list = rule.onNodeWithTag("edgeList")
        // Draw the actual Compose hierarchy into a software canvas. A paused
        // Robolectric window does not dispatch hardware frame-commit callbacks.
        fun pixelAt(y: Int) = rule.runOnIdle {
            val frame = android.graphics.Bitmap.createBitmap(host.width, host.height, android.graphics.Bitmap.Config.ARGB_8888)
            host.draw(android.graphics.Canvas(frame))
            frame.getPixel(60, y).also { frame.recycle() }
        }
        fun pullAndRelease(y: Int, step: Float) {
            assertEquals(Color.Red.toArgb(), pixelAt(y))
            list.performTouchInput {
                down(center)
                moveBy(Offset(0f, step))
                moveBy(Offset(0f, step))
            }
            assertEquals(Color.Black.toArgb(), pixelAt(y))
            list.performTouchInput { up() }
            rule.mainClock.advanceTimeBy(1000)
            assertEquals(Color.Red.toArgb(), pixelAt(y))
        }
        pullAndRelease(5, 60f)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(11)
        pullAndRelease(list.fetchSemanticsNode().size.height - 5, -60f)
    }

    @Test fun edgeSpringReturnsToRestAfterReleaseAndCanBeInterrupted() {
        lateinit var spring: EdgeSpring
        rule.setContent {
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            spring = androidx.compose.runtime.remember { EdgeSpring(84f, scope) }
        }
        val finger = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        val drag = androidx.compose.ui.geometry.Offset(0f, 100f)
        rule.mainClock.autoAdvance = false
        try {
            rule.runOnIdle {
                spring.onPostScroll(drag, drag, finger)
                spring.release()
            }
            rule.mainClock.advanceTimeBy(80)
            rule.runOnIdle {
                assertTrue(spring.displacement > 0f)
                spring.onPostScroll(drag, drag, finger)
            }
            rule.mainClock.advanceTimeBy(1000)
            rule.runOnIdle {
                assertTrue(spring.displacement > 0f)
                spring.release()
            }
            rule.mainClock.advanceTimeBy(1000)
            rule.runOnIdle { assertEquals(0f, spring.displacement, .001f) }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun walletStaysIntactFromTheColourSweepToTheMeasuredHeader() {
        val target = LaunchTarget().apply { centerX = 64f; centerY = 78f; size = 112f }
        val mark = VaultLaunchMark(app, target)
        mark.layout(0, 0, 480, 960)
        val bitmap = android.graphics.Bitmap.createBitmap(480, 960, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        fun frame(t: Float) {
            bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
            mark.progress = t
            mark.draw(canvas)
        }
        frame(.65f)
        val panel = IntArray(240 * 240)
        bitmap.getPixels(panel, 0, 240, 120, 360, 240, 240)
        assertTrue(panel.any { it == android.graphics.Color.WHITE })
        assertTrue(panel.any { it == android.graphics.Color.BLACK })
        assertTrue(panel.any { it == 0xFFC6FF00.toInt() })
        frame(.995f)
        assertEquals(0, bitmap.getPixel(240, 480))
        val header = IntArray(112 * 112)
        bitmap.getPixels(header, 0, 112, 8, 22, 112, 112)
        assertTrue(header.any { it == 0xFFC6FF00.toInt() })
        assertTrue(header.any { it == android.graphics.Color.WHITE })
        // A temporarily unmeasured header must restore the logo in the centre,
        // even if its last recorded coordinates still point at the toolbar.
        target.size = 0f
        frame(.90f)
        val centre = IntArray(192 * 192)
        bitmap.getPixels(centre, 0, 192, 144, 384, 192, 192)
        assertTrue(centre.any { it == 0xFFC6FF00.toInt() })
        assertTrue(centre.any { it == android.graphics.Color.WHITE })
        assertEquals(0, bitmap.getPixel(64, 78))
        frame(1f)
        assertEquals(0, bitmap.getPixel(64, 78))
        bitmap.recycle()
    }

    private fun backupPicker(
        vm: MainViewModel,
        content: @androidx.compose.runtime.Composable () -> Unit = { DataBackupScreen(vm, {}, {}) },
        result: (Intent) -> Uri?
    ) {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                    input: I, options: ActivityOptionsCompat?) {
                    val uri = result(contract.createIntent(app, input))
                    if (uri == null) dispatchResult(requestCode, Activity.RESULT_CANCELED, null)
                    else dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION))
                }
            }
        }
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                VaultTheme { content() }
            }
        }
    }

    // A provider with no optional metadata for the directory itself. Writes must use
    // the returned document URI, not a filesystem path derived from the display name.
    class FolderProvider : android.content.ContentProvider() {
        val file by lazy { java.io.File(requireNotNull(context).cacheDir, "from-tree.vault") }
        private var name = ""
        override fun onCreate() = true
        override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
            if (method != "android:createDocument") return null
            name = requireNotNull(extras?.getString(DocumentsContract.Document.COLUMN_DISPLAY_NAME))
            val parent = requireNotNull(extras?.getParcelable("uri", Uri::class.java))
            return Bundle().apply {
                putParcelable("uri", DocumentsContract.buildDocumentUriUsingTree(parent, "new-file"))
            }
        }
        override fun openFile(uri: Uri, mode: String) =
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?): MatrixCursor {
            val fields = requireNotNull(projection)
            return MatrixCursor(fields).apply {
                if (uri.lastPathSegment == "new-file") addRow(fields.map {
                    when (it) {
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME -> name
                        DocumentsContract.Document.COLUMN_SIZE -> file.length()
                        else -> null
                    }
                })
            }
        }
        override fun getType(uri: Uri): String = "application/octet-stream"
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?,
            selectionArgs: Array<out String>?) = 0
    }

    @Test fun manualDrivePickerBacksUpAndRestoresWithoutApiConsent() {
        manualRoundTrip("drive", true)
    }

    @Test fun localFilePickerBacksUpAndRestoresWhileScheduledDriveIsSelected() {
        val prefs = BackupPreferences(app)
        prefs.connectDrive("scheduled@example.com")
        prefs.pickerAccount = "other@example.com"
        prefs.useDrive = true
        manualRoundTrip("local", false)
        assertEquals("scheduled@example.com", prefs.driveAccount)
        assertEquals(prefs.driveAccount, prefs.googleAccountEmail)
        assertTrue(prefs.useDrive)
    }

    private fun manualRoundTrip(tag: String, expectDrive: Boolean) {
        val authority = "vault.test.manual"
        val document = DocumentsContract.buildDocumentUri(authority, "new-file")
        val controller = org.robolectric.Robolectric.buildContentProvider(FolderProvider::class.java).create(authority)
        try {
            val file = controller.get().file
            val sample = Account("picker", "Test bank", "Savings", 432.10, "bank", "#557722")
            val dao = app.database.accountDao()
            runBlocking { dao.insert(sample) }
            val actions = mutableListOf<String?>()
            val vm = MainViewModel(app)
            backupPicker(vm) { intent ->
                actions += intent.action
                assertTrue(intent.hasCategory(Intent.CATEGORY_OPENABLE))
                val start = intent.getParcelableExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri::class.java)
                if (expectDrive) assertEquals("com.google.android.apps.docs.storage", start?.authority)
                else assertNull(start)
                if (intent.action == Intent.ACTION_CREATE_DOCUMENT) {
                    assertTrue(intent.getStringExtra(Intent.EXTRA_TITLE)?.endsWith(".vault") == true)
                } else assertEquals("*/*", intent.type)
                document
            }
            rule.onNodeWithTag(tag + "Backup").performScrollTo().performClick()
            rule.waitUntil(6000) {
                runCatching { java.util.zip.ZipFile(file).use { it.getEntry("backup_data.json") != null } }.getOrDefault(false)
            }
            runBlocking { dao.delete(sample) }
            rule.onNodeWithTag(tag + "Restore").performScrollTo().performClick()
            rule.onNodeWithTag("reviewBackup").assertIsDisplayed()
            assertNull(runBlocking { dao.getById(sample.id) })
            rule.onNodeWithTag("reviewBackup").performClick()
            rule.waitUntil(8000) { rule.onAllNodesWithTag("confirmRestore").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("confirmRestore").performClick()
            rule.waitUntil(6000) {
                shadowOf(android.os.Looper.getMainLooper()).idle()
                !vm.restoreInProgress.value && runBlocking { dao.getById(sample.id) == sample }
            }
            assertEquals(listOf(Intent.ACTION_CREATE_DOCUMENT, Intent.ACTION_OPEN_DOCUMENT), actions)
            assertNull(BackupPreferences(app).backupFolderUri)
        } finally { controller.shutdown() }
    }

    @Test fun backupNowWritesAReadableArchiveInTheFolderChosenFromThePicker() {
        checkBackupArchive("vault.test.documents", false)
    }

    @Test fun choosingADriveFolderReplacesDirectModeAndWritesThroughThePickerGrant() {
        BackupPreferences(app).connectDrive("scheduled@example.com", select = true)
        checkBackupArchive("com.google.android.apps.docs.storage", true)
    }

    private fun checkBackupArchive(authority: String, drive: Boolean) {
        val tree = DocumentsContract.buildTreeDocumentUri(authority, "backup-folder")
        val controller = org.robolectric.Robolectric.buildContentProvider(FolderProvider::class.java).create(authority)
        try {
            val prefs = BackupPreferences(app)
            val sample = Account("manual", "Cash", "Savings", 210.0, "bank", "#557722")
            runBlocking { app.database.accountDao().insert(sample) }
            backupPicker(MainViewModel(app)) { tree }
            showSchedule()
            rule.onNodeWithTag("scheduleFolder").performScrollTo().performClick()
            assertFalse(prefs.useDrive)
            assertEquals(drive, prefs.driveTree)
            assertEquals(tree.toString(), prefs.backupFolderUri)
            if (drive) assertEquals("scheduled@example.com", prefs.driveAccount)
            rule.onNodeWithTag("backupNow").performScrollTo().assertIsEnabled().performClick()
            rule.waitUntil(6000) { prefs.lastBackupTime > 0L }
            assertTrue(prefs.lastBackupPath?.endsWith(".vault") == true)
            assertFalse(prefs.lastBackupSize.isNullOrBlank())
            java.util.zip.ZipFile(controller.get().file).use { zip ->
                val data = zip.getInputStream(zip.getEntry("backup_data.json")).bufferedReader().use { it.readText() }
                val accounts = org.json.JSONObject(data).getJSONArray("accounts")
                assertEquals(sample.id, accounts.getJSONObject(0).getString("id"))
                assertEquals(sample.balance, accounts.getJSONObject(0).getDouble("balance"), 0.0)
            }
        } finally { controller.shutdown() }
    }

    @Test fun theAndroidLaunchWindowAndFirstSwirlFrameShareTheSameArtwork() {
        val size = 240
        val frame = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(frame)
        fun pixels() = IntArray(size * size).also { frame.getPixels(it, 0, size, 0, 0, size, size) }
        canvas.drawColor(android.graphics.Color.BLACK)
        val nativeIcon = requireNotNull(app.getDrawable(R.drawable.vault_launch))
        nativeIcon.setBounds(0, 0, size, size)
        nativeIcon.draw(canvas)
        val first = pixels()
        val prepared = runBlocking(kotlinx.coroutines.Dispatchers.Default) { LaunchArt(app) }
        val mark = VaultLaunchMark(app, prepared = prepared)
        mark.initialRadius = 76f
        mark.layout(0, 0, size, size)
        mark.draw(canvas)
        val takeover = pixels()
        // Vector and Path rasterizers can disagree by a pixel along antialiased edges.
        assertTrue(first.indices.count { first[it] == takeover[it] } > first.size * .96)
        frame.recycle()
    }

    @Test fun startupDrawsVaultColoursAndRevealsTheUnderlyingScreen() {
        val icon = app.getDrawable(R.drawable.vault_launch)
        assertTrue(icon is android.graphics.drawable.AnimatedVectorDrawable)
        val mark = VaultLaunchMark(app)
        val size = 480
        mark.layout(0, 0, size, size)
        val frame = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(frame)
        fun render(progress: Float): IntArray {
            frame.eraseColor(android.graphics.Color.MAGENTA)
            mark.progress = progress
            mark.draw(canvas)
            return IntArray(size * size).also { frame.getPixels(it, 0, size, 0, 0, size, size) }
        }
        val first = render(0f)
        val middle = render(.62f)
        for (i in listOf(0, size - 1, middle.size - size, middle.lastIndex)) {
            val corner = middle[i]
            assertTrue(android.graphics.Color.green(corner) >= 200)
            assertTrue(android.graphics.Color.red(corner) >= 130)
            assertTrue(android.graphics.Color.blue(corner) < 170)
        }
        assertEquals(android.graphics.Color.BLACK, first[0])
        assertTrue(first.any { it == 0xFFC6FF00.toInt() })
        assertTrue(middle.count { android.graphics.Color.green(it) >= 200 } > middle.size * .8)
        assertTrue(middle.any { it == 0xFFC6FF00.toInt() })
        assertTrue(middle.any { it == android.graphics.Color.WHITE })
        assertTrue(render(1f).all { it == android.graphics.Color.MAGENTA })
    }

    @Test fun dashboardAnimatesOnceWithoutRestartingAfterARecomposition() {
        val show = androidx.compose.runtime.mutableStateOf(true)
        lateinit var progress: androidx.compose.runtime.State<Float>
        rule.mainClock.autoAdvance = false
        try {
            rule.setContent { progress = rememberHomeEntrance(visible = show.value) }
            rule.mainClock.advanceTimeBy(600L)
            assertTrue(progress.value > 0f && progress.value < 1f)
            rule.mainClock.advanceTimeBy(700L)
            assertEquals(1f, progress.value, 0f)
            show.value = false
            rule.mainClock.advanceTimeByFrame()
            show.value = true
            rule.mainClock.advanceTimeBy(180L)
            assertEquals(1f, progress.value, 0f)
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun choosingAWritableTreeDoesNotRequireExtraProviderMetadata() {
        val selected = Uri.parse("content://example/tree/primary%3ADocuments%2FBackup")
        var result: Uri? = selected
        backupPicker(MainViewModel(app)) {
            assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, it.action)
            result
        }
        showSchedule()
        rule.onNodeWithTag("scheduleFolder").performClick()
        rule.onNodeWithTag("backupNow").assertIsEnabled()
        assertEquals(selected.toString(), BackupPreferences(app).backupFolderUri)
        assertTrue(app.contentResolver.persistedUriPermissions.any {
            it.uri == selected && it.isWritePermission && it.isReadPermission
        })
        result = Uri.parse("content://example/document/file")
        rule.onNodeWithTag("scheduleFolder").performClick()
        assertEquals(selected.toString(), BackupPreferences(app).backupFolderUri)
        result = null
        rule.onNodeWithTag("scheduleFolder").performClick()
        assertEquals(selected.toString(), BackupPreferences(app).backupFolderUri)
        assertFalse(BackupPreferences(app).isScheduledBackupEnabled)
    }

    @Test fun scheduleSwitchCompletesAfterSuccessfulFolderSelection() {
        val selected = Uri.parse("content://example/tree/primary%3ADocuments%2FVault")
        val prefs = BackupPreferences(app)
        backupPicker(MainViewModel(app)) { selected }
        showSchedule()
        rule.onNodeWithTag("backupSwitch").performClick()
        rule.onNodeWithTag("backupSwitch").assertIsOn()
        assertTrue(prefs.isScheduledBackupEnabled)
        assertEquals(selected.toString(), prefs.backupFolderUri)
        rule.onNodeWithTag("backupSwitch").performClick()
        assertFalse(prefs.isScheduledBackupEnabled)
    }

    @Test fun restoreOpensOneShotProviderOnlyAfterConfirmationForJsonAndZip() {
        val vm = MainViewModel(app)
        val dao = app.database.accountDao()
        val sample = Account("a", "Restored", "Savings", 437.0, "bank", "#557722")
        val zip = ByteArrayOutputStream()
        runBlocking { dao.insert(sample) }
        runBlocking { vm.writeZipBackupToStream(zip, app) }
        runBlocking { dao.delete(sample) }
        val legacy = """{
            "accounts":[{"id":"b","name":"Old","balance":51.25}],
            "transactions":[{"id":"old-tx","accountId":"b","name":"Tea","type":"expense",
                "amount":3.5,"date":"1704000000000","linkedGoalId":"null","debtId":null,"loanId":""}]
        }"""
        val selected = Uri.parse("content://example/document/backup")
        var opens = 0
        backupPicker(vm) {
            assertEquals(Intent.ACTION_OPEN_DOCUMENT, it.action)
            selected
        }
        val list = rule.onNode(hasScrollToIndexAction())
        fun chooseFile() {
            list.performScrollToNode(hasTestTag("localRestore"))
            rule.onNodeWithTag("localRestore").performScrollTo().performClick()
        }
        for ((id, bytes) in listOf("a" to zip.toByteArray(), "b" to legacy.toByteArray())) {
            opens = 0
            shadowOf(app.contentResolver).registerInputStreamSupplier(selected) {
                check(++opens == 1)
                bytes.inputStream()
            }
            chooseFile()
            rule.onNodeWithTag("reviewBackup").assertExists()
            rule.onNodeWithText(app.getString(R.string.ui_cancel)).performClick()
            assertEquals(0, opens)
            assertNull(runBlocking { dao.getById(id) })
            chooseFile()
            rule.onNodeWithTag("reviewBackup").performClick()
            rule.waitUntil(8000) { rule.onAllNodesWithTag("confirmRestore").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("confirmRestore").performClick()
            rule.waitUntil(8000) {
                shadowOf(android.os.Looper.getMainLooper()).idle()
                !vm.restoreInProgress.value && runBlocking { dao.getById(id) != null }
            }
            assertEquals(1, opens)
        }
        // The second backup is an independent snapshot. It must replace the first one.
        assertNull(runBlocking { dao.getById("a") })
        assertEquals(51.25, runBlocking { dao.getById("b")!!.balance }, 0.0)
        assertFalse(runBlocking { dao.getById("b")!!.isArchived })
        val old = runBlocking { app.database.transactionDao().getById("old-tx")!! }
        assertEquals(3.5, old.amount, 0.0)
        assertNull(old.linkedGoalId)
        assertNull(old.loanId)
        assertNull(old.debtId)
        assertNull(old.receiptImagePath)
    }

    @Test fun persistedFolderEnablesLocalBackupAndAnActiveScheduleNeedsConfirmationToSwitch() {
        val tree = android.net.Uri.parse("content://example/tree/primary%3ADocuments%2FVault")
        app.contentResolver.takePersistableUriPermission(tree,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val prefs = BackupPreferences(app)
        prefs.backupFolderUri = tree.toString()
        val next = Uri.parse("content://com.google.android.apps.docs.storage/tree/example")
        backupPicker(MainViewModel(app)) { next }
        showSchedule()
        rule.onNodeWithTag("backupNow").assertIsEnabled()
        rule.onNodeWithTag("backupSwitch").performScrollTo().performClick()
        rule.onNodeWithTag("backupSwitch").assertIsOn()
        assertTrue(BackupPreferences(app).isScheduledBackupEnabled)
        rule.onNodeWithTag("scheduleFolder").performScrollTo().performClick()
        rule.onNodeWithText(app.getString(R.string.common_cancel)).performClick()
        assertTrue(prefs.isScheduledBackupEnabled)
        assertEquals(tree.toString(), prefs.backupFolderUri)
        assertFalse(app.contentResolver.persistedUriPermissions.any { it.uri == next })
        rule.onNodeWithTag("scheduleFolder").performClick()
        rule.onNodeWithText(app.getString(R.string.ui_continue)).performClick()
        assertFalse(prefs.isScheduledBackupEnabled)
        assertFalse(prefs.useDrive)
        assertTrue(prefs.driveTree)
        assertEquals(next.toString(), prefs.backupFolderUri)
        rule.onNodeWithTag("backupNow").assertIsEnabled()
    }

    @Test fun connectedDriveAccountUsesTheRemoteDestinationWithoutAFolder() {
        val prefs = BackupPreferences(app)
        prefs.useDrive = true
        prefs.connectDrive("sample@example.com")
        val vm = MainViewModel(app)
        rule.setContent { VaultTheme { DataBackupScreen(vm, {}, {}) } }
        val drive = rule.onNode(hasText(app.getString(R.string.screen_google_drive)) and !hasClickAction()).assertIsDisplayed()
        val local = rule.onNodeWithText(app.getString(R.string.screen_local_backup)).assertIsDisplayed()
        assertTrue(drive.getUnclippedBoundsInRoot().bottom < local.getUnclippedBoundsInRoot().top)
        rule.onNodeWithText("sample@example.com").assertExists()
        showSchedule()
        rule.onNodeWithText(app.getString(R.string.drive_path), substring = true).assertExists()
        rule.onNodeWithTag("scheduledDriveRestore").assertExists()
        rule.onNodeWithTag("scheduleFolder").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("backupNow").assertIsEnabled()
        rule.onNodeWithTag("backupSwitch").performScrollTo().performClick()
        rule.onNodeWithTag("backupSwitch").assertIsOn()
        assertTrue(prefs.isScheduledBackupEnabled)
        assertNull(prefs.backupFolderUri)
        rule.onNodeWithTag("backupSwitch").performClick()
        rule.onNodeWithTag("backupSwitch").assertIsOff()
        assertFalse(prefs.isScheduledBackupEnabled)
    }

    @Test fun profileAndGeneralNotificationsDoNotDuplicateTheReleaseSwitch() {
        val vm = UpdateModel(app)
        rule.setContent {
            VaultTheme { Column { UpdatePreference(vm); NotificationControls() } }
        }
        rule.onNodeWithText(app.getString(R.string.update_check)).assertExists()
        rule.onNodeWithText(app.getString(R.string.release_notify)).assertDoesNotExist()
        rule.onNodeWithText(app.getString(R.string.quiet_backup)).assertExists()
    }

    @Test fun olderLaunchPreferenceCannotStartAGithubCheck() {
        app.updatePrefs.edit().putBoolean("automatic", true).remove("last").commit()
        val vm = UpdateModel(app)
        rule.setContent { VaultTheme { UpdateDialog(false, {}, vm) } }
        rule.waitForIdle()
        assertEquals(0, vm.message)
        assertFalse(app.updatePrefs.contains("last"))
        rule.onNodeWithTag("otaContent").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "w360dp-h480dp-xhdpi")
    fun smallUpdateWindowKeepsOneAlertSwitchAndSpaceUnderTheAction() {
        var tapped = false
        val vm = UpdateModel(app)
        rule.setContent {
            VaultTheme { UpdatePrompt(R.string.update_error, null, 0, {}, {}, { tapped = true }, {}, vm) }
        }
        val label = app.getString(R.string.release_notify)
        rule.onNodeWithTag("otaContent").performScrollToNode(hasContentDescription(label))
        rule.onNodeWithContentDescription(label).assertIsDisplayed().assertIsOff().performClick()
        rule.onNodeWithContentDescription(label).assertIsOn()
        rule.waitForIdle()
        assertTrue("Alert UI and model must agree", vm.notifyReleases)
        assertTrue("Alert choice must survive reopening Vault updates", UpdateModel(app).notifyReleases)
        rule.onNodeWithContentDescription(label).performClick()
        val retry = rule.onNodeWithText(app.getString(R.string.ota_retry)).assertIsDisplayed()
        val bounds = rule.onNodeWithTag("otaActions").getUnclippedBoundsInRoot()
        assertTrue("Bottom action needs breathing room: $bounds", bounds.bottom <= 464.dp)
        retry.performClick()
        assertTrue(tapped)
    }

    @Test fun checkingTheCurrentVersionShowsPositiveConfirmationWithoutInstallControls() {
        var dismissed = false
        val vm = UpdateModel(app)
        rule.setContent {
            VaultTheme(darkTheme = false) {
                UpdatePrompt(R.string.update_none, null, 0, { fail() }, { fail() }, { fail() }, { dismissed = true }, vm)
            }
        }
        rule.onNodeWithText("You’re already on the latest version.").assertIsDisplayed()
        rule.onNodeWithContentDescription(app.getString(R.string.release_notify)).assertIsDisplayed().assertIsOff()
        rule.onNodeWithTag("otaDownload").assertDoesNotExist()
        rule.onNodeWithTag("otaInstall").assertDoesNotExist()
        rule.onNodeWithText(app.getString(R.string.ui_close)).performClick()
        assertTrue(dismissed)
    }

    @Test fun formattedReleaseNotesScrollIndependentlyOfDownload() {
        val notes = "## Highlights\n\n- **Faster** startup\n" + "- Fixes\n".repeat(60) + "- Last item"
        val vm = UpdateModel(app)
        rule.setContent {
            VaultTheme(darkTheme = true) {
                UpdatePrompt(R.string.update_found, Release("v99.0.0", notes, "", 300000, "", 999), 0,
                    {}, {}, {}, {}, vm)
            }
        }
        rule.waitUntil(8_000L) { rule.onAllNodesWithText("Highlights").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Faster startup").assertIsDisplayed()
        rule.onNodeWithTag("otaContent").performScrollToNode(hasText("Last item"))
        rule.onNodeWithText("Last item").assertIsDisplayed()
        rule.onNodeWithTag("otaDownload").assertIsDisplayed()
    }

    @Test fun updatePromptRequiresSeparateDownloadAndInstallActions() {
        var downloads = 0
        var installs = 0
        val state = androidx.compose.runtime.mutableIntStateOf(R.string.update_found)
        val vm = UpdateModel(app)
        rule.setContent {
            VaultTheme {
                UpdatePrompt(state.intValue, Release("v99.0.0", "", "", 300000, "", 999), 50,
                    { downloads++ }, { installs++ }, {}, {}, vm)
            }
        }
        rule.onNodeWithTag("otaInstall").assertDoesNotExist()
        rule.onNodeWithTag("otaDownload").performClick()
        assertEquals(1, downloads)
        state.intValue = R.string.update_downloading
        rule.onNodeWithTag("otaInstall").assertDoesNotExist()
        state.intValue = R.string.update_ready
        rule.onNodeWithTag("otaInstall").assertIsDisplayed().performClick()
        assertEquals(1, installs)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = VaultApplication::class, qualifiers = "w360dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VaultLauncherSmokeTest {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<MainActivity>()

    @Test fun launchFirstRunAndAdvanceTheTour() {
        rule.onNodeWithTag("tourNext").assertIsDisplayed().performClick()
        rule.onNodeWithTag("tourRecord").assertIsDisplayed().performClick()
        rule.onNodeWithTag("tourBalance").assertTextContains("4,880", substring = true)
    }
}
