package com.example.ui.employee

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceStatus
import com.example.data.ImageUtils
import com.example.data.Kehadiran
import com.example.data.LeaveStatus
import com.example.data.LeaveType
import com.example.data.Pemberitahuan
import com.example.data.PermintaanCuti
import com.example.data.WibTimeUtils
import com.example.ui.components.AttendanceStatusChip
import com.example.ui.components.Base64PhotoBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LeaveStatusChip
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun EmployeeHistoryTab(records: List<Kehadiran>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Riwayat Kehadiran Pribadi", style = MaterialTheme.typography.titleLarge)
            Text(
                "Total ${records.size} catatan • Waktu zona WIB (Asia/Jakarta)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
        }
        if (records.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.History,
                    title = "Belum Ada Riwayat",
                    subtitle = "Catatan absen masuk dan pulang Anda akan tampil secara real-time di sini."
                )
            }
        } else {
            items(records, key = { it.id }) { item ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                WibTimeUtils.formatDateDisplay(item.dateWib),
                                style = MaterialTheme.typography.titleMedium
                            )
                            AttendanceStatusChip(AttendanceStatus.safeValueOf(item.clockInStatus))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.Schedule, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text(
                                    "Masuk: ${item.clockInTime} • Pulang: ${item.clockOutTime.ifBlank { "-" }}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        Text(
                            "Durasi kerja: ${WibTimeUtils.formatDuration(item.workDurationMinutes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                            Text(
                                item.clockInAddress.ifBlank { "Lokasi tercatat" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.correctionReason.isNotBlank()) {
                            Text(
                                "Koreksi admin: ${item.correctionReason}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmployeeLeaveTab(
    employeeName: String,
    leaves: List<PermintaanCuti>,
    isBusy: Boolean,
    onSubmitLeave: (LeaveType, String, String, String, String?, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Pengajuan Izin, Sakit & Cuti", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Lampirkan bukti foto bila diperlukan. Admin akan meninjau pengajuan Anda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (leaves.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.EventNote,
                        title = "Belum Ada Pengajuan",
                        subtitle = "Tekan tombol + di kanan bawah untuk mengajukan izin, sakit, atau cuti."
                    )
                }
            } else {
                items(leaves, key = { it.id }) { leave ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    LeaveType.safeValueOf(leave.type).label,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                LeaveStatusChip(LeaveStatus.safeValueOf(leave.status))
                            }
                            Text(
                                "${WibTimeUtils.formatDateDisplay(leave.startDate)} s/d ${WibTimeUtils.formatDateDisplay(leave.endDate)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(leave.reason, style = MaterialTheme.typography.bodyMedium)
                            if (leave.adminNote.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.background,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Catatan Admin: ${leave.adminNote}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showForm = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_leave_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Ajukan Izin")
        }
    }

    if (showForm) {
        var selectedType by remember { mutableStateOf(LeaveType.IZIN_PRIBADI) }
        var startDate by remember { mutableStateOf(WibTimeUtils.todayWibDate()) }
        var endDate by remember { mutableStateOf(WibTimeUtils.todayWibDate()) }
        var reason by remember { mutableStateOf("") }
        var evidenceBase64 by remember { mutableStateOf<String?>(null) }
        var formError by remember { mutableStateOf<String?>(null) }

        val photoPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                evidenceBase64 = ImageUtils.uriToCompressedBase64(context, uri)
            }
        }

        AlertDialog(
            onDismissRequest = { if (!isBusy) showForm = false },
            title = { Text("Ajukan Izin / Cuti") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Jenis Pengajuan", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LeaveType.entries.chunked(2).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowItems.forEach { t ->
                                    FilterChip(
                                        selected = selectedType == t,
                                        onClick = { selectedType = t },
                                        label = { Text(t.label, maxLines = 1) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Tanggal Mulai (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("Tanggal Selesai (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Alasan Pengajuan") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.AttachFile, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (evidenceBase64 != null) "Bukti Foto Terlampir (Ganti)" else "Lampirkan Bukti Foto (Opsional)")
                    }
                    if (evidenceBase64 != null) {
                        Base64PhotoBox(
                            base64 = evidenceBase64!!,
                            contentDescription = "Pratinjau bukti",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                        )
                    }
                    if (formError != null) {
                        Text(
                            formError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        if (!WibTimeUtils.isValidDateFormat(startDate) || !WibTimeUtils.isValidDateFormat(endDate)) {
                            formError = "Gunakan format tanggal YYYY-MM-DD."
                            return@Button
                        }
                        if (reason.isBlank()) {
                            formError = "Alasan wajib diisi."
                            return@Button
                        }
                        formError = null
                        onSubmitLeave(selectedType, startDate, endDate, reason, evidenceBase64) {
                            showForm = false
                        }
                    }
                ) {
                    Text("Kirim Pengajuan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForm = false }, enabled = !isBusy) { Text("Batal") }
            }
        )
    }
}

@Composable
fun EmployeeNotificationsTab(
    notifications: List<Pemberitahuan>,
    onMarkRead: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Notifikasi & Pengumuman", style = MaterialTheme.typography.titleLarge)
        }
        if (notifications.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Notifications,
                    title = "Belum Ada Notifikasi",
                    subtitle = "Informasi konfirmasi absensi, status izin, dan pengumuman admin akan tampil di sini."
                )
            }
        } else {
            items(notifications, key = { it.id }) { n ->
                val isUnread = !n.readStatus && n.userId != "ALL"
                Card(
                    onClick = { if (isUnread) onMarkRead(n.id) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUnread) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Notifications,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                n.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(
                                n.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                if (n.userId == "ALL") "Pengumuman Perusahaan" else n.type,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
