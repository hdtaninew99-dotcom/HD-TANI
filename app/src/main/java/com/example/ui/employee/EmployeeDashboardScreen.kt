package com.example.ui.employee

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AttendanceStatus
import com.example.data.CapturedLocation
import com.example.data.JadwalKerja
import com.example.data.Karyawan
import com.example.data.Kehadiran
import com.example.data.LocationHelper
import com.example.data.LocationResult
import com.example.data.Pengguna
import com.example.data.UiState
import com.example.data.UserRole
import com.example.data.WibTimeUtils
import com.example.ui.camera.SelfieCaptureScreen
import com.example.ui.components.AttendanceStatusChip
import com.example.ui.components.Base64PhotoBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocationPreviewCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonContainer
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.HarvestGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.HdTaniViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PendingAttendanceAction { NONE, CLOCK_IN, CLOCK_OUT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeDashboardScreen(
    viewModel: HdTaniViewModel,
    canSwitchToAdmin: Boolean,
    onSwitchToAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val employeeState by viewModel.myEmployee.collectAsStateWithLifecycle()
    val scheduleState by viewModel.schedule.collectAsStateWithLifecycle()
    val attendanceState by viewModel.myAttendance.collectAsStateWithLifecycle()
    val leavesState by viewModel.myLeaves.collectAsStateWithLifecycle()
    val notifState by viewModel.myNotifications.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingAction by remember { mutableStateOf(PendingAttendanceAction.NONE) }
    var showCamera by remember { mutableStateOf(false) }
    var capturedPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var capturedLocation by remember { mutableStateOf<CapturedLocation?>(null) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val employee = (employeeState as? UiState.Success)?.data
    val schedule = (scheduleState as? UiState.Success)?.data ?: JadwalKerja()
    val attendanceList = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val leavesList = (leavesState as? UiState.Success)?.data ?: emptyList()
    val notifList = (notifState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = notifList.count { !it.readStatus }

    val displayName = employee?.fullName?.ifBlank { null }
        ?: profile?.displayName?.ifBlank { null }
        ?: "Karyawan HD TANI"
    val effectiveStart = employee?.customStartTime?.takeIf { WibTimeUtils.isValidTimeFormat(it) }
        ?: schedule.startTime
    val effectiveEnd = employee?.customEndTime?.takeIf { WibTimeUtils.isValidTimeFormat(it) }
        ?: schedule.endTime
    val effectiveGrace = employee?.customGraceMinutes ?: schedule.graceMinutes

    val todayStr = WibTimeUtils.todayWibDate()
    val todayRecord = attendanceList.firstOrNull { it.dateWib == todayStr }

    fun startGpsCapture() {
        isFetchingGps = true
        gpsError = null
        scope.launch {
            when (val res = LocationHelper.fetchCurrentLocation(context)) {
                is LocationResult.Success -> {
                    capturedLocation = res.location
                    gpsError = null
                }
                is LocationResult.Failure -> {
                    capturedLocation = null
                    gpsError = res.reason
                }
            }
            isFetchingGps = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val fine = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fine || coarse) {
            startGpsCapture()
        } else {
            gpsError = "Izin lokasi GPS ditolak. Izinkan akses lokasi untuk melanjutkan absensi."
        }
    }

    fun triggerActionFlow(action: PendingAttendanceAction) {
        pendingAction = action
        capturedPhotoBase64 = null
        capturedLocation = null
        gpsError = null
        val fineOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fineOk || coarseOk) {
            startGpsCapture()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    // Full-screen CameraX Selfie Capture overlay
    if (showCamera && pendingAction != PendingAttendanceAction.NONE) {
        SelfieCaptureScreen(
            title = if (pendingAction == PendingAttendanceAction.CLOCK_IN) "Selfie Absen Masuk" else "Selfie Absen Pulang",
            onCaptured = { b64 ->
                capturedPhotoBase64 = b64
                showCamera = false
            },
            onCancel = { showCamera = false }
        )
        return
    }

    val logoPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_hd_tani_logo) else null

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
                                "HD TANI KEHADIRAN",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Dashboard Karyawan • WIB",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
                actions = {
                    if (canSwitchToAdmin) {
                        IconButton(onClick = onSwitchToAdmin) {
                            Icon(Icons.Outlined.AdminPanelSettings, "Mode Admin")
                        }
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Outlined.ExitToApp, "Keluar")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Outlined.Home, "Beranda") },
                    label = { Text("Beranda") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Outlined.History, "Riwayat") },
                    label = { Text("Riwayat") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Outlined.EventNote, "Izin") },
                    label = { Text("Izin/Cuti") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Notifications, "Notifikasi")
                        }
                    },
                    label = { Text("Notifikasi") }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                0 -> EmployeeHomeTab(
                    displayName = displayName,
                    profile = profile,
                    employee = employee,
                    todayRecord = todayRecord,
                    effectiveStart = effectiveStart,
                    effectiveEnd = effectiveEnd,
                    effectiveGrace = effectiveGrace,
                    pendingLeavesCount = leavesList.count { it.status == "MENUNGGU" },
                    isBusy = isBusy,
                    onClockIn = { triggerActionFlow(PendingAttendanceAction.CLOCK_IN) },
                    onClockOut = { triggerActionFlow(PendingAttendanceAction.CLOCK_OUT) },
                    onOpenLeaves = { selectedTab = 2 },
                    onOpenHistory = { selectedTab = 1 }
                )
                1 -> EmployeeHistoryTab(records = attendanceList)
                2 -> EmployeeLeaveTab(
                    employeeName = displayName,
                    leaves = leavesList,
                    isBusy = isBusy,
                    onSubmitLeave = { type, start, end, reason, b64, done ->
                        viewModel.submitLeave(displayName, type, start, end, reason, b64, done)
                    }
                )
                3 -> EmployeeNotificationsTab(
                    notifications = notifList,
                    onMarkRead = { viewModel.markRead(it) }
                )
            }
        }
    }

    // Attendance Verification & Confirmation Dialog (GPS + Selfie mandatory)
    if (pendingAction != PendingAttendanceAction.NONE) {
        val isClockIn = pendingAction == PendingAttendanceAction.CLOCK_IN
        AlertDialog(
            onDismissRequest = { if (!isBusy) pendingAction = PendingAttendanceAction.NONE },
            title = {
                Text(
                    if (isClockIn) "Konfirmasi Absen Masuk" else "Konfirmasi Absen Pulang",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Step 1: GPS Location Status
                    Text("1. Lokasi GPS (Tanpa Batas Radius)", style = MaterialTheme.typography.labelLarge)
                    when {
                        isFetchingGps -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Membaca koordinat GPS aktual...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        gpsError != null -> {
                            Surface(
                                color = AlertCrimsonContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.WarningAmber, null, tint = AlertCrimson, modifier = Modifier.size(18.dp))
                                        Text("Status Lokasi Gagal", color = AlertCrimson, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    }
                                    Text(gpsError ?: "", color = AlertCrimson, style = MaterialTheme.typography.bodyMedium)
                                    OutlinedButton(onClick = { startGpsCapture() }) {
                                        Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Coba Ambil Lokasi Lagi")
                                    }
                                }
                            }
                        }
                        capturedLocation != null -> {
                            LocationPreviewCard(
                                latitude = capturedLocation!!.latitude,
                                longitude = capturedLocation!!.longitude,
                                accuracyMeters = capturedLocation!!.accuracyMeters,
                                address = capturedLocation!!.address,
                                mockSuspected = capturedLocation!!.mockLocationSuspected,
                                mockReason = capturedLocation!!.mockReason
                            )
                        }
                    }

                    // Step 2: Camera Selfie
                    Text("2. Foto Selfie Wajib", style = MaterialTheme.typography.labelLarge)
                    if (capturedPhotoBase64 != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Base64PhotoBox(
                                base64 = capturedPhotoBase64!!,
                                contentDescription = "Selfie terambil",
                                modifier = Modifier.size(84.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Outlined.CheckCircle, null, tint = EmeraldGreen, modifier = Modifier.size(16.dp))
                                    Text("Foto selfie siap", color = EmeraldGreen, style = MaterialTheme.typography.labelLarge)
                                }
                                OutlinedButton(onClick = { showCamera = true }) {
                                    Text("Foto Ulang")
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = { showCamera = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_selfie_camera_button")
                        ) {
                            Icon(Icons.Outlined.CameraAlt, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Ambil Foto Selfie Sekarang")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val photo = capturedPhotoBase64 ?: return@Button
                        val loc = capturedLocation ?: return@Button
                        if (isClockIn) {
                            viewModel.performClockIn(
                                employeeName = displayName,
                                photoBase64 = photo,
                                location = loc,
                                scheduledStartHm = effectiveStart,
                                graceMinutes = effectiveGrace
                            ) {
                                pendingAction = PendingAttendanceAction.NONE
                            }
                        } else if (todayRecord != null) {
                            viewModel.performClockOut(
                                todayRecord = todayRecord,
                                photoBase64 = photo,
                                location = loc
                            ) {
                                pendingAction = PendingAttendanceAction.NONE
                            }
                        }
                    },
                    enabled = !isBusy && capturedPhotoBase64 != null && capturedLocation != null,
                    modifier = Modifier.testTag("submit_attendance_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(if (isClockIn) "Kirim Absen Masuk" else "Kirim Absen Pulang")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingAction = PendingAttendanceAction.NONE },
                    enabled = !isBusy
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun EmployeeHomeTab(
    displayName: String,
    profile: Pengguna?,
    employee: Karyawan?,
    todayRecord: Kehadiran?,
    effectiveStart: String,
    effectiveEnd: String,
    effectiveGrace: Long,
    pendingLeavesCount: Int,
    isBusy: Boolean,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    onOpenLeaves: () -> Unit,
    onOpenHistory: () -> Unit
) {
    var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val hasClockedIn = todayRecord != null
    val hasClockedOut = !todayRecord?.clockOutTime.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile + Live Digital Clock Banner
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                EmeraldGreen
                            )
                        )
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!profile?.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile?.photoUrl,
                            contentDescription = "Foto profil $displayName",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(Color.White.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = employee?.let { "${it.position} • ${it.department}" }
                                ?: profile?.email ?: "Akun Karyawan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = WibTimeUtils.formatFullIndonesianDate(currentMillis),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "${WibTimeUtils.nowWibClockHms(currentMillis)} WIB",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            color = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Schedule, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                            Text(
                                text = "Jadwal: $effectiveStart – $effectiveEnd WIB (Toleransi ${effectiveGrace}m)",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        // TWO BIG PRIMARY ATTENDANCE BUTTONS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onClockIn,
                enabled = !hasClockedIn && !isBusy,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp)
                    .testTag("clock_in_button")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.Login, null, modifier = Modifier.size(26.dp))
                    Text("ABSEN MASUK", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }

            Button(
                onClick = onClockOut,
                enabled = hasClockedIn && !hasClockedOut && !isBusy,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = HarvestGold,
                    contentColor = Color.White,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp)
                    .testTag("clock_out_button")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null, modifier = Modifier.size(26.dp))
                    Text("ABSEN PULANG", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Today's Status Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Status Hari Ini", style = MaterialTheme.typography.titleMedium)
                    AttendanceStatusChip(
                        status = if (todayRecord != null) {
                            AttendanceStatus.safeValueOf(todayRecord.clockInStatus)
                        } else {
                            AttendanceStatus.ALPHA
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniMetricBox(
                        label = "Jam Masuk",
                        value = todayRecord?.clockInTime?.ifBlank { "-" } ?: "-",
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricBox(
                        label = "Jam Pulang",
                        value = todayRecord?.clockOutTime?.ifBlank { "-" } ?: "-",
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricBox(
                        label = "Total Durasi",
                        value = todayRecord?.let { WibTimeUtils.formatDuration(it.workDurationMinutes) } ?: "-",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (todayRecord != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.GpsFixed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = todayRecord.clockInAddress.ifBlank { "Lokasi tercatat" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "Anda belum absen masuk hari ini. Tekan ABSEN MASUK untuk mengambil selfie dan GPS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick shortcuts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onOpenLeaves,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Icon(Icons.Outlined.EventNote, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (pendingLeavesCount > 0) "Izin ($pendingLeavesCount)" else "Ajukan Izin",
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = onOpenHistory,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Icon(Icons.Outlined.History, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Riwayat", maxLines = 1)
            }
        }

        if (employee == null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.Badge, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Akun Google Anda aktif untuk absensi. Hubungi Admin HD TANI jika jabatan/jadwal khusus Anda belum ditautkan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
