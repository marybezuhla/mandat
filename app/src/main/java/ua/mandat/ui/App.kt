package ua.mandat.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import ua.mandat.data.FOCUS_LIMIT
import ua.mandat.data.TaskStatus
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import ua.mandat.data.Matter
import ua.mandat.data.SETTING_ROLES_ASKED
import ua.mandat.data.matterFromNote
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.mandat.R
import ua.mandat.data.InboxItem
import ua.mandat.data.MandatDb
import ua.mandat.data.cleanInboxText

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun App(session: Session, onUnlock: () -> Unit, onStartOver: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Column(Modifier.fillMaxSize()) {
        // Over every screen, the lock screen included: screenshots are allowed right now
        // (not in the debug build's store screenshots, see DemoHook)
        val banner = session.screenshotsAllowed && !ua.mandat.DemoHook.storeScreenshots(androidx.compose.ui.platform.LocalContext.current)
        if (banner) ScreenshotsBanner(session)
        Box(
            Modifier.weight(1f).let {
                if (banner) it.consumeWindowInsets(androidx.compose.foundation.layout.WindowInsets.statusBars) else it
            },
        ) {
        when (val state = session.state) {
            // With data already on the phone, the plain "set a screen lock" would hide what has happened
            LockState.NeedsScreenLock -> NeedsLock(
                stringResource(if (MandatDb.exists(androidx.compose.ui.platform.LocalContext.current)) R.string.no_screen_lock_data else R.string.no_screen_lock),
            )
            LockState.KeyLost -> KeyLost(onStartOver)
            LockState.FirstRun -> Welcome(onUnlock)
            // While everything is being erased there is nothing to unlock
            LockState.Locked -> if (session.erasing) Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() } else Locked(session.lastError, session.openFailures >= STUCK_AFTER, onUnlock)
            LockState.Opening -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            is LockState.Open -> PrivateKeyboard { Main(state.db, session) }
        }
        }
      }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        // Scrolls when the text does not fit (the largest font on a small phone), so the button is always reachable
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun Notice() {
    Spacer(Modifier.height(32.dp))
    Text(
        stringResource(R.string.classified_notice),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Message(text: String) = Centered {
    Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
}

/** No screen lock yet: what to do, and a door straight to the phone's security settings. */
@Composable
private fun NeedsLock(text: String) = Centered {
    val context = androidx.compose.ui.platform.LocalContext.current
    Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(24.dp))
    androidx.compose.material3.OutlinedButton(onClick = {
        // (some phones have no such screen: then nothing opens, and the text above still says where to look)
        try {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { }
    }) { Text(stringResource(R.string.open_security_settings)) }
}

@Composable
private fun KeyLost(onStartOver: () -> Unit) = Centered {
    Text(stringResource(R.string.key_lost), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(32.dp))
    StartOver(R.string.start_over_text, onStartOver)
}

/** After this many failed openings in a row the lock screen says what to try. */
private const val STUCK_AFTER = 3

/** "Start over and restore from a backup": asked once more in a dialog, with [warning] saying what is lost. */
@Composable
private fun StartOver(warning: Int, onStartOver: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    TextButton(onClick = { asking = true }) { Text(stringResource(R.string.start_over)) }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.start_over_title)) },
            text = { Text(stringResource(warning)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    onStartOver()
                }) { Text(stringResource(R.string.start_over_confirm)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Welcome(onStart: () -> Unit) = Centered {
    Text(stringResource(R.string.first_run_title), style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(16.dp))
    Text(
        stringResource(R.string.first_run_text),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(32.dp))
    Button(onClick = onStart) { Text(stringResource(R.string.first_run_start)) }
    Notice()
}

@Composable
private fun Locked(failed: Boolean, stuck: Boolean, onUnlock: () -> Unit) = Centered {
    Icon(Sym.lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(32.dp))
    Button(onClick = onUnlock) { Text(stringResource(R.string.unlock)) }
    if (failed) {
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.unlock_failed), color = MaterialTheme.colorScheme.error)
    }
    // Mandat would not open several times running: instead of "try again" for ever, what to try is said.
    // No button erases anything here: the data may be intact (full storage, a fault an update fixes),
    // and the last resort, removing the app, has Android's own question.
    if (stuck) {
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.unlock_stuck), style = MaterialTheme.typography.bodyMedium)
    }
    Notice()
}

// "Review" sits in the middle and stands out: the place to step back and see the whole picture
/** Overdue for longer than this is folded into "old, to sort out". */
const val OLD_OVERDUE_DAYS = 30

/** A tab's icon; Review in the middle stands out in the flag's yellow. */
@Composable
private fun TabIcon(t: Tab) {
    if (t.central) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(ImageVector.vectorResource(t.icon), contentDescription = null, modifier = Modifier.size(24.dp)) }
        }
    } else Icon(ImageVector.vectorResource(t.icon), contentDescription = null)
}

private enum class Tab(val title: Int, val icon: Int, val central: Boolean = false) {
    Today(R.string.tab_today, R.drawable.sym_home),
    Matters(R.string.tab_matters, R.drawable.sym_folder),
    Review(R.string.tab_review, R.drawable.sym_explore, central = true),
    People(R.string.tab_people, R.drawable.sym_group),
    Time(R.string.tab_time, R.drawable.sym_calendar_month),
}

@OptIn(ExperimentalMaterial3Api::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Composable
private fun Main(db: MandatDb, session: Session) {
    var tab by rememberSaveable { mutableStateOf(session.lastTab?.let { n -> Tab.entries.firstOrNull { it.name == n } } ?: Tab.Today) }
    androidx.compose.runtime.LaunchedEffect(tab) { session.lastTab = tab.name }
    var options by rememberSaveable { mutableStateOf(false) }
    // Links from one screen to another (for example a role on the dashboard opens its matters)
    androidx.compose.runtime.LaunchedEffect(session.tabRequest) {
        session.tabRequest?.let { name -> Tab.entries.firstOrNull { it.name == name }?.let { tab = it } }
        session.tabRequest = null
    }
    androidx.compose.runtime.LaunchedEffect(session.optionsRequest) {
        if (session.optionsRequest) { options = true; session.optionsRequest = false }
    }

    val rolesAskedFlow = remember(db) { db.settings().observe(SETTING_ROLES_ASKED).map { it != null } }
    val rolesAsked by rolesAskedFlow.collectAsStateWithLifecycle(initialValue = null)
    // The chosen mode follows the setting
    val modeSetting by remember(db) { db.settings().observe(ua.mandat.data.SETTING_MODE) }.collectAsStateWithLifecycle(null)
    androidx.compose.runtime.LaunchedEffect(modeSetting) { AppMode.mode = ua.mandat.data.Mode.of(modeSetting?.value) }
    // So does the simple view
    val simpleSetting by remember(db) { db.settings().observe(ua.mandat.data.SETTING_SIMPLE) }.collectAsStateWithLifecycle(null)
    androidx.compose.runtime.LaunchedEffect(simpleSetting) { AppMode.simple = simpleSetting?.value == "1" }
    // Trip mode follows its setting and the marks on matters, while Mandat is open
    androidx.compose.runtime.LaunchedEffect(db) {
        val lensHidden = session.lensRole.flatMapLatest { r ->
            if (r == null) kotlinx.coroutines.flow.flowOf(emptyList()) else db.matters().observeOutsideRole(r)
        }
        kotlinx.coroutines.flow.combine(db.settings().observe(SETTING_TRIP), db.settings().observe(SETTING_TRIP_SINCE), db.matters().observeSensitiveIds(), lensHidden, db.people().observeSensitiveIds()) { trip, since, ids, lens, people ->
            val on = trip?.value == "1"
            val trip = if (on) ids.toSet() else emptySet()
            listOf(on, trip + lens, trip, tripSince(since?.value), if (on) people.toSet() else emptySet<Long>())
        }.distinctUntilChanged().flatMapLatest { (on, matters, trip, since, marked) ->
            // People, diary days and communities tied only to them are worked out before anything shows
            @Suppress("UNCHECKED_CAST")
            observeHidden(db, matters as Set<Long>, byName = trip as Set<Long>, since = since as Long, marked = marked as Set<Long>).map { (on as Boolean) to it }
        }.collect { (on, hidden) -> session.setHidden(on, hidden) }
    }

    when {
        rolesAsked == null -> return
        rolesAsked == false -> {
            RolesSetup(session)
            return
        }
    }
    // Task dialogs can open over any screen, including the editors
    session.delegationDraft?.let { DelegationDialog(db, session, it) }
    session.promiseDraft?.let { PromiseDialog(db, session, it) }
    session.deadlineDraft?.let { DeadlineDialog(db, session, it) }
    session.eventDraft?.let { EventDialog(db, session, it) }
    session.eventChoice?.let { EventChoiceDialog(session, it) }
    session.infoDraft?.let { InfoDialog(db, session, it) }
    session.messageDraft?.let { MessageDialog(db, session, it) }
    session.allianceDraft?.let { AllianceDialog(db, session, it) }
    session.moneyDraft?.let { MoneyDialog(db, session, it) }
    session.communityDraft?.let { CommunityDialog(session, it) }
    session.textDraft?.let { TextEditor(db, session, it) }
    if (session.showAiSplit) AiSplitSheet(db, session) { session.showAiSplit = false }
    if (session.showInboxSort) InboxSortSheet(db, session) { session.showInboxSort = false }
    if (session.aiCenter != null) AiCenter(db, session)
    session.vcfDone?.let { (n, uri) -> VcfDoneDialog(session, n, uri) }

    session.draft?.let { draft ->
        MatterEditor(db, session, draft)
        return
    }
    session.personDraft?.let { draft ->
        PersonEditor(db, session, draft)
        return
    }
    session.thankFor?.let { ThankDialog(db, session, it) }
    // Export can be opened from a brief or a text, so it comes over them
    if (session.showExport) {
        ExportScreen(db, session)
        return
    }
    session.oneOnOne?.let {
        OneOnOneScreen(db, session, it)
        return
    }
    session.influenceFor?.let {
        InfluenceMapScreen(db, session, it.takeIf { id -> id != 0L })
        return
    }
    session.communityOpen?.let {
        CommunityScreen(db, session, it)
        return
    }
    if (session.showCategorize) {
        CategorizeScreen(db, session)
        return
    }
    if (session.showDistrict) {
        DistrictScreen(db, session)
        return
    }
    if (session.showBudget) {
        BudgetScreen(db, session)
        return
    }
    if (session.showTexts) {
        TextsScreen(db, session)
        return
    }
    if (session.showDiary) {
        DiaryScreen(db, session)
        return
    }
    if (session.showInfo) {
        InfoScreen(db, session)
        return
    }
    if (session.showAlliances) {
        AlliancesScreen(db, session)
        return
    }
    if (session.showDirectory) {
        val job = session.vcfImport
        if (job != null) VcfPreviewScreen(session, job) else DirectoryScreen(db, session)
        return
    }
    if (session.showTopics) {
        TopicsScreen(db, session)
        return
    }
    if (session.showTriage) {
        TriageScreen(db, session)
        return
    }
    if (session.showGraph) {
        GraphScreen(db, session)
        return
    }
    if (session.showRetro) {
        // Lists opened from the retrospective come over it
        session.roleTime?.let { (role, span) -> RoleTimeScreen(db, session, role, span); return }
        session.periodView?.let { (kind, span) -> PeriodScreen(db, session, kind, span); return }
        RetroScreen(db, session)
        return
    }
    session.roleTime?.let { (role, span) ->
        RoleTimeScreen(db, session, role, span)
        return
    }
    session.periodView?.let { (kind, span) ->
        PeriodScreen(db, session, kind, span)
        return
    }
    session.smartList?.let {
        SmartListScreen(db, session, it)
        return
    }
    if (session.showPromises) {
        PromisesScreen(db, session)
        return
    }
    if (session.searching) {
        SearchScreen(db, session)
        return
    }
    if (options) {
        Options(session, onBack = { options = false })
        return
    }

    fun newMatter() {
        session.draft = MatterDraft(EditRequest(matterFromNote("", System.currentTimeMillis()), isNew = true))
    }

    val aiCenterLabel = stringResource(R.string.ai_center)
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840
    val context = androidx.compose.ui.platform.LocalContext.current
    Scaffold(
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                ScreenHeader(
                    title = stringResource(tab.title),
                    subtitle = if (tab == Tab.Today) Dates.longToday() else null,
                ) {
                    // Everything the AI can do, in one place; the same violet mark as every AI suggestion
                    IconButton(onClick = { session.aiCenter = tab.name }) {
                        Text(AI_MARK, style = MaterialTheme.typography.titleLarge, color = AiViolet,
                            modifier = Modifier.semantics { contentDescription = aiCenterLabel })
                    }
                    IconButton(onClick = { session.searching = true }) {
                        Icon(Sym.search, contentDescription = stringResource(R.string.search), tint = Muted)
                    }
                    IconButton(onClick = { options = true }) {
                        Icon(Sym.settings, contentDescription = stringResource(R.string.options), tint = Muted)
                    }
                    IconButton(onClick = { AiClipboard.clearIfOurs(context); session.lock() }) {
                        Icon(Sym.lock, contentDescription = stringResource(R.string.lock_now), tint = Muted)
                    }
                }
                LensBar(db, session, full = tab == Tab.Today || tab == Tab.Matters || tab == Tab.Review)
                if (tab == Tab.Today) BackupReminder(db) { options = true }
            }
        },
        // On a phone the tabs are at the bottom, under the thumb; on a tablet they move to a rail at the side
        bottomBar = { if (!wide) {
            // With very large text five names do not fit under the icons and broke in the middle of a word:
            // the names grow with the phone's text size only up to 1.3 times, and always stay on one line
            val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
            val labelStyle = MaterialTheme.typography.labelMedium.let {
                if (scale > 1.3f) it.copy(fontSize = it.fontSize * (1.3f / scale)) else it
            }
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { tab = t },
                        icon = { TabIcon(t) },
                        label = {
                            Text(
                                stringResource(t.title), style = labelStyle,
                                maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        } },
        floatingActionButton = {
            // On Matters "+" starts a matter; everywhere else it notes something into the Inbox
            FloatingActionButton(onClick = {
                when (tab) {
                    Tab.Matters -> newMatter()
                    Tab.People -> session.personDraft = newPerson()
                    Tab.Time -> session.deadlineDraft = newDeadline()
                    else -> session.inboxDraft = ""
                }
            }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add))
            }
        },
    ) { padding ->
        Row(Modifier.padding(padding).fillMaxSize()) {
        if (wide) androidx.compose.material3.NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            Tab.entries.forEach { t ->
                androidx.compose.material3.NavigationRailItem(
                    selected = t == tab, onClick = { tab = t }, icon = { TabIcon(t) },
                    label = { Text(stringResource(t.title), style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
        // A readable width on a large screen: lines that run across a whole tablet are hard to follow
        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            when (tab) {
                Tab.Today -> Today(
                    db, session,
                    onOpen = { session.draft = MatterDraft(EditRequest(it, isNew = false)) },
                    onToMatter = { item ->
                        session.draft = MatterDraft(
                            EditRequest(matterFromNote(item.text, System.currentTimeMillis()), isNew = true, fromInboxId = item.id),
                        )
                    },
                )
                Tab.Matters -> MattersList(db, onOpen = { session.draft = MatterDraft(EditRequest(it, isNew = false)) }, onTopics = { session.showTopics = true }, session = session)
                Tab.People -> PeopleList(db, session)
                Tab.Time -> TimeTab(db, session)
                Tab.Review -> ReviewScreen(db, session)
            }
        }
        }
        }
    }

    if (session.inboxDraft != null) AddDialog(db, session)

    if (session.notSaved) AlertDialog(
        onDismissRequest = { session.notSaved = false },
        text = { Text(stringResource(R.string.not_saved)) },
        confirmButton = { TextButton(onClick = { session.notSaved = false }) { Text(stringResource(R.string.ok)) } },
    )

    // After a colleague's packet was taken in: what was added and what was already here, wherever the owner is
    session.packetResult?.let { r ->
        AlertDialog(
            onDismissRequest = { session.packetResult = null },
            text = { Text(if (r.failed) stringResource(R.string.packet_failed) else stringResource(R.string.packet_done, r.matters, r.people, r.tasks, r.events, r.skipped)) },
            confirmButton = { TextButton(onClick = { session.packetResult = null }) { Text(stringResource(R.string.ok)) } },
        )
    }

    if (session.inboxDraft == null) session.sharedText?.let { shared ->
        AlertDialog(
            onDismissRequest = { session.sharedText = null },
            title = { Text(stringResource(R.string.share_title)) },
            text = {
                Text(
                    shared.take(600) + if (shared.length > 600) "…" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = cleanInboxText(shared)
                    if (clean != null) {
                        session.write { it.inbox().insert(InboxItem(text = clean, createdAt = System.currentTimeMillis())) }
                    }
                    session.sharedText = null
                }) { Text(stringResource(R.string.share_add)) }
            },
            dismissButton = { TextButton(onClick = { session.sharedText = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * Today: three rings (today, focus, overdue) that jump to their section, then clear cards:
 * overdue, today and tomorrow, focus, and the Inbox.
 */
@Composable
internal fun Today(db: MandatDb, session: Session, onOpen: (Matter) -> Unit, onToMatter: (InboxItem) -> Unit) {
    // A note naming a hidden matter stays out while it is hidden
    val items by remember(db) { db.inbox().observeAll().hiding(session, ua.mandat.data.HideRules.INBOX) }.collectAsStateWithLifecycle(emptyList())
    val focus by remember(db) { db.matters().observeFocus().hiding(session) { it.id } }.collectAsStateWithLifecycle(emptyList())
    val roles by remember(db) { db.roles().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val people by remember(db) { db.people().observeAll().hidingPeople(session) }.collectAsStateWithLifecycle(emptyList())
    val titles by remember(db) { db.matters().observeAllTitles().hiding(session) { it.id } }.collectAsStateWithLifecycle(emptyList())
    val deadlines by remember(db) { db.deadlines().observeAll().hiding(session, ua.mandat.data.HideRules.DEADLINE) }.collectAsStateWithLifecycle(emptyList())
    val delegations by remember(db) { db.delegations().observeAll().hiding(session, ua.mandat.data.HideRules.DELEGATION) }.collectAsStateWithLifecycle(emptyList())
    val promises by remember(db) { db.promises().observeAll().hiding(session, ua.mandat.data.HideRules.PROMISE) }.collectAsStateWithLifecycle(emptyList())
    val roleNames = roles.associate { it.id to it.name }
    val nameOf = people.associate { it.id to it.name }
    val titleOf = titles.associate { it.id to it.title }
    val today = Dates.today()
    val tomorrow = Dates.addDays(today, 1)
    fun open(status: String) = TaskStatus.of(status) == TaskStatus.OPEN

    val openDl = deadlines.filter { open(it.status) }
    val openD = delegations.filter { open(it.status) }
    val openP = promises.filter { open(it.status) }
    val overdueDl = openDl.filter { it.day < today }
    val overdueD = openD.filter { it.due != null && it.due < today }
    val overdueP = openP.filter { it.due != null && it.due < today }
    val soonDl = openDl.filter { it.day == today || it.day == tomorrow }
    val soonD = openD.filter { it.due == today || it.due == tomorrow }
    val soonP = openP.filter { it.due == today || it.due == tomorrow }
    val active by remember(db) { db.matters().observeActive().hiding(session) { it.id } }.collectAsStateWithLifecycle(emptyList())
    val overdueCount = overdueDl.size + overdueD.size + overdueP.size
    val dated = openDl.size + openD.count { it.due != null } + openP.count { it.due != null }
    // Everything due today, and how much of it is already done
    val dueToday = deadlines.filter { it.day == today && TaskStatus.of(it.status) != TaskStatus.CANCELLED }.map { it.status } +
        delegations.filter { it.due == today && TaskStatus.of(it.status) != TaskStatus.CANCELLED }.map { it.status } +
        promises.filter { it.due == today && TaskStatus.of(it.status) != TaskStatus.CANCELLED }.map { it.status }
    val doneToday = dueToday.count { TaskStatus.of(it) == TaskStatus.DONE }

    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val overdueAt = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val soonAt = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val focusAt = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    fun jump(r: androidx.compose.foundation.relocation.BringIntoViewRequester) {
        scope.launch { r.bringIntoView() }
    }
    var showAllOverdue by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Space.screen, end = Space.screen, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Space.gap + 2.dp),
    ) {
        MCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                RingStat(
                    text = "$doneToday/${dueToday.size}", label = stringResource(R.string.stat_today),
                    fraction = if (dueToday.isEmpty()) 0f else doneToday.toFloat() / dueToday.size,
                    color = ChartColors.blue, modifier = Modifier.weight(1f),
                ) { jump(soonAt) }
                RingStat(
                    text = "${focus.size}/$FOCUS_LIMIT", label = stringResource(R.string.stat_focus),
                    fraction = (focus.size.toFloat() / FOCUS_LIMIT).coerceAtMost(1f),
                    overflow = if (focus.size > FOCUS_LIMIT) (focus.size - FOCUS_LIMIT).toFloat() / focus.size else 0f,
                    color = ChartColors.focus, modifier = Modifier.weight(1f),
                ) { jump(focusAt) }
                RingStat(
                    text = overdueCount.toString(), label = stringResource(R.string.stat_overdue),
                    fraction = if (dated == 0) 0f else overdueCount.toFloat() / dated,
                    color = MaterialTheme.colorScheme.error, attention = overdueCount > 0, modifier = Modifier.weight(1f),
                ) { jump(overdueAt) }
            }
        }

        // The day's one to three main things, chosen by the owner, first of all
        DayMainCard(db, session, focus, deadlines, delegations, promises, titleOf, nameOf, roleNames, onOpenMatter = onOpen)
        SmartListChips(smartCounts(active, openD.count { !it.incoming } + openP.count { it.incoming }, openP.count { !it.incoming } + openD.count { it.incoming }, today)) { session.smartList = it }
        // The one AI moment on this screen, folded until asked (only with the model on the phone)
        AiRow(session, ua.mandat.ai.LocalAi.Task.MORNING, facts = { session.withOpenDb { todayFacts(it, session) }.orEmpty() })
        DayStrip(db, session)

        // Overdue for more than a month is "old": folded into one line to sort out, so the list shows what is current
        val oldLimit = today - OLD_OVERDUE_DAYS
        val recentDl = overdueDl.filter { it.day >= oldLimit }
        val recentD = overdueD.filter { it.due!! >= oldLimit }
        val recentP = overdueP.filter { it.due!! >= oldLimit }
        val oldCount = overdueCount - recentDl.size - recentD.size - recentP.size
        if (overdueCount > 0) {
            SectionCard(Sym.warning, stringResource(R.string.overdue_title), Modifier.bringIntoViewRequester(overdueAt),
                count = overdueCount, attention = true, canvas = Tone.risk) {
                val rows = buildList<@Composable () -> Unit> {
                    recentDl.forEach { d -> add { DeadlineRow(d, d.matterId?.let(titleOf::get), session) } }
                    recentD.forEach { d -> add { DelegationRow(d, d.personId?.let(nameOf::get), d.matterId?.let(titleOf::get), session) } }
                    recentP.forEach { p -> add { PromiseRow(p, p.personId?.let(nameOf::get), p.matterId?.let(titleOf::get), session) } }
                }
                val shown = if (showAllOverdue) rows else rows.take(4)
                shown.forEachIndexed { i, row -> if (i > 0) RowDivider(); row() }
                if (rows.size > 4) {
                    TextButton(onClick = { showAllOverdue = !showAllOverdue }) {
                        Text(if (showAllOverdue) stringResource(R.string.show_less) else stringResource(R.string.show_more, rows.size - 4))
                    }
                }
                if (oldCount > 0) {
                    if (rows.isNotEmpty()) RowDivider()
                    Row(
                        Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.errorContainer).clickable { session.showTriage = true }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.old_overdue, oldCount), style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(stringResource(R.string.old_overdue_hint), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        Text("→", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.decorative())
                    }
                }
            }
        }

        SectionCard(Sym.schedule, stringResource(R.string.soon_title), Modifier.bringIntoViewRequester(soonAt),
            count = soonDl.size + soonD.size + soonP.size, canvas = Tone.plan) {
            val rows = buildList<@Composable () -> Unit> {
                soonDl.forEach { d -> add { DeadlineRow(d, d.matterId?.let(titleOf::get), session) } }
                soonD.forEach { d -> add { DelegationRow(d, d.personId?.let(nameOf::get), d.matterId?.let(titleOf::get), session) } }
                soonP.forEach { p -> add { PromiseRow(p, p.personId?.let(nameOf::get), p.matterId?.let(titleOf::get), session) } }
            }
            if (rows.isEmpty()) EmptyHint(Sym.checkCircle, stringResource(R.string.soon_empty))
            rows.forEachIndexed { i, row -> if (i > 0) RowDivider(); row() }
        }

        SectionCard(Sym.target, stringResource(R.string.focus_title), Modifier.bringIntoViewRequester(focusAt),
            count = focus.size, attention = focus.size > FOCUS_LIMIT, canvas = ChartColors.focus) {
            if (focus.isEmpty()) EmptyHint(Sym.target, stringResource(R.string.focus_empty))
            focus.forEachIndexed { i, m ->
                if (i > 0) RowDivider()
                MatterLine(m, roleNames[m.roleId]) { onOpen(m) }
            }
        }

        SectionCard(Sym.inbox, stringResource(R.string.inbox), count = items.size.takeIf { it > 0 }) {
            if (items.isEmpty()) EmptyHint(Sym.inbox, stringResource(R.string.inbox_empty))
            // A note cannot be brought back, so one tap does not delete it
            var deleting by remember { mutableStateOf<InboxItem?>(null) }
            deleting?.let { item ->
                ConfirmDialog(null, "«" + item.text.take(120) + "»\n\n" + stringResource(R.string.delete_question), stringResource(R.string.delete), danger = true,
                    onConfirm = { deleting = null; session.write { it.inbox().delete(item.id) } }, onCancel = { deleting = null })
            }
            items.forEachIndexed { i, item ->
                if (i > 0) RowDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                        maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    IconButton(onClick = { onToMatter(item) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = stringResource(R.string.to_matter), tint = Muted)
                    }
                    IconButton(onClick = { deleting = item }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete), tint = Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddDialog(db: MandatDb, session: Session) {
    val people by remember(db) { db.people().observeAll().hidingPeople(session) }.collectAsStateWithLifecycle(emptyList())
    val matters by remember(db) { db.matters().observeActiveTitles().hiding(session) { it.id } }.collectAsStateWithLifecycle(emptyList())
    val text = session.inboxDraft.orEmpty()
    // Smart input: what the note looks like (rules only); the owner decides
    // Guessed away from the screen thread, a moment after typing pauses (hundreds of names and titles to compare)
    val hint by androidx.compose.runtime.produceState(ua.mandat.data.Suggestion(ua.mandat.data.NoteKind.NOTE), text, people, matters) {
        kotlinx.coroutines.delay(150)
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { ua.mandat.data.suggest(text, people, matters, Dates.today()) }
    }
    val roles by remember(db) { db.roles().observeAll() }.collectAsStateWithLifecycle(emptyList())
    // The AI's guess (kind, role, matter), asked for on a tap; it belongs to the text it was made from
    var aiHint by remember(text) { mutableStateOf<ua.mandat.ai.Hint?>(null) }
    var hinting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    /** Opens the record the AI suggests, with the person and date the rules found. */
    fun takeAi(h: ua.mandat.ai.Hint) {
        val clean = text.trim().take(2_000)
        val matterId = h.matter?.let { t -> matters.firstOrNull { it.title == t }?.id } ?: hint.matterId
        val roleId = h.role?.let { r -> roles.firstOrNull { it.name == r }?.id }
        session.inboxDraft = null
        when (h.kind) {
            "delegation" -> session.delegationDraft = newDelegation(hint.personId, matterId, incoming = hint.incoming).also { it.what = clean; it.due = hint.due }
            "promise" -> session.promiseDraft = newPromise(hint.personId, matterId, incoming = hint.incoming).also { it.what = clean; it.due = hint.due }
            "deadline" -> session.deadlineDraft = newDeadline(matterId).also { d -> d.title = clean; hint.due?.let { d.day = it } }
            "matter" -> session.draft = MatterDraft(EditRequest(matterFromNote(clean, System.currentTimeMillis()).copy(roleId = roleId), isNew = true))
            else -> session.inboxDraft = text
        }
    }

    fun take() {
        val clean = text.trim().take(2_000)
        session.inboxDraft = null
        when (hint.kind) {
            // (a note that reads as promised or handed to the owner opens with that direction chosen)
            ua.mandat.data.NoteKind.DELEGATION -> session.delegationDraft = newDelegation(hint.personId, hint.matterId, incoming = hint.incoming).also { it.what = clean; it.due = hint.due }
            ua.mandat.data.NoteKind.PROMISE -> session.promiseDraft = newPromise(hint.personId, hint.matterId, incoming = hint.incoming).also { it.what = clean; it.due = hint.due }
            ua.mandat.data.NoteKind.DEADLINE -> session.deadlineDraft = newDeadline(hint.matterId).also { d -> d.title = clean; hint.due?.let { d.day = it } }
            ua.mandat.data.NoteKind.MATTER -> {
                val m = matterFromNote(clean, System.currentTimeMillis())
                session.draft = MatterDraft(EditRequest(m.copy(type = (hint.matterType?.takeIf { it in matterTypesForMode() } ?: ua.mandat.data.MatterType.OTHER).name), isNew = true))
            }
            ua.mandat.data.NoteKind.NOTE -> {}
        }
    }

    // The text lives in the Session: it survives turning the phone and is saved on lock
    EditSheet(
        title = stringResource(R.string.inbox),
        onDismiss = { session.inboxDraft = null },
        changed = !session.inboxDraft.isNullOrBlank(),
        onSave = { session.saveInboxDraft() },
        saveText = stringResource(R.string.save_to_inbox),
    ) {
        SheetGroup {

                OutlinedTextField(
                    value = text,
                    onValueChange = { session.inboxDraft = it },
                    placeholder = { Text(stringResource(R.string.add_hint)) },
                    minLines = 3,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth(),
                )
                // A longer text (a letter, meeting notes) can be split into separate items by the on-device AI
                val aiReady by session.ai.models.ready.collectAsStateWithLifecycle()
                // What was typed goes along into the split sheet
                if (aiReady && text.isNotBlank()) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiChip(stringResource(R.string.ai_split_go)) { session.aiSplitText = text; session.inboxDraft = null; session.showAiSplit = true }
                    if (aiHint == null && !hinting) AiChip(stringResource(R.string.ai_hint)) {
                        hinting = true
                        val asked = text
                        scope.launch {
                            val h = runCatching { session.ai.hint(asked, roles.map { it.name }, matters.map { it.title }) }.getOrNull()
                            hinting = false
                            if (session.inboxDraft == asked) aiHint = h
                        }
                    }
                }
                if (hinting) AiBusy()
                aiHint?.let { h ->
                    val kindLabel = stringResource(when (h.kind) {
                        "delegation" -> R.string.looks_delegation
                        "promise" -> R.string.looks_promise
                        "deadline" -> R.string.looks_deadline
                        "matter" -> R.string.looks_matter
                        else -> R.string.ai_hint_note
                    })
                    Column(
                        Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                            .background(AiViolet.copy(alpha = 0.10f)).clickable { takeAi(h) }.padding(12.dp),
                    ) {
                        Text("$AI_MARK $kindLabel", style = MaterialTheme.typography.titleSmall, color = AiViolet)
                        val parts = listOfNotNull(h.role, h.matter)
                        if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 2.dp))
                        Text(stringResource(if (h.kind == "note") R.string.ai_hint_keep else R.string.looks_tap), style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                if (hint.kind != ua.mandat.data.NoteKind.NOTE && text.isNotBlank()) {
                    val kindLabel = stringResource(
                        when (hint.kind) {
                            ua.mandat.data.NoteKind.DELEGATION -> R.string.looks_delegation
                            ua.mandat.data.NoteKind.PROMISE -> R.string.looks_promise
                            ua.mandat.data.NoteKind.DEADLINE -> R.string.looks_deadline
                            else -> R.string.looks_matter
                        },
                    )
                    val parts = listOfNotNull(
                        hint.personId?.let { id -> people.firstOrNull { it.id == id }?.name },
                        hint.due?.let { Dates.format(it) },
                        hint.matterId?.let { id -> matters.firstOrNull { it.id == id }?.title },
                        hint.matterType?.takeIf { it in matterTypesForMode() }?.let { stringResource(it.label()) },
                    )
                    Column(
                        Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer).clickable { take() }.padding(12.dp),
                    ) {
                        Text(kindLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        if (parts.isNotEmpty()) {
                            Text(parts.joinToString(" · "), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text(stringResource(R.string.looks_tap), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 4.dp))
                    }
                }
        }
    }
}

/** A visible reminder while screenshots are allowed; tapping it forbids them again. */
@Composable
private fun ScreenshotsBanner(session: Session) {
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity ?: return
    var failed by remember { mutableStateOf(false) }
    // Quiet but always there: a thin grey line with a camera mark, so the risk is not forgotten
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).statusBarsPadding()
            .clickable {
                failed = !Appearance.setScreenshotsAllowed(activity, false)
                session.screenshotsAllowed = Appearance.screenshotsAllowed(activity)
            }
            .padding(horizontal = Space.screen, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("◉ " + stringResource(if (failed) R.string.screenshots_off_failed else R.string.screenshots_banner), style = MaterialTheme.typography.labelMedium,
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.screenshots_turn_off), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary)
    }
}
