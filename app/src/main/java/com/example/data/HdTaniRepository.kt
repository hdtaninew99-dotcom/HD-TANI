package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class HdTaniRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUser(): FirebaseUser =
        auth.currentUser
            ?: throw IllegalStateException("Pengguna belum masuk dengan Google.")

    private fun requireUserId(): String = requireUser().uid

    private fun safeDocId(prefix: String): String =
        "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"

    private fun <T> Flow<T>.logFirestoreErrors(path: String, op: OperationType, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exc = firestoreError ?: (error as? Exception)
            if (exc != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exc, op, path)
            }
            throw error
        }

    // --- AUTH BOOTSTRAP & ROLE CHECK ---

    fun isPrimaryAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        val email = user.email ?: return false
        return user.isEmailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun bootstrapSignedInUser(): Result<UserRole> = try {
        val user = requireUser()
        val uid = user.uid
        val email = user.email ?: "${uid}@google.local"
        val isBootstrapped = user.isEmailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

        var isAdminGrant = isBootstrapped
        if (!isAdminGrant && user.isEmailVerified && !user.email.isNullOrBlank()) {
            val emailDocId = emailToAdminDocId(user.email!!)
            val emailAdminDoc = try {
                db.collection("admins").document(emailDocId).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            isAdminGrant = emailAdminDoc != null && emailAdminDoc.exists()
        }
        if (!isAdminGrant) {
            val adminDoc = try {
                db.collection("admins").document(uid).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            isAdminGrant = adminDoc != null && adminDoc.exists()
        }

        val role = if (isAdminGrant) UserRole.ADMIN else UserRole.KARYAWAN
        val profileRef = db.collection("pengguna").document(uid)
        val existing = profileRef.get().await()

        if (!existing.exists()) {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "email" to email.take(160),
                "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")).take(120),
                "role" to role.name,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val photoUrl = user.photoUrl?.toString()?.take(600)
            if (!photoUrl.isNullOrBlank()) payload["photoUrl"] = photoUrl
            profileRef.set(payload).await()
        } else if (isAdminGrant && existing.getString("role") != UserRole.ADMIN.name) {
            profileRef.update(
                mapOf(
                    "role" to UserRole.ADMIN.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (!isAdminGrant && existing.getString("role") == UserRole.ADMIN.name) {
            // Best-effort sync downgrade when primary admin removed user from admins list
            try {
                profileRef.update(
                    mapOf(
                        "role" to UserRole.KARYAWAN.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
            }
        }

        // Auto-link pre-registered karyawan record by verified email if unlinked
        if (user.isEmailVerified && !user.email.isNullOrBlank()) {
            try {
                val matches = db.collection("karyawan")
                    .whereEqualTo("email", user.email)
                    .get()
                    .await()
                for (doc in matches.documents) {
                    val linkedUid = doc.getString("userId") ?: ""
                    if (linkedUid.isBlank()) {
                        doc.reference.update(
                            mapOf(
                                "userId" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, "karyawan")
            }
        }

        // Ensure default schedule exists when admin logs in for the first time
        if (isAdminGrant) {
            val schedRef = db.collection("jadwal_kerja").document("default")
            val schedSnap = try { schedRef.get().await() } catch (_: Exception) { null }
            if (schedSnap != null && !schedSnap.exists()) {
                schedRef.set(
                    mapOf(
                        "name" to "Jadwal Reguler HD TANI",
                        "startTime" to "06:00",
                        "endTime" to "17:00",
                        "graceMinutes" to 15L,
                        "workDays" to listOf(1L, 2L, 3L, 4L, 5L, 6L),
                        "timezone" to WIB_TIMEZONE_ID,
                        "updatedBy" to email.take(160),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        Result.success(role)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "pengguna/${auth.currentUser?.uid ?: "none"}")
        Result.failure(e)
    }

    // --- REALTIME OBSERVERS ---

    fun observeMyProfile(uid: String): Flow<Pengguna?> = flow {
        val path = "pengguna/$uid"
        emitAll(
            db.collection("pengguna").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(Pengguna::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(path, OperationType.GET, uid)
        )
    }

    fun observeMyEmployee(uid: String): Flow<Karyawan?> = flow {
        val path = "karyawan"
        emitAll(
            db.collection("karyawan")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Karyawan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .firstOrNull()
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeSchedule(uid: String): Flow<JadwalKerja> = flow {
        val path = "jadwal_kerja/default"
        emitAll(
            db.collection("jadwal_kerja").document("default")
                .snapshots()
                .map { snap ->
                    snap.toObject(JadwalKerja::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: JadwalKerja()
                }
                .logFirestoreErrors(path, OperationType.GET, uid)
        )
    }

    fun observeMyAttendance(uid: String): Flow<List<Kehadiran>> = flow {
        val path = "kehadiran"
        emitAll(
            db.collection("kehadiran")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Kehadiran::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { "${it.dateWib}_${it.clockInTime}" }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeMyLeaves(uid: String): Flow<List<PermintaanCuti>> = flow {
        val path = "permintaan_cuti"
        emitAll(
            db.collection("permintaan_cuti")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PermintaanCuti::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeMyNotifications(uid: String): Flow<List<Pemberitahuan>> = flow {
        val path = "pemberitahuan"
        emitAll(
            db.collection("pemberitahuan")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Pemberitahuan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeBroadcastNotifications(uid: String): Flow<List<Pemberitahuan>> = flow {
        val path = "pemberitahuan"
        emitAll(
            db.collection("pemberitahuan")
                .whereEqualTo("userId", "ALL")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Pemberitahuan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeHolidays(uid: String): Flow<List<Liburan>> = flow {
        val path = "liburan"
        emitAll(
            db.collection("liburan")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Liburan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dateWib }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    // --- ADMIN REALTIME OBSERVERS ---

    fun observeAllUsers(uid: String): Flow<List<Pengguna>> = flow {
        val path = "pengguna"
        emitAll(
            db.collection("pengguna")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Pengguna::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeAllEmployees(uid: String): Flow<List<Karyawan>> = flow {
        val path = "karyawan"
        emitAll(
            db.collection("karyawan")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Karyawan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName.lowercase() }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeAllAttendance(uid: String): Flow<List<Kehadiran>> = flow {
        val path = "kehadiran"
        emitAll(
            db.collection("kehadiran")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Kehadiran::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { "${it.dateWib}_${it.clockInTime}" }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeAllLeaves(uid: String): Flow<List<PermintaanCuti>> = flow {
        val path = "permintaan_cuti"
        emitAll(
            db.collection("permintaan_cuti")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PermintaanCuti::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    fun observeAuditLogs(uid: String): Flow<List<LogAudit>> = flow {
        val path = "log_audit"
        emitAll(
            db.collection("log_audit")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LogAudit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    // --- DETAIL FETCHERS ---

    suspend fun getPhotoById(photoId: String): Result<FotoKehadiran?> = try {
        if (photoId.isBlank()) return Result.success(null)
        val snap = db.collection("foto_kehadiran").document(photoId).get().await()
        Result.success(snap.toObject(FotoKehadiran::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "foto_kehadiran/$photoId")
        Result.failure(e)
    }

    suspend fun getLocationById(locationId: String): Result<LokasiKehadiran?> = try {
        if (locationId.isBlank()) return Result.success(null)
        val snap = db.collection("lokasi_kehadiran").document(locationId).get().await()
        Result.success(snap.toObject(LokasiKehadiran::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "lokasi_kehadiran/$locationId")
        Result.failure(e)
    }

    // --- EMPLOYEE ACTIONS: CLOCK IN / CLOCK OUT ---

    suspend fun clockIn(
        employeeName: String,
        photoBase64: String,
        location: CapturedLocation,
        scheduledStartHm: String,
        graceMinutes: Long
    ): Result<Kehadiran> = try {
        val uid = requireUserId()
        require(photoBase64.length in 10..350_000) { "Foto selfie tidak valid atau terlalu besar." }

        val nowMillis = System.currentTimeMillis()
        val dateWib = WibTimeUtils.todayWibDate(nowMillis)
        val timeHm = WibTimeUtils.nowWibTimeHm(nowMillis)
        val kehadiranId = "${uid}_${dateWib}"

        val existingSnap = db.collection("kehadiran").document(kehadiranId).get().await()
        if (existingSnap.exists()) {
            return Result.failure(IllegalStateException("Anda sudah melakukan absen masuk hari ini ($dateWib)."))
        }

        val status = WibTimeUtils.evaluateClockInStatus(timeHm, scheduledStartHm, graceMinutes)
        val photoId = safeDocId("foto_in")
        val locId = safeDocId("lok_in")

        db.collection("foto_kehadiran").document(photoId).set(
            mapOf(
                "userId" to uid,
                "kehadiranId" to kehadiranId,
                "type" to "MASUK",
                "imageBase64" to photoBase64,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("lokasi_kehadiran").document(locId).set(
            mapOf(
                "userId" to uid,
                "kehadiranId" to kehadiranId,
                "type" to "MASUK",
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "accuracyMeters" to location.accuracyMeters,
                "address" to location.address.take(300),
                "mockLocationSuspected" to location.mockLocationSuspected,
                "mockReason" to location.mockReason.take(200),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val payload = mapOf(
            "userId" to uid,
            "employeeName" to employeeName.take(120).ifBlank { "Karyawan" },
            "dateWib" to dateWib,
            "clockInTime" to timeHm,
            "clockInMillis" to nowMillis,
            "clockInStatus" to status.name,
            "clockInPhotoId" to photoId,
            "clockInLocationId" to locId,
            "clockInAddress" to location.address.take(300),
            "clockInMockFlag" to location.mockLocationSuspected,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("kehadiran").document(kehadiranId).set(payload).await()

        // Personal confirmation notification
        db.collection("pemberitahuan").document(safeDocId("notif")).set(
            mapOf(
                "userId" to uid,
                "title" to "Absen Masuk Berhasil",
                "message" to "Tercatat pukul $timeHm WIB (${status.label}) di ${location.address.take(120)}",
                "type" to "ABSENSI",
                "readStatus" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val saved = db.collection("kehadiran").document(kehadiranId).get().await()
            .toObject(Kehadiran::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: Kehadiran(id = kehadiranId, userId = uid, dateWib = dateWib, clockInTime = timeHm, clockInStatus = status.name)
        Result.success(saved)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "kehadiran")
        Result.failure(e)
    }

    suspend fun clockOut(
        todayAttendance: Kehadiran,
        photoBase64: String,
        location: CapturedLocation
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(todayAttendance.id.isNotBlank()) { "Belum ada absen masuk hari ini." }
        require(todayAttendance.clockOutTime.isBlank()) { "Anda sudah melakukan absen pulang hari ini." }
        require(photoBase64.length in 10..350_000) { "Foto selfie tidak valid atau terlalu besar." }

        val nowMillis = System.currentTimeMillis()
        val timeHm = WibTimeUtils.nowWibTimeHm(nowMillis)
        val durationMin = WibTimeUtils.computeDurationMinutes(todayAttendance.clockInMillis, nowMillis)
        val photoId = safeDocId("foto_out")
        val locId = safeDocId("lok_out")

        db.collection("foto_kehadiran").document(photoId).set(
            mapOf(
                "userId" to uid,
                "kehadiranId" to todayAttendance.id,
                "type" to "PULANG",
                "imageBase64" to photoBase64,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("lokasi_kehadiran").document(locId).set(
            mapOf(
                "userId" to uid,
                "kehadiranId" to todayAttendance.id,
                "type" to "PULANG",
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "accuracyMeters" to location.accuracyMeters,
                "address" to location.address.take(300),
                "mockLocationSuspected" to location.mockLocationSuspected,
                "mockReason" to location.mockReason.take(200),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("kehadiran").document(todayAttendance.id).update(
            mapOf(
                "clockOutTime" to timeHm,
                "clockOutMillis" to nowMillis,
                "clockOutPhotoId" to photoId,
                "clockOutLocationId" to locId,
                "clockOutAddress" to location.address.take(300),
                "clockOutMockFlag" to location.mockLocationSuspected,
                "workDurationMinutes" to durationMin,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("pemberitahuan").document(safeDocId("notif")).set(
            mapOf(
                "userId" to uid,
                "title" to "Absen Pulang Berhasil",
                "message" to "Pulang pukul $timeHm WIB. Total durasi: ${WibTimeUtils.formatDuration(durationMin)}",
                "type" to "ABSENSI",
                "readStatus" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "kehadiran/${todayAttendance.id}")
        Result.failure(e)
    }

    // --- LEAVE / PERMISSION SUBMISSION ---

    suspend fun submitLeaveRequest(
        employeeName: String,
        type: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        evidenceBase64: String?
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(WibTimeUtils.isValidDateFormat(startDate)) { "Format tanggal mulai harus YYYY-MM-DD" }
        require(WibTimeUtils.isValidDateFormat(endDate)) { "Format tanggal selesai harus YYYY-MM-DD" }
        require(reason.isNotBlank() && reason.length <= 600) { "Alasan wajib diisi (maks 600 karakter)." }

        val cutiId = safeDocId("cuti")
        var photoId: String? = null
        if (!evidenceBase64.isNullOrBlank() && evidenceBase64.length in 10..350_000) {
            photoId = safeDocId("bukti")
            db.collection("foto_kehadiran").document(photoId).set(
                mapOf(
                    "userId" to uid,
                    "kehadiranId" to cutiId,
                    "type" to "BUKTI_IZIN",
                    "imageBase64" to evidenceBase64,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val payload = mapOf(
            "userId" to uid,
            "employeeName" to employeeName.take(120).ifBlank { "Karyawan" },
            "type" to type.name,
            "startDate" to startDate,
            "endDate" to endDate,
            "reason" to reason.trim().take(600),
            "evidencePhotoId" to photoId,
            "status" to LeaveStatus.MENUNGGU.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        db.collection("permintaan_cuti").document(cutiId).set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "permintaan_cuti")
        Result.failure(e)
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> = try {
        requireUserId()
        db.collection("pemberitahuan").document(notifId).update(
            mapOf("readStatus" to true)
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "pemberitahuan/$notifId")
        Result.failure(e)
    }

    // --- ADMIN ACTIONS ---

    private suspend fun writeAudit(
        action: String,
        targetCollection: String,
        targetId: String,
        reason: String,
        summary: String
    ) {
        val user = requireUser()
        db.collection("log_audit").document(safeDocId("audit")).set(
            mapOf(
                "actorUid" to user.uid,
                "actorEmail" to (user.email ?: user.uid).take(160),
                "action" to action.take(80),
                "targetCollection" to targetCollection.take(60),
                "targetId" to targetId.take(160),
                "reason" to reason.ifBlank { "Aksi administratif" }.take(400),
                "summary" to summary.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun addEmployee(
        fullName: String,
        email: String,
        employeeCode: String,
        position: String,
        department: String,
        phone: String,
        customStartTime: String,
        customEndTime: String,
        customGraceMinutes: Long?
    ): Result<Unit> = try {
        requireUserId()
        require(fullName.isNotBlank()) { "Nama karyawan wajib diisi." }
        require(email.contains("@")) { "Email Google karyawan tidak valid." }

        val id = safeDocId("kar")
        val payload = mapOf(
            "userId" to "",
            "email" to email.trim().lowercase().take(160),
            "fullName" to fullName.trim().take(120),
            "employeeCode" to employeeCode.trim().ifBlank { "HDT-${(100..999).random()}" }.take(40),
            "position" to position.trim().ifBlank { "Staf Lapangan" }.take(80),
            "department" to department.trim().ifBlank { "Operasional" }.take(80),
            "phone" to phone.trim().take(40).ifBlank { null },
            "customStartTime" to customStartTime.trim().takeIf { WibTimeUtils.isValidTimeFormat(it) },
            "customEndTime" to customEndTime.trim().takeIf { WibTimeUtils.isValidTimeFormat(it) },
            "customGraceMinutes" to customGraceMinutes?.coerceIn(0L, 180L),
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        db.collection("karyawan").document(id).set(payload).await()
        writeAudit("ADD_EMPLOYEE", "karyawan", id, "Penambahan data karyawan baru", "Menambah karyawan: $fullName ($email)")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "karyawan")
        Result.failure(e)
    }

    suspend fun updateEmployee(
        existing: Karyawan,
        fullName: String,
        position: String,
        department: String,
        phone: String,
        active: Boolean,
        customStartTime: String,
        customEndTime: String,
        customGraceMinutes: Long?
    ): Result<Unit> = try {
        requireUserId()
        val updates = mutableMapOf<String, Any>(
            "fullName" to fullName.trim().take(120),
            "position" to position.trim().take(80),
            "department" to department.trim().take(80),
            "active" to active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (phone.isNotBlank()) updates["phone"] = phone.trim().take(40)
        if (WibTimeUtils.isValidTimeFormat(customStartTime)) updates["customStartTime"] = customStartTime.trim()
        if (WibTimeUtils.isValidTimeFormat(customEndTime)) updates["customEndTime"] = customEndTime.trim()
        if (customGraceMinutes != null) updates["customGraceMinutes"] = customGraceMinutes.coerceIn(0L, 180L)

        db.collection("karyawan").document(existing.id).update(updates).await()
        writeAudit("UPDATE_EMPLOYEE", "karyawan", existing.id, "Pembaruan profil/jadwal karyawan", "Mengubah data ${fullName} (aktif=$active)")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "karyawan/${existing.id}")
        Result.failure(e)
    }

    suspend fun deleteEmployee(karyawan: Karyawan): Result<Unit> = try {
        requireUserId()
        db.collection("karyawan").document(karyawan.id).delete().await()
        writeAudit("DELETE_EMPLOYEE", "karyawan", karyawan.id, "Penghapusan akun karyawan", "Menghapus karyawan ${karyawan.fullName}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "karyawan/${karyawan.id}")
        Result.failure(e)
    }

    suspend fun correctAttendance(
        record: Kehadiran,
        newStatus: AttendanceStatus,
        newClockInHm: String,
        newClockOutHm: String,
        reason: String
    ): Result<Unit> = try {
        val admin = requireUser()
        require(reason.isNotBlank()) { "Alasan koreksi wajib diisi untuk log audit." }
        require(WibTimeUtils.isValidTimeFormat(newClockInHm)) { "Format jam masuk harus JJ:MM" }

        val updates = mutableMapOf<String, Any>(
            "clockInStatus" to newStatus.name,
            "clockInTime" to newClockInHm.trim(),
            "correctionReason" to reason.trim().take(400),
            "correctedBy" to (admin.email ?: admin.uid).take(160),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (WibTimeUtils.isValidTimeFormat(newClockOutHm)) {
            updates["clockOutTime"] = newClockOutHm.trim()
        }
        db.collection("kehadiran").document(record.id).update(updates).await()
        writeAudit(
            "CORRECT_ATTENDANCE",
            "kehadiran",
            record.id,
            reason.trim(),
            "Koreksi absensi ${record.employeeName} (${record.dateWib}) menjadi ${newStatus.label}"
        )
        db.collection("pemberitahuan").document(safeDocId("notif")).set(
            mapOf(
                "userId" to record.userId,
                "title" to "Koreksi Absensi oleh Admin",
                "message" to "Data tanggal ${record.dateWib} diubah menjadi ${newStatus.label}. Alasan: ${reason.take(120)}",
                "type" to "ABSENSI",
                "readStatus" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "kehadiran/${record.id}")
        Result.failure(e)
    }

    suspend fun reviewLeave(
        leave: PermintaanCuti,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> = try {
        val admin = requireUser()
        val newStatus = if (approve) LeaveStatus.DISETUJUI else LeaveStatus.DITOLAK
        val note = adminNote.trim().ifBlank { if (approve) "Disetujui" else "Ditolak" }

        db.collection("permintaan_cuti").document(leave.id).update(
            mapOf(
                "status" to newStatus.name,
                "adminNote" to note.take(400),
                "reviewedBy" to (admin.email ?: admin.uid).take(160),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        writeAudit(
            if (approve) "APPROVE_LEAVE" else "REJECT_LEAVE",
            "permintaan_cuti",
            leave.id,
            note,
            "${newStatus.label} pengajuan ${leave.type} ${leave.employeeName} (${leave.startDate})"
        )

        db.collection("pemberitahuan").document(safeDocId("notif")).set(
            mapOf(
                "userId" to leave.userId,
                "title" to "Status Pengajuan ${LeaveType.safeValueOf(leave.type).label}",
                "message" to "Pengajuan tanggal ${leave.startDate} ${newStatus.label.lowercase()}. Catatan: ${note.take(120)}",
                "type" to "IZIN",
                "readStatus" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "permintaan_cuti/${leave.id}")
        Result.failure(e)
    }

    suspend fun saveSchedule(
        name: String,
        startTime: String,
        endTime: String,
        graceMinutes: Long,
        workDays: List<Long>
    ): Result<Unit> = try {
        val admin = requireUser()
        require(WibTimeUtils.isValidTimeFormat(startTime)) { "Format jam masuk harus HH:mm" }
        require(WibTimeUtils.isValidTimeFormat(endTime)) { "Format jam pulang harus HH:mm" }
        require(workDays.isNotEmpty() && workDays.size <= 7) { "Pilih minimal 1 hari kerja." }

        val ref = db.collection("jadwal_kerja").document("default")
        val snap = ref.get().await()
        val data = mapOf(
            "name" to name.trim().ifBlank { "Jadwal Reguler HD TANI" }.take(100),
            "startTime" to startTime.trim(),
            "endTime" to endTime.trim(),
            "graceMinutes" to graceMinutes.coerceIn(0L, 180L),
            "workDays" to workDays.distinct().sorted(),
            "timezone" to WIB_TIMEZONE_ID,
            "updatedBy" to (admin.email ?: admin.uid).take(160),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (snap.exists()) {
            ref.update(data).await()
        } else {
            ref.set(data + ("createdAt" to FieldValue.serverTimestamp())).await()
        }
        writeAudit("UPDATE_SCHEDULE", "jadwal_kerja", "default", "Perubahan jadwal kerja WIB", "$startTime - $endTime WIB, toleransi ${graceMinutes}m")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "jadwal_kerja/default")
        Result.failure(e)
    }

    suspend fun addHoliday(name: String, dateWib: String, description: String): Result<Unit> = try {
        requireUserId()
        require(name.isNotBlank()) { "Nama hari libur wajib diisi." }
        require(WibTimeUtils.isValidDateFormat(dateWib)) { "Format tanggal harus YYYY-MM-DD" }

        val id = safeDocId("lib")
        val payload = mapOf(
            "name" to name.trim().take(100),
            "dateWib" to dateWib.trim(),
            "description" to description.trim().take(300).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        db.collection("liburan").document(id).set(payload).await()
        writeAudit("ADD_HOLIDAY", "liburan", id, "Penambahan hari libur", "$name ($dateWib)")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "liburan")
        Result.failure(e)
    }

    suspend fun deleteHoliday(holiday: Liburan): Result<Unit> = try {
        requireUserId()
        db.collection("liburan").document(holiday.id).delete().await()
        writeAudit("DELETE_HOLIDAY", "liburan", holiday.id, "Penghapusan hari libur", "${holiday.name} (${holiday.dateWib})")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "liburan/${holiday.id}")
        Result.failure(e)
    }

    suspend fun broadcastNotification(title: String, message: String): Result<Unit> = try {
        requireUserId()
        require(title.isNotBlank() && message.isNotBlank()) { "Judul dan pesan wajib diisi." }
        val id = safeDocId("bc")
        db.collection("pemberitahuan").document(id).set(
            mapOf(
                "userId" to "ALL",
                "title" to title.trim().take(120),
                "message" to message.trim().take(500),
                "type" to "SISTEM",
                "readStatus" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit("BROADCAST_NOTIF", "pemberitahuan", id, "Pengumuman ke seluruh karyawan", title.take(120))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "pemberitahuan")
        Result.failure(e)
    }

    fun observeAdmins(uid: String): Flow<List<AdminRecord>> = flow {
        val path = "admins"
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.email.lowercase() }
                }
                .logFirestoreErrors(path, OperationType.LIST, uid)
        )
    }

    suspend fun addAdminByEmail(rawEmail: String): Result<Unit> = try {
        val owner = requireUser()
        check(isPrimaryAdmin()) { "Hanya admin utama yang dapat menambah admin." }
        val email = rawEmail.trim().lowercase()
        require(email.length in 5..160 && email.contains("@") && email.contains(".")) {
            "Masukkan alamat email Google yang valid."
        }
        val docId = emailToAdminDocId(email)
        require(docId.length in 1..160) { "Format email tidak didukung." }

        db.collection("admins").document(docId).set(
            mapOf(
                "userId" to "",
                "email" to email,
                "grantedBy" to owner.uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit("ADD_ADMIN", "admins", docId, "Penambahan admin oleh admin utama", "Menambahkan admin: $email")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "admins")
        Result.failure(e)
    }

    suspend fun removeAdmin(record: AdminRecord): Result<Unit> = try {
        requireUserId()
        check(isPrimaryAdmin()) { "Hanya admin utama yang dapat menghapus admin." }
        require(!record.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            "Admin utama tidak dapat dihapus."
        }
        db.collection("admins").document(record.id).delete().await()
        if (record.userId.isNotBlank()) {
            try {
                db.collection("pengguna").document(record.userId).update(
                    mapOf(
                        "role" to UserRole.KARYAWAN.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
            }
        }
        writeAudit("REMOVE_ADMIN", "admins", record.id, "Penghapusan admin oleh admin utama", "Menghapus admin: ${record.email}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "admins/${record.id}")
        Result.failure(e)
    }

    suspend fun setUserRole(target: Pengguna, makeAdmin: Boolean): Result<Unit> = try {
        val admin = requireUser()
        val newRole = if (makeAdmin) UserRole.ADMIN else UserRole.KARYAWAN
        val normalizedEmail = target.email.trim().lowercase()
        val emailDocId = emailToAdminDocId(normalizedEmail)
        db.collection("pengguna").document(target.userId).update(
            mapOf(
                "role" to newRole.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (makeAdmin) {
            db.collection("admins").document(emailDocId).set(
                mapOf(
                    "userId" to target.userId,
                    "email" to normalizedEmail.take(160),
                    "grantedBy" to admin.uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (!normalizedEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            db.collection("admins").document(emailDocId).delete().await()
            try {
                db.collection("admins").document(target.userId).delete().await()
            } catch (_: Exception) {
            }
        }
        writeAudit("CHANGE_ROLE", "pengguna", target.userId, "Pengaturan hak akses pengguna", "${target.displayName} -> ${newRole.name}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "pengguna/${target.userId}")
        Result.failure(e)
    }

    suspend fun toggleUserActive(target: Pengguna, active: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("pengguna").document(target.userId).update(
            mapOf(
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit("TOGGLE_USER_ACTIVE", "pengguna", target.userId, "Aktivasi/nonaktifkan akun", "${target.displayName} active=$active")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "pengguna/${target.userId}")
        Result.failure(e)
    }
}
