package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AttendanceStatus
import com.example.data.FotoKehadiran
import com.example.data.JadwalKerja
import com.example.data.Karyawan
import com.example.data.Kehadiran
import com.example.data.LokasiKehadiran
import com.example.data.PermintaanCuti
import com.example.data.UiState
import com.example.data.WibTimeUtils
import com.example.ui.components.AttendanceStatusChip
import com.example.ui.components.Base64PhotoBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.LocationPreviewCard
import com.example.ui.components.SetupGuideDialog
import com.example.ui.components.StatSummaryCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonContainer
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.HarvestGold
import com.example.ui.theme.HarvestGoldContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LeafGreenSoft
import com.example.ui.theme.PurpleLeave
import com.example.ui.theme.PurpleLeaveContainer
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.SkyInfoContainer
import com.example.viewmodel.HdTaniViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: HdTaniViewModel,
    onSwitchToEmployee: () -> Unit,
    onSignOut: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val usersState by viewModel.allUsers.collectAsStateWithLifecycle()
    val employeesState by viewModel.allEmployees.collectAsStateWithLifecycle()
    val attendanceState by viewModel.allAttendance.collectAsStateWithLifecycle()
    val leavesState by viewModel.allLeaves.collectAsStateWithLifecycle()
    val scheduleState by viewModel.schedule.collectAsStateWithLifecycle()
    val holidaysState by viewModel.holidays.collectAsStateWithLifecycle()
    val auditState by viewModel.auditLogs.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showGuide by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var detailRecord by remember { mutableStateOf<Kehadiran?>(null) }

    if (showSettings && viewModel.isPrimaryAdmin) {
        ManageAdminsScreen(
            viewModel = viewModel,
            onBack = { showSettings = false }
        )
        return
    }

    val employees = (employeesState as? UiState.Success)?.data ?: emptyList()
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val attendanceList = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val leavesList = (leavesState as? UiState.Success)?.data ?: emptyList()
    val schedule = (scheduleState as? UiState.Success)?.data ?: JadwalKerja()
    val holidays = (holidaysState as? UiState.Success)?.data ?: emptyList()
    val auditLogs = (auditState as? UiState.Success)?.data ?: emptyList()
    val pendingLeaves = leavesList.count { it.status == "MENUNGGU" }

    val logoPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_hd_tani_logo) else null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = Color.White,
                        actionIconContentColor = Color.White
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.img_hd_tani_logo,
                                contentDescription = "Logo HD TANI",
                                placeholder = logoPreview,
                                error = logoPreview,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Column {
                                Text(
                                    "HD TANI — ADMIN",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    "Dashboard Pemilik • Real-Time WIB",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    },
                    actions = {
                        if (viewModel.isPrimaryAdmin) {
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(Icons.Outlined.Settings, "Pengaturan & Kelola Admin")
                            }
                        }
                        IconButton(onClick = onSwitchToEmployee) {
                            Icon(Icons.Outlined.Badge, "Mode Karyawan")
                        }
                        IconButton(onClick = { showGuide = true }) {
                            Icon(Icons.Outlined.HelpOutline, "Panduan Setup")
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(Icons.AutoMirrored.Outlined.ExitToApp, "Keluar")
                        }
                    }
                )
            },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Outlined.Dashboard, "Ringkasan") },
                            label = { Text("Ringkas", maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Outlined.People, "Karyawan") },
                            label = { Text("Staf", maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                BadgedBox(badge = {
                                    if (pendingLeaves > 0) Badge { Text(pendingLeaves.toString()) }
                                }) { Icon(Icons.Outlined.EventNote, "Izin") }
                            },
                            label = { Text("Izin", maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            icon = { Icon(Icons.Outlined.Schedule, "Jadwal") },
                            label = { Text("Jadwal", maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 4,
                            onClick = { selectedTab = 4 },
                            icon = { Icon(Icons.Outlined.Assessment, "Laporan") },
                            label = { Text("Laporan", maxLines = 1) }
                        )
                    }
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavigationRailItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Outlined.Dashboard, "Ringkasan") },
                            label = { Text("Ringkasan") }
                        )
                        NavigationRailItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Outlined.People, "Karyawan") },
                            label = { Text("Karyawan") }
                        )
                        NavigationRailItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                BadgedBox(badge = {
                                    if (pendingLeaves > 0) Badge { Text(pendingLeaves.toString()) }
                                }) { Icon(Icons.Outlined.EventNote, "Izin") }
                            },
                            label = { Text("Izin/Cuti") }
                        )
                        NavigationRailItem(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            icon = { Icon(Icons.Outlined.Schedule, "Jadwal") },
                            label = { Text("Jadwal") }
                        )
                        NavigationRailItem(
                            selected = selectedTab == 4,
                            onClick = { selectedTab = 4 },
                            icon = { Icon(Icons.Outlined.Assessment, "Laporan") },
                            label = { Text("Laporan") }
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        0 -> AdminOverviewTab(
                            employees = employees,
                            attendanceList = attendanceList,
                            leavesList = leavesList,
                            isLoading = attendanceState is UiState.Loading,
                            onOpenEmployees = { selectedTab = 1 },
                            onSelectRecord = { detailRecord = it }
                        )
                        1 -> AdminEmployeesTab(
                            employees = employees,
                            users = users,
                            isBusy = isBusy,
                            viewModel = viewModel
                        )
                        2 -> AdminLeavesTab(
                            leaves = leavesList,
                            isBusy = isBusy,
                            viewModel = viewModel
                        )
                        3 -> AdminScheduleTab(
                            schedule = schedule,
                            holidays = holidays,
                            auditLogs = auditLogs,
                            isBusy = isBusy,
                            viewModel = viewModel
                        )
                        4 -> AdminReportsTab(
                            employees = employees,
                            attendanceList = attendanceList,
                            leavesList = leavesList
                        )
                    }
                }
            }
        }
    }

    if (showGuide) {
        SetupGuideDialog(onDismiss = { showGuide = false })
    }

    if (detailRecord != null) {
        AttendanceDetailDialog(
            record = detailRecord!!,
            isBusy = isBusy,
            viewModel = viewModel,
            onDismiss = { detailRecord = null }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    employees: List<Karyawan>,
    attendanceList: List<Kehadiran>,
    leavesList: List<PermintaanCuti>,
    isLoading: Boolean,
    onOpenEmployees: () -> Unit,
    onSelectRecord: (Kehadiran) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf(WibTimeUtils.todayWibDate()) }
    var showAllDates by remember { mutableStateOf(false) }

    val dateRecords = attendanceList.filter { showAllDates || it.dateWib == dateFilter }
    val filteredRecords = dateRecords.filter {
        searchQuery.isBlank() || it.employeeName.contains(searchQuery, ignoreCase = true) ||
            it.clockInAddress.contains(searchQuery, ignoreCase = true)
    }

    val totalEmployees = employees.count { it.active }
    val todayRecords = attendanceList.filter { it.dateWib == dateFilter }
    val presentCount = todayRecords.count {
        it.clockInStatus == "TEPAT_WAKTU" || it.clockInStatus == "TERLAMBAT" || it.clockInStatus == "DIKOREKSI"
    }
    val lateCount = todayRecords.count { it.clockInStatus == "TERLAMBAT" }
    val approvedLeavesOnDate = leavesList.filter {
        it.status == "DISETUJUI" && dateFilter >= it.startDate && dateFilter <= it.endDate
    }
    val izinCount = approvedLeavesOnDate.count { it.type == "IZIN_PRIBADI" || it.type == "MENDADAK" }
    val sakitCount = approvedLeavesOnDate.count { it.type == "SAKIT" }
    val cutiCount = approvedLeavesOnDate.count { it.type == "CUTI" }
    val absentCount = (totalEmployees - presentCount - izinCount - sakitCount - cutiCount).coerceAtLeast(0)
    val pendingCount = leavesList.count { it.status == "MENUNGGU" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Statistik Kehadiran", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Tanggal: ${WibTimeUtils.formatDateDisplay(dateFilter)} (WIB)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenEmployees,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("manage_employees_button")
                ) {
                    Icon(Icons.Outlined.Group, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kelola Akun")
                }
            }
        }

        // 8 Stat Cards Grid (4 rows x 2 cols on compact)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatSummaryCard("Total Karyawan", totalEmployees.toString(), Icons.Outlined.People, MaterialTheme.colorScheme.primary, LeafGreenSoft, Modifier.weight(1f))
                    StatSummaryCard("Hadir Hari Ini", presentCount.toString(), Icons.Outlined.CheckCircle, EmeraldGreen, LeafGreenSoft, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatSummaryCard("Belum Hadir", absentCount.toString(), Icons.Outlined.PersonOff, AlertCrimson, AlertCrimsonContainer, Modifier.weight(1f))
                    StatSummaryCard("Terlambat", lateCount.toString(), Icons.Outlined.WarningAmber, HarvestGold, HarvestGoldContainer, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatSummaryCard("Izin", izinCount.toString(), Icons.Outlined.EventNote, SkyInfo, SkyInfoContainer, Modifier.weight(1f))
                    StatSummaryCard("Sakit", sakitCount.toString(), Icons.Outlined.LocalHospital, PurpleLeave, PurpleLeaveContainer, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatSummaryCard("Cuti", cutiCount.toString(), Icons.Outlined.EventBusy, SkyInfo, SkyInfoContainer, Modifier.weight(1f))
                    StatSummaryCard("Izin Tertunda", pendingCount.toString(), Icons.Outlined.HourglassBottom, HarvestGold, HarvestGoldContainer, Modifier.weight(1f))
                }
            }
        }

        // Filter & Search bar
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Daftar Absensi Karyawan", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari nama atau lokasi...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = dateFilter,
                            onValueChange = { if (it.length <= 10) dateFilter = it },
                            label = { Text("Filter Tanggal") },
                            singleLine = true,
                            enabled = !showAllDates,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = showAllDates,
                            onClick = { showAllDates = !showAllDates },
                            label = { Text("Semua") }
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(onClick = { showAllDates = false; dateFilter = WibTimeUtils.todayWibDate() }) {
                            Text("Hari Ini")
                        }
                        TextButton(onClick = { showAllDates = false; dateFilter = WibTimeUtils.dateDaysAgo(1) }) {
                            Text("Kemarin")
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item { LoadingStateBox() }
        } else if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.WorkHistory,
                    title = "Belum Ada Catatan Absensi",
                    subtitle = "Data absensi karyawan akan muncul secara otomatis begitu mereka menekan Absen Masuk."
                )
            }
        } else {
            itemsIndexed(filteredRecords, key = { _, r -> r.id }) { idx, record ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRecord(record) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    record.employeeName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (record.clockInMockFlag || record.clockOutMockFlag) {
                                    Icon(
                                        Icons.Outlined.WarningAmber,
                                        contentDescription = "Indikasi GPS palsu",
                                        tint = AlertCrimson,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                "${record.dateWib} • Masuk ${record.clockInTime} • Pulang ${record.clockOutTime.ifBlank { "-" }}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                Text(
                                    record.clockInAddress.ifBlank { "Lihat lokasi" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AttendanceStatusChip(AttendanceStatus.safeValueOf(record.clockInStatus))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Outlined.PhotoCamera, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Text("Detail", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceDetailDialog(
    record: Kehadiran,
    isBusy: Boolean,
    viewModel: HdTaniViewModel,
    onDismiss: () -> Unit
) {
    var photoIn by remember { mutableStateOf<FotoKehadiran?>(null) }
    var photoOut by remember { mutableStateOf<FotoKehadiran?>(null) }
    var locIn by remember { mutableStateOf<LokasiKehadiran?>(null) }
    var locOut by remember { mutableStateOf<LokasiKehadiran?>(null) }
    var loadingDetails by remember { mutableStateOf(true) }

    var showCorrection by remember { mutableStateOf(false) }
    var editStatus by remember { mutableStateOf(AttendanceStatus.safeValueOf(record.clockInStatus)) }
    var editIn by remember { mutableStateOf(record.clockInTime) }
    var editOut by remember { mutableStateOf(record.clockOutTime) }
    var reason by remember { mutableStateOf("") }

    LaunchedEffect(record.id) {
        loadingDetails = true
        photoIn = viewModel.loadPhoto(record.clockInPhotoId)
        locIn = viewModel.loadLocation(record.clockInLocationId)
        if (record.clockOutPhotoId.isNotBlank()) photoOut = viewModel.loadPhoto(record.clockOutPhotoId)
        if (record.clockOutLocationId.isNotBlank()) locOut = viewModel.loadLocation(record.clockOutLocationId)
        loadingDetails = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Detail Absensi: ${record.employeeName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(WibTimeUtils.formatDateDisplay(record.dateWib), style = MaterialTheme.typography.titleMedium)
                    AttendanceStatusChip(AttendanceStatus.safeValueOf(record.clockInStatus))
                }
                Text(
                    "Masuk: ${record.clockInTime} WIB • Pulang: ${record.clockOutTime.ifBlank { "-" }} • Durasi: ${WibTimeUtils.formatDuration(record.workDurationMinutes)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (record.correctionReason.isNotBlank()) {
                    Text(
                        "Koreksi sebelumnya (${record.correctedBy}): ${record.correctionReason}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (loadingDetails) {
                    LoadingStateBox("Memuat foto & GPS...")
                } else {
                    Text("Foto Selfie Masuk", style = MaterialTheme.typography.labelLarge)
                    if (photoIn != null) {
                        Base64PhotoBox(photoIn!!.imageBase64, "Selfie masuk", Modifier.fillMaxWidth().height(180.dp))
                    } else {
                        Text("Tidak ada foto masuk.", style = MaterialTheme.typography.bodyMedium)
                    }
                    locIn?.let {
                        Text("Peta & Lokasi Masuk", style = MaterialTheme.typography.labelLarge)
                        LocationPreviewCard(it.latitude, it.longitude, it.accuracyMeters, it.address, it.mockLocationSuspected, it.mockReason)
                    }

                    if (record.clockOutTime.isNotBlank()) {
                        Text("Foto Selfie Pulang", style = MaterialTheme.typography.labelLarge)
                        if (photoOut != null) {
                            Base64PhotoBox(photoOut!!.imageBase64, "Selfie pulang", Modifier.fillMaxWidth().height(180.dp))
                        }
                        locOut?.let {
                            Text("Peta & Lokasi Pulang", style = MaterialTheme.typography.labelLarge)
                            LocationPreviewCard(it.latitude, it.longitude, it.accuracyMeters, it.address, it.mockLocationSuspected, it.mockReason)
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showCorrection = !showCorrection },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (showCorrection) "Tutup Form Koreksi" else "Koreksi Absensi (Masuk Log Audit)")
                }

                if (showCorrection) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                AttendanceStatus.TEPAT_WAKTU,
                                AttendanceStatus.TERLAMBAT,
                                AttendanceStatus.DIKOREKSI,
                                AttendanceStatus.IZIN,
                                AttendanceStatus.SAKIT
                            ).forEach { st ->
                                FilterChip(
                                    selected = editStatus == st,
                                    onClick = { editStatus = st },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                        OutlinedTextField(value = editIn, onValueChange = { editIn = it }, label = { Text("Jam Masuk (HH:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = editOut, onValueChange = { editOut = it }, label = { Text("Jam Pulang (HH:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Alasan Koreksi (Wajib)") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            enabled = !isBusy && reason.isNotBlank() && WibTimeUtils.isValidTimeFormat(editIn),
                            onClick = {
                                viewModel.correctAttendance(record, editStatus, editIn, editOut, reason) {
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Simpan Koreksi & Catat Audit")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
