package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAPPED_ADMIN_EMAIL = "hdtaninew99@gmail.com"
const val WIB_TIMEZONE_ID = "Asia/Jakarta"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val label: String) {
    ADMIN("Admin / Pemilik"),
    KARYAWAN("Karyawan");

    companion object {
        fun safeValueOf(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: KARYAWAN
    }
}

enum class AttendanceStatus(val label: String) {
    TEPAT_WAKTU("Tepat Waktu"),
    TERLAMBAT("Terlambat"),
    IZIN("Izin"),
    SAKIT("Sakit"),
    CUTI("Cuti"),
    ALPHA("Belum Hadir"),
    DIKOREKSI("Dikoreksi");

    companion object {
        fun safeValueOf(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: ALPHA
    }
}

enum class LeaveType(val label: String) {
    IZIN_PRIBADI("Izin Pribadi"),
    SAKIT("Sakit"),
    CUTI("Cuti"),
    MENDADAK("Keperluan Mendadak");

    companion object {
        fun safeValueOf(raw: String?): LeaveType =
            entries.firstOrNull { it.name == raw } ?: IZIN_PRIBADI
    }
}

enum class LeaveStatus(val label: String) {
    MENUNGGU("Menunggu"),
    DISETUJUI("Disetujui"),
    DITOLAK("Ditolak");

    companion object {
        fun safeValueOf(raw: String?): LeaveStatus =
            entries.firstOrNull { it.name == raw } ?: MENUNGGU
    }
}

@Keep
@IgnoreExtraProperties
data class Pengguna(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.KARYAWAN.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Karyawan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val fullName: String = "",
    val employeeCode: String = "",
    val position: String = "",
    val department: String = "",
    val phone: String = "",
    val customStartTime: String = "",
    val customEndTime: String = "",
    val customGraceMinutes: Long? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Kehadiran(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeName: String = "",
    val dateWib: String = "",
    val clockInTime: String = "",
    val clockInMillis: Long = 0L,
    val clockInStatus: String = AttendanceStatus.TEPAT_WAKTU.name,
    val clockInPhotoId: String = "",
    val clockInLocationId: String = "",
    val clockInAddress: String = "",
    val clockInMockFlag: Boolean = false,
    val clockOutTime: String = "",
    val clockOutMillis: Long = 0L,
    val clockOutPhotoId: String = "",
    val clockOutLocationId: String = "",
    val clockOutAddress: String = "",
    val clockOutMockFlag: Boolean = false,
    val workDurationMinutes: Long = 0L,
    val correctionReason: String = "",
    val correctedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FotoKehadiran(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kehadiranId: String = "",
    val type: String = "MASUK",
    val imageBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LokasiKehadiran(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kehadiranId: String = "",
    val type: String = "MASUK",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val address: String = "",
    val mockLocationSuspected: Boolean = false,
    val mockReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JadwalKerja(
    @DocumentId val id: String = "default",
    val name: String = "Jadwal Reguler HD TANI",
    val startTime: String = "06:00",
    val endTime: String = "17:00",
    val graceMinutes: Long = 15L,
    val workDays: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L),
    val timezone: String = WIB_TIMEZONE_ID,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PermintaanCuti(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeName: String = "",
    val type: String = LeaveType.IZIN_PRIBADI.name,
    val startDate: String = "",
    val endDate: String = "",
    val reason: String = "",
    val evidencePhotoId: String = "",
    val status: String = LeaveStatus.MENUNGGU.name,
    val adminNote: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Liburan(
    @DocumentId val id: String = "",
    val name: String = "",
    val dateWib: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Pemberitahuan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "SISTEM",
    val readStatus: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LogAudit(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val reason: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val grantedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun emailToAdminDocId(email: String): String =
    email.trim().lowercase()
        .replace("@", "__at__")
        .replace(".", "__dot__")
        .replace(Regex("[^a-z0-9_\\-]"), "_")

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val address: String,
    val mockLocationSuspected: Boolean,
    val mockReason: String
)
