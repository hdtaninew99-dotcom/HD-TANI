package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceStatus
import com.example.data.JadwalKerja
import com.example.data.Karyawan
import com.example.data.Kehadiran
import com.example.data.Liburan
import com.example.data.LogAudit
import com.example.data.PermintaanCuti
import com.example.data.ReportExporter
import com.example.data.WibTimeUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.HdTaniViewModel

@Composable
fun AdminScheduleTab(
    schedule: JadwalKerja,
    holidays: List<Liburan>,
    auditLogs: List<LogAudit>,
    isBusy: Boolean,
    viewModel: HdTaniViewModel
) {
    var schedName by remember(schedule.name) { mutableStateOf(schedule.name) }
    var startTime by remember(schedule.startTime) { mutableStateOf(schedule.startTime) }
    var endTime by remember(schedule.endTime) { mutableStateOf(schedule.endTime) }
    var graceText by remember(schedule.graceMinutes) { mutableStateOf(schedule.graceMinutes.toString()) }
    var workDays by remember(schedule.workDays) { mutableStateOf(schedule.workDays.toSet()) }

    var holName by remember { mutableStateOf("") }
    var holDate by remember { mutableStateOf(WibTimeUtils.todayWibDate()) }
    var holDesc by remember { mutableStateOf("") }

    var bcTitle by remember { mutableStateOf("") }
    var bcMessage by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Schedule Config
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Pengaturan Jam Kerja (WIB)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Zona Waktu: Asia/Jakarta • Berlaku bagi karyawan tanpa jadwal khusus.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = schedName, onValueChange = { schedName = it }, label = { Text("Nama Jadwal") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Jam Masuk (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("Jam Pulang (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = graceText,
                        onValueChange = { graceText = it.filter(Char::isDigit) },
                        label = { Text("Batas Toleransi Terlambat (menit)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Hari Kerja Aktif", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..7).forEach { day ->
                            val selected = workDays.contains(day.toLong())
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    workDays = if (selected && workDays.size > 1) {
                                        workDays - day.toLong()
                                    } else {
                                        workDays + day.toLong()
                                    }
                                },
                                label = { Text(WibTimeUtils.dayLabelShort(day)) }
                            )
                        }
                    }
                    Button(
                        enabled = !isBusy && WibTimeUtils.isValidTimeFormat(startTime) && WibTimeUtils.isValidTimeFormat(endTime),
                        onClick = {
                            viewModel.saveSchedule(
                                name = schedName,
                                startTime = startTime,
                                endTime = endTime,
                                graceMinutes = graceText.toLongOrNull() ?: 15L,
                                workDays = workDays.toList()
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Save, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Simpan Jadwal Kerja")
                    }
                }
            }
        }

        // Holidays
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Hari Libur Perusahaan", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = holName, onValueChange = { holName = it }, label = { Text("Nama Hari Libur") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = holDate, onValueChange = { holDate = it }, label = { Text("Tanggal (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = holDesc, onValueChange = { holDesc = it }, label = { Text("Keterangan (Opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        enabled = !isBusy && holName.isNotBlank() && WibTimeUtils.isValidDateFormat(holDate),
                        onClick = {
                            viewModel.addHoliday(holName, holDate, holDesc) {
                                holName = ""
                                holDesc = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Tambah Hari Libur")
                    }
                    holidays.forEach { h ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(h.name, style = MaterialTheme.typography.bodyLarge)
                                Text(WibTimeUtils.formatDateDisplay(h.dateWib), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.deleteHoliday(h) }) {
                                Icon(Icons.Outlined.Delete, "Hapus libur", tint = AlertCrimson)
                            }
                        }
                    }
                }
            }
        }

        // Broadcast Announcement
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Campaign, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Kirim Pengumuman Karyawan", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(value = bcTitle, onValueChange = { bcTitle = it }, label = { Text("Judul Pengumuman") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bcMessage, onValueChange = { bcMessage = it }, label = { Text("Isi Pesan") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        enabled = !isBusy && bcTitle.isNotBlank() && bcMessage.isNotBlank(),
                        onClick = {
                            viewModel.broadcast(bcTitle, bcMessage) {
                                bcTitle = ""
                                bcMessage = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Kirim ke Semua Karyawan")
                    }
                }
            }
        }

        // Audit Log
        item {
            Text("Log Audit Sistem (Tak Dapat Diubah)", style = MaterialTheme.typography.titleMedium)
        }
        if (auditLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.History,
                    title = "Belum Ada Aktivitas Audit",
                    subtitle = "Setiap koreksi absensi, perubahan jadwal, dan persetujuan izin otomatis tercatat di sini."
                )
            }
        } else {
            items(auditLogs.take(30), key = { it.id }) { log ->
                Card(
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${log.action} • ${log.summary}", style = MaterialTheme.typography.labelLarge)
                        Text("Alasan: ${log.reason}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Oleh: ${log.actorEmail}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

private enum class ReportType(val label: String) {
    HARIAN("Harian"),
    MINGGUAN("Mingguan"),
    BULANAN("Bulanan"),
    PER_KARYAWAN("Per Karyawan"),
    IZIN_SAKIT("Rekap Izin/Sakit"),
    JAM_KERJA("Total Jam Kerja")
}

@Composable
fun AdminReportsTab(
    employees: List<Karyawan>,
    attendanceList: List<Kehadiran>,
    leavesList: List<PermintaanCuti>
) {
    val context = LocalContext.current
    var selectedReport by remember { mutableStateOf(ReportType.HARIAN) }
    var dateInput by remember { mutableStateOf(WibTimeUtils.todayWibDate()) }
    var nameFilter by remember { mutableStateOf("") }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    val weekAgo = WibTimeUtils.dateDaysAgo(6)
    val monthPrefix = dateInput.take(7)

    val filteredAttendance = attendanceList.filter { rec ->
        val matchesDate = when (selectedReport) {
            ReportType.HARIAN -> rec.dateWib == dateInput
            ReportType.MINGGUAN -> rec.dateWib >= weekAgo && rec.dateWib <= WibTimeUtils.todayWibDate()
            ReportType.BULANAN -> rec.dateWib.startsWith(monthPrefix)
            ReportType.PER_KARYAWAN, ReportType.JAM_KERJA, ReportType.IZIN_SAKIT -> true
        }
        val matchesName = nameFilter.isBlank() || rec.employeeName.contains(nameFilter, ignoreCase = true)
        matchesDate && matchesName
    }

    val filteredLeaves = leavesList.filter { l ->
        nameFilter.isBlank() || l.employeeName.contains(nameFilter, ignoreCase = true)
    }

    val totalWorkMinutes = filteredAttendance.sumOf { it.workDurationMinutes }
    val lateTotal = filteredAttendance.count { it.clockInStatus == AttendanceStatus.TERLAMBAT.name }

    val hoursByEmployee = filteredAttendance
        .groupBy { it.employeeName }
        .map { (name, list) ->
            Triple(name, list.size, list.sumOf { it.workDurationMinutes })
        }
        .sortedByDescending { it.third }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Laporan Kehadiran Otomatis", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportType.entries.forEach { rt ->
                    FilterChip(
                        selected = selectedReport == rt,
                        onClick = { selectedReport = rt },
                        label = { Text(rt.label) }
                    )
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = dateInput,
                            onValueChange = { if (it.length <= 10) dateInput = it },
                            label = { Text("Tanggal / Bulan") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = nameFilter,
                            onValueChange = { nameFilter = it },
                            label = { Text("Filter Nama") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                ReportExporter.exportExcelCsv(context, "Laporan ${selectedReport.label}", filteredAttendance, filteredLeaves)
                                    .onSuccess { file ->
                                        exportStatus = "File Excel (CSV) siap: ${file.name}"
                                        ReportExporter.shareFile(context, file, "text/csv")
                                    }
                                    .onFailure { exportStatus = "Gagal ekspor CSV: ${it.localizedMessage}" }
                            },
                            modifier = Modifier.weight(1f).testTag("export_csv_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.TableChart, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                ReportExporter.exportPdf(
                                    context,
                                    "Laporan ${selectedReport.label}",
                                    "Filter: $dateInput ${if (nameFilter.isNotBlank()) "• $nameFilter" else ""}",
                                    filteredAttendance,
                                    filteredLeaves
                                ).onSuccess { file ->
                                    exportStatus = "File PDF siap: ${file.name}"
                                    ReportExporter.shareFile(context, file, "application/pdf")
                                }.onFailure { exportStatus = "Gagal ekspor PDF: ${it.localizedMessage}" }
                            },
                            modifier = Modifier.weight(1f).testTag("export_pdf_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportPdf(
                                    context,
                                    "Laporan ${selectedReport.label}",
                                    "Cetak Laporan HD TANI",
                                    filteredAttendance,
                                    filteredLeaves
                                ).onSuccess { file ->
                                    ReportExporter.printPdfFile(context, file)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cetak", maxLines = 1)
                        }
                    }
                    exportStatus?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Summary line
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total Catatan", style = MaterialTheme.typography.labelMedium)
                        Text("${filteredAttendance.size}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        Text("Terlambat", style = MaterialTheme.typography.labelMedium)
                        Text("$lateTotal", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        Text("Total Jam Kerja", style = MaterialTheme.typography.labelMedium)
                        Text(WibTimeUtils.formatDuration(totalWorkMinutes), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (selectedReport == ReportType.IZIN_SAKIT) {
            items(filteredLeaves, key = { it.id }) { l ->
                Card(
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${l.employeeName} — ${l.type} (${l.status})", style = MaterialTheme.typography.titleMedium)
                        Text("${l.startDate} s/d ${l.endDate} • ${l.reason}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else if (selectedReport == ReportType.JAM_KERJA || selectedReport == ReportType.PER_KARYAWAN) {
            items(hoursByEmployee, key = { it.first }) { (empName, days, mins) ->
                Card(
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(empName, style = MaterialTheme.typography.titleMedium)
                            Text("$days hari hadir", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(WibTimeUtils.formatDuration(mins), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        } else {
            if (filteredAttendance.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Description,
                        title = "Tidak Ada Data pada Filter Ini",
                        subtitle = "Coba pilih laporan Mingguan/Bulanan atau ubah tanggal filter."
                    )
                }
            } else {
                items(filteredAttendance, key = { it.id }) { r ->
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.employeeName, style = MaterialTheme.typography.titleMedium)
                                Text("${r.dateWib} • ${r.clockInTime}–${r.clockOutTime.ifBlank { "-" }} WIB", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelMedium)
                            }
                            Text(
                                WibTimeUtils.formatDuration(r.workDurationMinutes),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
