package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminRecord
import com.example.data.AttendanceStatus
import com.example.data.CapturedLocation
import com.example.data.FotoKehadiran
import com.example.data.HdTaniRepository
import com.example.data.JadwalKerja
import com.example.data.Karyawan
import com.example.data.Kehadiran
import com.example.data.LeaveType
import com.example.data.Liburan
import com.example.data.LogAudit
import com.example.data.LokasiKehadiran
import com.example.data.Pemberitahuan
import com.example.data.Pengguna
import com.example.data.PermintaanCuti
import com.example.data.UiState
import com.example.data.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HdTaniViewModel(
    private val repository: HdTaniRepository,
    val currentUserId: String
) : ViewModel() {

    private val _roleState = MutableStateFlow<UiState<UserRole>>(UiState.Loading)
    val roleState: StateFlow<UiState<UserRole>> = _roleState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isAdminMode = MutableStateFlow(false)
    val isAdminMode: StateFlow<Boolean> = _isAdminMode.asStateFlow()

    val isPrimaryAdmin: Boolean
        get() = repository.isPrimaryAdmin()

    init {
        bootstrap()
    }

    fun bootstrap() {
        viewModelScope.launch {
            _roleState.value = UiState.Loading
            repository.bootstrapSignedInUser()
                .onSuccess { role ->
                    _roleState.value = UiState.Success(role)
                    _isAdminMode.value = (role == UserRole.ADMIN)
                }
                .onFailure { error ->
                    _roleState.value = UiState.Error(error.localizedMessage ?: "Gagal memuat profil akun.")
                }
        }
    }

    fun toggleAdminMode(showAdmin: Boolean) {
        _isAdminMode.value = showAdmin
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private fun <T> Flow<T>.toUiStateFlow(initial: UiState<T> = UiState.Loading, tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("HdTaniVM", "Error observing $tag", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = initial
            )

    // --- Employee Streams ---
    val myProfile: StateFlow<UiState<Pengguna?>> =
        repository.observeMyProfile(currentUserId).toUiStateFlow(tag = "profil")

    val myEmployee: StateFlow<UiState<Karyawan?>> =
        repository.observeMyEmployee(currentUserId).toUiStateFlow(tag = "karyawan")

    val schedule: StateFlow<UiState<JadwalKerja>> =
        repository.observeSchedule(currentUserId).toUiStateFlow(tag = "jadwal")

    val myAttendance: StateFlow<UiState<List<Kehadiran>>> =
        repository.observeMyAttendance(currentUserId).toUiStateFlow(tag = "kehadiran")

    val myLeaves: StateFlow<UiState<List<PermintaanCuti>>> =
        repository.observeMyLeaves(currentUserId).toUiStateFlow(tag = "cuti")

    val myNotifications: StateFlow<UiState<List<Pemberitahuan>>> =
        combine(
            repository.observeMyNotifications(currentUserId),
            repository.observeBroadcastNotifications(currentUserId)
        ) { mine, all ->
            (mine + all).distinctBy { it.id }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }.toUiStateFlow(tag = "pemberitahuan")

    val holidays: StateFlow<UiState<List<Liburan>>> =
        repository.observeHolidays(currentUserId).toUiStateFlow(tag = "liburan")

    // --- Admin Streams (collected only inside Admin UI) ---
    val allUsers: StateFlow<UiState<List<Pengguna>>> by lazy {
        repository.observeAllUsers(currentUserId).toUiStateFlow(tag = "semua pengguna")
    }

    val allEmployees: StateFlow<UiState<List<Karyawan>>> by lazy {
        repository.observeAllEmployees(currentUserId).toUiStateFlow(tag = "semua karyawan")
    }

    val allAttendance: StateFlow<UiState<List<Kehadiran>>> by lazy {
        repository.observeAllAttendance(currentUserId).toUiStateFlow(tag = "semua kehadiran")
    }

    val allLeaves: StateFlow<UiState<List<PermintaanCuti>>> by lazy {
        repository.observeAllLeaves(currentUserId).toUiStateFlow(tag = "semua izin")
    }

    val auditLogs: StateFlow<UiState<List<LogAudit>>> by lazy {
        repository.observeAuditLogs(currentUserId).toUiStateFlow(tag = "log audit")
    }

    val admins: StateFlow<UiState<List<AdminRecord>>> by lazy {
        repository.observeAdmins(currentUserId).toUiStateFlow(tag = "daftar admin")
    }

    fun addAdmin(email: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addAdminByEmail(email)
                .onSuccess {
                    _actionMessage.value = "Email $email berhasil ditambahkan sebagai admin."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal menambah admin: ${err.localizedMessage}"
                }
            _isBusy.value = false
        }
    }

    fun removeAdmin(record: AdminRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.removeAdmin(record)
                .onSuccess {
                    _actionMessage.value = "Akses admin untuk ${record.email} dihapus."
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal menghapus admin: ${err.localizedMessage}"
                }
            _isBusy.value = false
        }
    }

    // --- Mutations ---
    fun performClockIn(
        employeeName: String,
        photoBase64: String,
        location: CapturedLocation,
        scheduledStartHm: String,
        graceMinutes: Long,
        onSuccess: (Kehadiran) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.clockIn(employeeName, photoBase64, location, scheduledStartHm, graceMinutes)
                .onSuccess { record ->
                    _actionMessage.value = "Absen masuk berhasil pukul ${record.clockInTime} WIB (${AttendanceStatus.safeValueOf(record.clockInStatus).label})."
                    onSuccess(record)
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal absen masuk: ${err.localizedMessage ?: "Terjadi kesalahan"}"
                }
            _isBusy.value = false
        }
    }

    fun performClockOut(
        todayRecord: Kehadiran,
        photoBase64: String,
        location: CapturedLocation,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.clockOut(todayRecord, photoBase64, location)
                .onSuccess {
                    _actionMessage.value = "Absen pulang berhasil dicatat ke database online!"
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal absen pulang: ${err.localizedMessage ?: "Terjadi kesalahan"}"
                }
            _isBusy.value = false
        }
    }

    fun submitLeave(
        employeeName: String,
        type: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        evidenceBase64: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitLeaveRequest(employeeName, type, startDate, endDate, reason, evidenceBase64)
                .onSuccess {
                    _actionMessage.value = "Pengajuan ${type.label} berhasil dikirim untuk persetujuan admin."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal mengirim pengajuan: ${err.localizedMessage ?: "Coba lagi"}"
                }
            _isBusy.value = false
        }
    }

    fun markRead(notifId: String) {
        viewModelScope.launch { repository.markNotificationRead(notifId) }
    }

    fun addEmployee(
        fullName: String,
        email: String,
        code: String,
        position: String,
        department: String,
        phone: String,
        customStart: String,
        customEnd: String,
        customGrace: Long?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addEmployee(fullName, email, code, position, department, phone, customStart, customEnd, customGrace)
                .onSuccess {
                    _actionMessage.value = "Karyawan $fullName berhasil ditambahkan."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal menambah karyawan: ${err.localizedMessage}"
                }
            _isBusy.value = false
        }
    }

    fun updateEmployee(
        existing: Karyawan,
        fullName: String,
        position: String,
        department: String,
        phone: String,
        active: Boolean,
        customStart: String,
        customEnd: String,
        customGrace: Long?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateEmployee(existing, fullName, position, department, phone, active, customStart, customEnd, customGrace)
                .onSuccess {
                    _actionMessage.value = "Data karyawan $fullName diperbarui."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal memperbarui karyawan: ${err.localizedMessage}"
                }
            _isBusy.value = false
        }
    }

    fun deleteEmployee(karyawan: Karyawan) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteEmployee(karyawan)
                .onSuccess { _actionMessage.value = "Karyawan ${karyawan.fullName} dihapus." }
                .onFailure { err -> _actionMessage.value = "Gagal menghapus: ${err.localizedMessage}" }
            _isBusy.value = false
        }
    }

    fun correctAttendance(
        record: Kehadiran,
        status: AttendanceStatus,
        clockInHm: String,
        clockOutHm: String,
        reason: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.correctAttendance(record, status, clockInHm, clockOutHm, reason)
                .onSuccess {
                    _actionMessage.value = "Koreksi absensi disimpan & dicatat di Log Audit."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal mengoreksi: ${err.localizedMessage}"
                }
            _isBusy.value = false
        }
    }

    fun reviewLeave(leave: PermintaanCuti, approve: Boolean, note: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.reviewLeave(leave, approve, note)
                .onSuccess {
                    _actionMessage.value = if (approve) "Pengajuan disetujui." else "Pengajuan ditolak."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = "Gagal memproses pengajuan: ${err.localizedMessage}"
                }
            _isBusy.value = false
        }
    }

    fun saveSchedule(
        name: String,
        startTime: String,
        endTime: String,
        graceMinutes: Long,
        workDays: List<Long>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSchedule(name, startTime, endTime, graceMinutes, workDays)
                .onSuccess { _actionMessage.value = "Jadwal kerja WIB berhasil disimpan." }
                .onFailure { err -> _actionMessage.value = "Gagal menyimpan jadwal: ${err.localizedMessage}" }
            _isBusy.value = false
        }
    }

    fun addHoliday(name: String, dateWib: String, desc: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addHoliday(name, dateWib, desc)
                .onSuccess {
                    _actionMessage.value = "Hari libur '$name' ditambahkan."
                    onSuccess()
                }
                .onFailure { err -> _actionMessage.value = "Gagal menambah hari libur: ${err.localizedMessage}" }
            _isBusy.value = false
        }
    }

    fun deleteHoliday(holiday: Liburan) {
        viewModelScope.launch {
            repository.deleteHoliday(holiday)
                .onSuccess { _actionMessage.value = "Hari libur '${holiday.name}' dihapus." }
                .onFailure { err -> _actionMessage.value = "Gagal menghapus hari libur: ${err.localizedMessage}" }
        }
    }

    fun broadcast(title: String, message: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.broadcastNotification(title, message)
                .onSuccess {
                    _actionMessage.value = "Pengumuman dikirim ke seluruh karyawan."
                    onSuccess()
                }
                .onFailure { err -> _actionMessage.value = "Gagal mengirim pengumuman: ${err.localizedMessage}" }
            _isBusy.value = false
        }
    }

    fun setUserRole(user: Pengguna, makeAdmin: Boolean) {
        viewModelScope.launch {
            repository.setUserRole(user, makeAdmin)
                .onSuccess { _actionMessage.value = "Peran ${user.displayName} diperbarui." }
                .onFailure { err -> _actionMessage.value = "Gagal mengubah peran: ${err.localizedMessage}" }
        }
    }

    fun toggleUserActive(user: Pengguna, active: Boolean) {
        viewModelScope.launch {
            repository.toggleUserActive(user, active)
                .onSuccess { _actionMessage.value = "Status akun ${user.displayName} diperbarui." }
                .onFailure { err -> _actionMessage.value = "Gagal mengubah status akun: ${err.localizedMessage}" }
        }
    }

    suspend fun loadPhoto(photoId: String): FotoKehadiran? =
        repository.getPhotoById(photoId).getOrNull()

    suspend fun loadLocation(locationId: String): LokasiKehadiran? =
        repository.getLocationById(locationId).getOrNull()
}
