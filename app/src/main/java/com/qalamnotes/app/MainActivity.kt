package com.qalamnotes.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.qalamnotes.app.core.i18n.LocalLanguage
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.i18n.stringsFor
import com.qalamnotes.app.core.theme.QalamNotesTheme
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.engine.PdfEngine
import com.qalamnotes.app.ui.screens.HomeScreen
import com.qalamnotes.app.ui.screens.NoteEditorScreen
import com.qalamnotes.app.ui.screens.SettingsScreen
import com.qalamnotes.app.ui.screens.SyncScreen
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    override fun onStop() {
        super.onStop()
        val app = application as? QalamNotesApp ?: return
        if (app.prefs.autoLockOnBackground.value) {
            app.lockManager.clearSessionUnlocks()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as QalamNotesApp

        setContent {
            val language by app.prefs.language.collectAsState()
            val themeMode by app.prefs.themeMode.collectAsState()
            val strings = stringsFor(language)
            val direction = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            val navController = rememberNavController()
            val scope = rememberCoroutineScope()

            // Handle external PDF VIEW or SEND text intents
            LaunchedEffect(Unit) {
                val incoming = intent ?: return@LaunchedEffect
                when {
                    incoming.action == Intent.ACTION_VIEW && incoming.type == "application/pdf" -> {
                        val uri: Uri = incoming.data ?: return@LaunchedEffect
                        scope.launch {
                            val copied = app.fileManager.copyUriToPdf(uri)
                            if (copied != null) {
                                val pages = maxOf(1, PdfEngine.getPdfPageCount(copied))
                                val note = app.repository.createNote(
                                    title = "PDF Note",
                                    template = PageTemplate.BLANK,
                                    pdfPath = copied.absolutePath,
                                    pdfPageCount = pages
                                )
                                navController.navigate("editor/${note.id}/PDF")
                            }
                        }
                    }

                    incoming.action == Intent.ACTION_SEND && incoming.type == "text/plain" -> {
                        val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                        val sharedTitle = incoming.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                        if (sharedText.isNotBlank()) {
                            scope.launch {
                                val note = app.repository.createNote(
                                    title = sharedTitle,
                                    bodyText = sharedText
                                )
                                navController.navigate("editor/${note.id}/TEXT")
                            }
                        }
                    }
                }
            }

            CompositionLocalProvider(
                LocalStrings provides strings,
                LocalLanguage provides language,
                LocalLayoutDirection provides direction
            ) {
                QalamNotesTheme(themeMode = themeMode) {
                    NavHost(
                        navController = navController,
                        startDestination = "home"
                    ) {
                        composable("home") {
                            HomeScreen(
                                app = app,
                                onOpenNote = { noteId, tab ->
                                    navController.navigate("editor/$noteId/$tab")
                                },
                                onOpenSync = { navController.navigate("sync") },
                                onOpenSettings = { navController.navigate("settings") }
                            )
                        }

                        composable(
                            route = "editor/{noteId}/{tab}",
                            arguments = listOf(
                                navArgument("noteId") { type = NavType.StringType },
                                navArgument("tab") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val noteId = entry.arguments?.getString("noteId").orEmpty()
                            val tab = entry.arguments?.getString("tab") ?: "TEXT"
                            NoteEditorScreen(
                                app = app,
                                noteId = noteId,
                                initialTabName = tab,
                                onBack = { navController.popBackStack() },
                                onSwitchNote = { targetId ->
                                    navController.navigate("editor/$targetId/PAGE") {
                                        popUpTo("home") { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable("sync") {
                            SyncScreen(
                                app = app,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                app = app,
                                onOpenSync = { navController.navigate("sync") },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
