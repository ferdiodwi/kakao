package id.ac.cocoavision.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.dp
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.ac.cocoavision.SurveyViewModel
import id.ac.cocoavision.domain.Side

private data class Tab(val route: String, val title: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("home", "Beranda", Icons.Outlined.Home), Tab("history", "Riwayat", Icons.Outlined.History),
    Tab("guide", "Panduan", Icons.AutoMirrored.Outlined.MenuBook), Tab("about", "Tentang", Icons.Outlined.Info),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CocoaApp(vm: SurveyViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var capturing by remember { mutableStateOf(false) }
    BackHandler(enabled = state.busy) { }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val isTab = tabs.any { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        state.error?.let { snackbar.showSnackbar(it, actionLabel = "Tutup"); vm.dismissError() }
    }
    val title = when {
        route == "home" -> "CocoaVision"
        route == "new" -> "Data kebun"
        route.startsWith("observation/") -> "Pengamatan blok"
        route.startsWith("row/") -> "Video baris"
        route.startsWith("segments/") -> "Tandai pohon"
        route.startsWith("gps/") -> "Koordinat pohon"
        route.startsWith("record/") -> "Rekam video"
        route.startsWith("processing/") -> "Pengolahan"
        route.startsWith("results/") -> "Hasil pengamatan"
        else -> tabs.firstOrNull { it.route == route }?.title.orEmpty()
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge, color = Forest) },
                navigationIcon = {
                    if (!isTab) IconButton(onClick = { nav.popBackStack() }, enabled = !state.busy && !capturing) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Paper),
            )
        },
        bottomBar = {
            if (isTab) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route, enabled = !state.busy,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, null) }, label = { Text(tab.title) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Paper,
    ) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding()) {
            if (state.busy) {
                val progress = state.progress
                if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else {
                    LinearProgressIndicator(progress = { progress.overallFraction }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Video ${progress.videoIndex}/${progress.videoCount} · ${progress.row} · ${progress.side}\n${progress.frame}/${progress.frames} frame",
                            modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = vm::cancelProcessing) { Text("Batalkan") }
                    }
                }
            }
            when {
                state.loading -> Loading("Membuka catatan kebun…")
                state.loadFailed -> Page {
                    PageHeading("Catatan belum dapat dibuka", "Data yang tersimpan tidak diubah. Coba buka kembali sebelum melanjutkan.")
                    PrimaryAction("Coba buka kembali", vm::reload)
                }
                else -> NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f)) {
                    composable("home") { HomeScreen(state.observations, { nav.navigate("new") }, { nav.navigate("observation/$it") }) }
                    composable("history") { HistoryScreen(state.observations, { nav.navigate("new") }, { nav.navigate("observation/$it") }) }
                    composable("guide") { GuideScreen() }
                    composable("about") { AboutScreen() }
                    composable("new") {
                        NewObservationScreen(state.busy) { farm, block, rows ->
                            vm.create(farm, block, rows) { id ->
                                nav.navigate("observation/$id") { popUpTo("new") { inclusive = true } }
                            }
                        }
                    }
                    composable("observation/{id}", listOf(navArgument("id") { type = NavType.StringType })) { back ->
                        val id = back.arguments?.getString("id").orEmpty()
                        state.observations.firstOrNull { it.id == id }?.let { item ->
                            ObservationScreen(item, state.busy,
                                onAddRow = { name, trees -> vm.addRow(id, name, trees) { nav.navigate("row/$id/$it") } },
                                onRow = { nav.navigate("row/$id/$it") },
                                onProcess = { nav.navigate("processing/$id") },
                                onResults = { nav.navigate("results/$id") },
                                onParameters = { parameters, done -> vm.updateParameters(id, parameters, done) },
                                onDelete = { vm.deleteObservation(id) { nav.popBackStack("home", false) } },
                            )
                        } ?: MissingScreen()
                    }
                    composable("row/{id}/{rowId}") { back ->
                        val id = back.arguments?.getString("id").orEmpty()
                        val rowId = back.arguments?.getString("rowId").orEmpty()
                        val item = state.observations.firstOrNull { it.id == id }
                        val row = item?.rows?.firstOrNull { it.id == rowId }
                        if (item != null && row != null) RowScreen(item, row, state.busy,
                            onVideo = { side, uri -> vm.attachVideo(id, rowId, side, uri) },
                            onMark = { nav.navigate("segments/$id/$rowId/${it.name}") },
                            onDelete = { vm.deleteRow(id, rowId) { nav.popBackStack() } },
                            onDone = { nav.popBackStack() },
                            onGps = { nav.navigate("gps/$id/$rowId") },
                            onTrace = { side, uri -> vm.importGpsTrace(id, rowId, side, uri) },
                            onRecord = { nav.navigate("record/$id/$rowId/${it.name}") },
                            onAssignmentMode = { vm.setAssignmentMode(id, rowId, it) },
                        ) else MissingScreen()
                    }
                    composable("gps/{id}/{rowId}") { back ->
                        val id = back.arguments?.getString("id").orEmpty()
                        val rowId = back.arguments?.getString("rowId").orEmpty()
                        val row = state.observations.firstOrNull { it.id == id }?.rows?.firstOrNull { it.id == rowId }
                        if (row != null) TreeGpsScreen(row, state.busy,
                            onSave = { location, done -> vm.saveTreeLocation(id, rowId, location, done) },
                            onImport = { vm.importTreeLocations(id, rowId, it) }, onDone = { nav.popBackStack() })
                        else MissingScreen()
                    }
                    composable("record/{id}/{rowId}/{side}") { back ->
                        val id = back.arguments?.getString("id").orEmpty()
                        val rowId = back.arguments?.getString("rowId").orEmpty()
                        val side = Side.entries.firstOrNull { it.name == back.arguments?.getString("side") }
                        val row = state.observations.firstOrNull { it.id == id }?.rows?.firstOrNull { it.id == rowId }
                        if (row != null && side != null) RecordingScreen(row, side, state.busy,
                            onSave = { uri, trace, done -> vm.attachRecording(id, rowId, side, uri, trace, done) },
                            onDone = { nav.popBackStack() }, onCaptureActive = { capturing = it })
                        else MissingScreen()
                    }
                    composable("segments/{id}/{rowId}/{side}") { back ->
                        val id = back.arguments?.getString("id").orEmpty()
                        val rowId = back.arguments?.getString("rowId").orEmpty()
                        val side = Side.entries.firstOrNull { it.name == back.arguments?.getString("side") }
                        val row = state.observations.firstOrNull { it.id == id }?.rows?.firstOrNull { it.id == rowId }
                        if (row != null && side != null && row.video(side) != null) SegmentScreen(
                            row, side, state.busy,
                            onSave = { segment, done -> vm.saveSegment(id, rowId, side, segment, done) },
                            onDelete = { vm.deleteSegment(id, rowId, side, it) },
                            onDone = { nav.popBackStack() },
                        ) else MissingScreen()
                    }
                    composable("processing/{id}") { back ->
                        val id = back.arguments?.getString("id").orEmpty()
                        state.observations.firstOrNull { it.id == id }?.let { item ->
                            ProcessingScreen(item, state.busy, state.accessCheck,
                                onCheck = { vm.checkVideoAccess(id) }, onResults = { nav.navigate("results/$id") },
                                modelChecked = state.modelChecked, onModelCheck = vm::checkModel,
                                onProcess = { fps -> vm.processBlock(id, fps) { nav.navigate("results/$id") { launchSingleTop = true } } },
                            )
                        } ?: MissingScreen()
                    }
                    composable("results/{id}") { back ->
                        val id = back.arguments?.getString("id").orEmpty()
                        state.observations.firstOrNull { it.id == id }?.let { item ->
                            ResultsScreen(item, state.busy) { done -> vm.saveObservation(id, done) }
                        } ?: MissingScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingScreen() { Page { PageHeading("Catatan tidak ditemukan", "Kembali ke Riwayat untuk membuka pengamatan yang tersimpan.") } }

