package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.FotoKehadiran
import com.example.data.Karyawan
import com.example.data.LeaveStatus
import com.example.data.LeaveType
import com.example.data.Pengguna
import com.example.data.PermintaanCuti
import com.example.data.UserRole
import com.example.data.WibTimeUtils
import com.example.ui.components.Base64PhotoBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LeaveStatusChip
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldGreen
import com.example.viewmodel.HdTaniViewModel

@Composable
fun AdminEmployeesTab(
    employees: List<Karyawan>,
    users: List<Pengguna>,
    isBusy: Boolean,
    viewModel: HdTaniViewModel
) {
    var subTab by remember { mutableStateOf(0) } // 0 = Data Karyawan, 1 = Akun Login Pengguna
    var showAddEdit by remember { mutableStateOf(false) }
    var editingEmp by remember { mutableStateOf<Karyawan?>(null) }
    var confirmDelete by remember { mutableStateOf<Karyawan?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Manajemen Karyawan & Akun", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        label = { Text("Karyawan (${employees.size})") }
                    )
                    FilterChip(
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        label = { Text("Akun Login (${users.size})") }
                    )
                }
            }

            if (subTab == 0) {
                if (employees.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.People,
                            title = "Belum Ada Karyawan Terdaftar",
                            subtitle = "Tekan tombol + untuk menambahkan 10–50 karyawan dengan email Google mereka."
                        )
                    }
                } else {
                    items(employees, key = { it.id }) { emp ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(emp.fullName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${emp.employeeCode} • ${emp.position} (${emp.department})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { editingEmp = emp; showAddEdit = true }) {
                                            Icon(Icons.Outlined.Edit, "Edit")
                                        }
                                        IconButton(onClick = { confirmDelete = emp }) {
                                            Icon(Icons.Outlined.Delete, "Hapus", tint = AlertCrimson)
                                        }
                                    }
                                }
                                Text(emp.email, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        color = if (emp.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            if (emp.active) "Aktif" else "Nonaktif",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.background,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            if (emp.userId.isNotBlank()) "Terhubung ke Google" else "Menunggu Login Pertama",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (emp.customStartTime.isNotBlank() && emp.customEndTime.isNotBlank()) {
                                    Text(
                                        "Jadwal khusus: ${emp.customStartTime}–${emp.customEndTime} WIB (toleransi ${emp.customGraceMinutes ?: 15}m)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(users, key = { it.userId }) { u ->
                    val isOwner = u.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                    val isAdmin = UserRole.safeValueOf(u.role) == UserRole.ADMIN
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(u.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(
                                    color = if (isAdmin) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        if (isOwner) "Pemilik Utama" else UserRole.safeValueOf(u.role).label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (!isOwner) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(onClick = { viewModel.setUserRole(u, !isAdmin) }) {
                                        Icon(Icons.Outlined.AdminPanelSettings, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isAdmin) "Jadikan Karyawan" else "Jadikan Admin")
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(if (u.active) "Aktif" else "Blokir", style = MaterialTheme.typography.labelMedium)
                                    Switch(
                                        checked = u.active,
                                        onCheckedChange = { viewModel.toggleUserActive(u, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (subTab == 0) {
            FloatingActionButton(
                onClick = { editingEmp = null; showAddEdit = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("add_employee_fab")
            ) {
                Icon(Icons.Outlined.Add, "Tambah Karyawan")
            }
        }
    }

    if (showAddEdit) {
        EmployeeFormDialog(
            existing = editingEmp,
            isBusy = isBusy,
            onDismiss = { showAddEdit = false },
            onSave = { name, email, code, pos, dept, phone, active, cStart, cEnd, cGrace ->
                if (editingEmp == null) {
                    viewModel.addEmployee(name, email, code, pos, dept, phone, cStart, cEnd, cGrace) {
                        showAddEdit = false
                    }
                } else {
                    viewModel.updateEmployee(editingEmp!!, name, pos, dept, phone, active, cStart, cEnd, cGrace) {
                        showAddEdit = false
                    }
                }
            }
        )
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hapus Karyawan?") },
            text = { Text("Data '${target.fullName}' akan dihapus dari daftar karyawan dan dicatat dalam Log Audit.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                    onClick = {
                        viewModel.deleteEmployee(target)
                        confirmDelete = null
                    }
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun EmployeeFormDialog(
    existing: Karyawan?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Boolean, String, String, Long?) -> Unit
) {
    var name by remember { mutableStateOf(existing?.fullName ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var code by remember { mutableStateOf(existing?.employeeCode ?: "") }
    var position by remember { mutableStateOf(existing?.position ?: "Staf Lapangan") }
    var department by remember { mutableStateOf(existing?.department ?: "Operasional") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var cStart by remember { mutableStateOf(existing?.customStartTime ?: "") }
    var cEnd by remember { mutableStateOf(existing?.customEndTime ?: "") }
    var cGrace by remember { mutableStateOf(existing?.customGraceMinutes?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Karyawan Baru" else "Edit Karyawan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Lengkap") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    enabled = existing == null,
                    label = { Text("Email Google Karyawan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = code, onValueChange = { code = it }, enabled = existing == null, label = { Text("Kode Karyawan (mis. HDT-001)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = position, onValueChange = { position = it }, label = { Text("Jabatan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text("Divisi / Departemen") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("No. HP (Opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Jadwal Khusus Karyawan (Opsional)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cStart, onValueChange = { cStart = it }, label = { Text("Masuk HH:mm") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cEnd, onValueChange = { cEnd = it }, label = { Text("Pulang HH:mm") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = cGrace, onValueChange = { cGrace = it.filter(Char::isDigit) }, label = { Text("Toleransi Menit") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (existing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Status Karyawan Aktif")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && name.isNotBlank() && email.contains("@"),
                onClick = {
                    onSave(name, email, code, position, department, phone, active, cStart, cEnd, cGrace.toLongOrNull())
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun AdminLeavesTab(
    leaves: List<PermintaanCuti>,
    isBusy: Boolean,
    viewModel: HdTaniViewModel
) {
    var selectedLeave by remember { mutableStateOf<PermintaanCuti?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Persetujuan Izin, Sakit & Cuti", style = MaterialTheme.typography.titleLarge)
            Text(
                "Menunggu persetujuan: ${leaves.count { it.status == "MENUNGGU" }} pengajuan",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (leaves.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.EventNote,
                    title = "Belum Ada Pengajuan",
                    subtitle = "Pengajuan izin, sakit, atau cuti dari karyawan akan muncul di sini secara real-time."
                )
            }
        } else {
            items(leaves, key = { it.id }) { l ->
                Card(
                    onClick = { selectedLeave = l },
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
                            Text(l.employeeName, style = MaterialTheme.typography.titleMedium)
                            LeaveStatusChip(LeaveStatus.safeValueOf(l.status))
                        }
                        Text(
                            "${LeaveType.safeValueOf(l.type).label} • ${WibTimeUtils.formatDateDisplay(l.startDate)} – ${WibTimeUtils.formatDateDisplay(l.endDate)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(l.reason, style = MaterialTheme.typography.bodyMedium)
                        if (l.evidencePhotoId.isNotBlank()) {
                            Text("📎 Ada lampiran bukti foto (ketuk untuk melihat)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (l.adminNote.isNotBlank()) {
                            Text("Catatan: ${l.adminNote}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    selectedLeave?.let { leave ->
        var evidence by remember { mutableStateOf<FotoKehadiran?>(null) }
        var note by remember { mutableStateOf(leave.adminNote) }

        LaunchedEffect(leave.id) {
            if (leave.evidencePhotoId.isNotBlank()) {
                evidence = viewModel.loadPhoto(leave.evidencePhotoId)
            }
        }

        AlertDialog(
            onDismissRequest = { selectedLeave = null },
            title = { Text("Tinjau Pengajuan ${leave.employeeName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${LeaveType.safeValueOf(leave.type).label}: ${leave.startDate} s/d ${leave.endDate}", style = MaterialTheme.typography.labelLarge)
                    Text(leave.reason, style = MaterialTheme.typography.bodyMedium)
                    evidence?.let {
                        Base64PhotoBox(it.imageBase64, "Bukti pendukung", Modifier.fillMaxWidth().height(180.dp))
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Catatan Admin") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                        onClick = { viewModel.reviewLeave(leave, false, note) { selectedLeave = null } }
                    ) {
                        Icon(Icons.Outlined.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tolak")
                    }
                    Button(
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                        onClick = { viewModel.reviewLeave(leave, true, note) { selectedLeave = null } }
                    ) {
                        Icon(Icons.Outlined.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Setujui")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedLeave = null }) { Text("Tutup") }
            }
        )
    }
}
