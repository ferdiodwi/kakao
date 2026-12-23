package id.ac.cocoavision.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import id.ac.cocoavision.CocoaViewModel
import id.ac.cocoavision.domain.*

private data class MainTab(val route: String, val title: String, val icon: ImageVector)
private val mainTabs = listOf(
    MainTab("home", "Beranda", Icons.Outlined.Home), MainTab("gardens", "Kebun", Icons.Outlined.LocationOn),
    MainTab("history", "Riwayat", Icons.Outlined.History), MainTab("guide", "Panduan", Icons.AutoMirrored.Outlined.MenuBook),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CocoaApp(vm: CocoaViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val isTab = mainTabs.any { it.route == route }
    var capturing by remember { mutableStateOf(false) }
    var gpsStatus by remember { mutableStateOf("tidak_dicatat") }
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(state.busy, route) { view.keepScreenOn = state.busy && (route.startsWith("process/") || route == "queue"); onDispose { view.keepScreenOn = false } }
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val id = exportId; if (uri != null && id != null) vm.export(id, uri)
    }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.error) { state.error?.let { snackbar.showSnackbar(it, "Tutup"); vm.clearError() } }
    BackHandler(state.busy || capturing) { }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) vm.cancel() }
        lifecycle.addObserver(observer); onDispose { lifecycle.removeObserver(observer) }
    }
    val title = when {
        isTab -> if (route == "home") "CocoaVision" else mainTabs.first { it.route == route }.title
        route.startsWith("add") -> "Data Kebun"
        route.startsWith("garden/") -> "Detail Kebun"
        route.startsWith("survey/") -> "Pemindaian Blok"
        route.startsWith("prep/") -> "Persiapan Perekaman"
        route.startsWith("record/") -> "Rekam Video"
        route.startsWith("process/") -> "Pengolahan"
        route.startsWith("rowresult/") -> "Hasil Per Baris"
        route.startsWith("block/") -> "Laporan Blok"
        route.startsWith("plan") -> "Rencana Panen"
        route == "review" -> "Tinjau Rekaman"
        route == "csv" -> "Validasi CSV"
        route == "queue" -> "Antrean Pengolahan"
        route.startsWith("saved/") -> "Rekaman Tersimpan"
        else -> "Tentang"
    }
    fun go(target: String) { nav.navigate(target) { launchSingleTop = true } }
    fun showRows(id: String) { nav.navigate("survey/$id") { popUpTo("home"); launchSingleTop = true } }
    Scaffold(containerColor = Paper, snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(title = { Text(title, style = MaterialTheme.typography.titleLarge, color = Ink) },
            navigationIcon = {
                if (route == "home") BrandImage("logo", Modifier.padding(start = 16.dp).size(38.dp))
                else if (!isTab) IconButton({ nav.popBackStack() }, enabled = !state.busy && !capturing) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali") }
            },
            actions = { if (route != "about") IconButton({ go("about") }, enabled = !state.busy && !capturing) { Icon(Icons.Outlined.Info, "Tentang CocoaVision", tint = Forest) } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Paper)) },
        bottomBar = { if (isTab) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            mainTabs.forEach { tab -> NavigationBarItem(selected = route == tab.route,
                onClick = { nav.navigate(tab.route) { popUpTo("home") { saveState = true }; restoreState = true; launchSingleTop = true } },
                enabled = !state.busy, icon = { Icon(tab.icon, null) }, label = { Text(tab.title) }) }
        } },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            if (state.busy && state.progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (state.loading) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                BrandImage("logo", Modifier.size(120.dp)); Text("CocoaVision", style = MaterialTheme.typography.headlineLarge)
                Text("Membuka data kebun…", color = Muted, modifier = Modifier.padding(16.dp)); CircularProgressIndicator(Modifier.size(24.dp))
            }
            else if (state.loadFailed) Page { Notice("Data lokal belum dapat dibuka", "Data asli tetap dipertahankan. Coba buka ulang.", warning = true); PrimaryAction("Coba Lagi", vm::reload) }
            else NavHost(nav, "home", Modifier.weight(1f)) {
                composable("home") { Dashboard(state, { go("plan") }, { go("add") }, { go("gardens") }, { go("garden/$it") }, ::showRows, { go("queue") }) }
                composable("queue") { ProcessingQueueScreen(state, vm::processAll, vm::cancel, ::showRows, { go("plan") }) }
                composable("gardens") { GardenList(state.gardens, { go("add") }, { go("garden/$it") }) }
                composable("history") { SessionHistory(state.sessions) { id ->
                    val s = state.sessions.first { it.id == id }; if (s.finalReport != null || s.mapVersionId == null) go("block/$id") else showRows(id)
                } }
                composable("guide") { ProductGuide() }
                composable("about") { ProductGuide(about = true) }
                composable("add?garden={garden}", arguments = listOf(navArgument("garden") { nullable = true; defaultValue = null })) { back ->
                    val existing = back.arguments?.getString("garden")?.let { id -> state.gardens.firstOrNull { it.id == id } }
                    AddGarden(existing, state.busy) { uri, name, location, notes -> vm.selectCsv(uri, name, location, notes, existing?.id) { go("csv") } }
                }
                composable("csv") {
                    val draft = state.import
                    CsvValidationScreen(draft, state.gardens.firstOrNull { it.id == draft?.gardenId }, state.busy, vm::changeMapping,
                        { vm.commitGarden { id -> nav.navigate("garden/$id") { popUpTo("gardens"); launchSingleTop = true } } }, { nav.popBackStack() })
                }
                composable("garden/{id}") { back ->
                    val garden = state.gardens.firstOrNull { it.id == back.arguments?.getString("id") }
                    if (garden == null) MissingData { nav.popBackStack() }
                    else GardenDetail(garden, state.busy, { go("add?garden=${garden.id}") }, { go("plan?garden=${garden.id}&block=${android.net.Uri.encode(it)}") })
                }
                composable("plan?garden={garden}&block={block}", arguments = listOf(navArgument("garden") { nullable = true; defaultValue = null }, navArgument("block") { nullable = true; defaultValue = null })) { back ->
                    HarvestPlan(state.gardens, state.sessions, back.arguments?.getString("garden"), back.arguments?.getString("block"), state.busy, { go("add") }, ::showRows) { garden, block, parameters -> vm.createSession(garden, block, parameters, ::showRows) }
                }
                composable("survey/{id}") { back ->
                    val s = state.sessions.firstOrNull { it.id == back.arguments?.getString("id") }
                    if (s == null) MissingData { nav.popBackStack() }
                    else SurveyRows(s, state.busy, { row -> go(when {
                        row.totalCounts != null -> "rowresult/${s.id}/${row.id}"
                        else -> "prep/${s.id}/${row.id}/${if (row.right == null) Side.RIGHT else Side.LEFT}"
                    }) }, { go("block/${s.id}") }, { go("queue") }, { go("plan?garden=${s.gardenId.orEmpty()}") })
                }
                composable("prep/{id}/{row}/{side}") { back ->
                    val s = state.sessions.firstOrNull { it.id == back.arguments?.getString("id") }
                    val row = s?.rows?.firstOrNull { it.id == back.arguments?.getString("row") }
                    val side = Side.entries.firstOrNull { it.name == back.arguments?.getString("side") }
                    if (s == null || row == null || side == null || s.finalReport != null) MissingData { nav.popBackStack() }
                    else RecordingPreparation(s, row, side, state.busy, { go("record/${s.id}/${row.id}/$side") },
                        { uri -> vm.stageVideo(s.id, row.id, side, uri) { go("review") } },
                        { go(if (row.totalCounts != null) "rowresult/${s.id}/${row.id}" else "process/${s.id}/${row.id}") })
                }
                composable("record/{id}/{row}/{side}") { back ->
                    val s = state.sessions.firstOrNull { it.id == back.arguments?.getString("id") }
                    val row = s?.rows?.firstOrNull { it.id == back.arguments?.getString("row") }
                    val side = Side.entries.firstOrNull { it.name == back.arguments?.getString("side") }
                    if (s == null || row == null || side == null || s.finalReport != null) MissingData { nav.popBackStack() }
                    else RecordingScreen(row, side, state.busy,
                        { uri, trace, _ -> vm.stageVideo(s.id, row.id, side, uri, trace, gpsStatus) { nav.navigate("review") { popUpTo("record/{id}/{row}/{side}") { inclusive = true } } } },
                        { nav.popBackStack() }, { capturing = it }, { gpsStatus = it })
                }
                composable("review") {
                    val pending = state.pending; val s = state.sessions.firstOrNull { it.id == pending?.sessionId }
                    val row = s?.rows?.firstOrNull { it.id == pending?.rowId }
                    ReviewRecording(pending, s, row, state.busy, { vm.acceptVideo { id, rowId, side ->
                        nav.navigate(if (side == Side.RIGHT) "prep/$id/$rowId/${Side.LEFT}" else "saved/$id/$rowId") { popUpTo("survey/$id"); launchSingleTop = true }
                    } }, { vm.discardPending(); nav.popBackStack() })
                }
                composable("saved/{id}/{row}") { back ->
                    val s = state.sessions.firstOrNull { it.id == back.arguments?.getString("id") }
                    val row = s?.rows?.firstOrNull { it.id == back.arguments?.getString("row") }
                    if (s == null || row == null || !row.isReady) MissingData { nav.popBackStack() }
                    else SavedPair(s, row,
                        { next -> go("prep/${s.id}/${next.id}/${if (next.right == null) Side.RIGHT else Side.LEFT}") },
                        { go("plan?garden=${s.gardenId.orEmpty()}") }, { go("queue") }, { showRows(s.id) })
                }
                composable("process/{id}/{row}") { back ->
                    val s = state.sessions.firstOrNull { it.id == back.arguments?.getString("id") }; val row = s?.rows?.firstOrNull { it.id == back.arguments?.getString("row") }
                    if (s == null || row == null) MissingData { nav.popBackStack() }
                    else ProcessingView(row, state.busy, state.progress,
                        { vm.processRow(s.id, row.id) { nav.navigate("rowresult/${s.id}/${row.id}") { popUpTo("process/{id}/{row}") { inclusive = true } } } }, vm::cancel,
                        { go("rowresult/${s.id}/${row.id}") })
                }
                composable("rowresult/{id}/{row}") { back ->
                    val s = state.sessions.firstOrNull { it.id == back.arguments?.getString("id") }; val row = s?.rows?.firstOrNull { it.id == back.arguments?.getString("row") }
                    if (s == null || row == null) MissingData { nav.popBackStack() }
                    else RowResults(s, row, state.busy, { vm.reviewRow(s.id, row.id) { showRows(s.id) } },
                        { if (s.finalReport != null) go("block/${s.id}") else showRows(s.id) },
                        { side -> go("prep/${s.id}/${row.id}/$side") }, { go("process/${s.id}/${row.id}") })
                }
                composable("block/{id}") { back ->
                    val s = state.sessions.firstOrNull { it.id == back.arguments?.getString("id") }
                    if (s == null) MissingData { nav.popBackStack() }
                    else BlockReport(s, state.busy, { vm.finishSession(s.id) {} },
                        { exportId = s.id; export.launch("CocoaVision-${s.id.take(8)}.csv") }, { showRows(s.id) }, { row -> go("rowresult/${s.id}/$row") })
                }
            }
        }
    }
}

@Composable
private fun MissingData(back: () -> Unit) { Page { Notice("Data belum tersedia", "Kembali dan pilih data yang tersimpan."); SecondaryAction("Kembali", back) } }
