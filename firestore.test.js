const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_hd_01";
const ADMIN_EMAIL = "hdtaninew99@gmail.com";
const EMP_A_UID = "emp_a_01";
const EMP_A_EMAIL = "budi@hdtani.co.id";
const EMP_B_UID = "emp_b_02";
const EMP_B_EMAIL = "siti@hdtani.co.id";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate(msAgo = 1000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users are denied everywhere", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("kehadiran").get());
  await assertFails(db.collection("karyawan").get());
  await assertFails(db.collection("jadwal_kerja").doc("default").get());
  await assertFails(db.collection("log_audit").get());
});

test("Employee cannot self-escalate to ADMIN in pengguna", async () => {
  const db = testEnv.authenticatedContext(EMP_A_UID, { email: EMP_A_EMAIL, email_verified: true }).firestore();
  await assertFails(
    db.collection("pengguna").doc(EMP_A_UID).set({
      userId: EMP_A_UID,
      email: EMP_A_EMAIL,
      displayName: "Budi",
      role: "ADMIN",
      active: true,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    db.collection("pengguna").doc(EMP_A_UID).set({
      userId: EMP_A_UID,
      email: EMP_A_EMAIL,
      displayName: "Budi",
      role: "KARYAWAN",
      active: true,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
});

test("Employee clock-in, clock-out once, no duplicate clock-in, no cross-user access", async () => {
  const empADb = testEnv.authenticatedContext(EMP_A_UID, { email: EMP_A_EMAIL, email_verified: true }).firestore();
  const empBDb = testEnv.authenticatedContext(EMP_B_UID, { email: EMP_B_EMAIL, email_verified: true }).firestore();
  const docId = `${EMP_A_UID}_2026-12-30`;
  const ts = pastDate(5000);

  // Valid clock-in
  await assertSucceeds(
    empADb.collection("kehadiran").doc(docId).set({
      userId: EMP_A_UID,
      employeeName: "Budi Santoso",
      dateWib: "2026-12-30",
      clockInTime: "06:05",
      clockInMillis: Date.now() - 5000,
      clockInStatus: "TEPAT_WAKTU",
      clockInPhotoId: "foto_in_1",
      clockInLocationId: "lok_in_1",
      clockInAddress: "Jl. Raya Pertanian No. 1",
      clockInMockFlag: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject cross-user read and unfiltered list
  await assertFails(empBDb.collection("kehadiran").doc(docId).get());
  await assertFails(empADb.collection("kehadiran").get());

  // Filtered own query succeeds
  await assertSucceeds(
    empADb.collection("kehadiran").where("userId", "==", EMP_A_UID).get()
  );

  // Valid clock-out
  await assertSucceeds(
    empADb.collection("kehadiran").doc(docId).update({
      clockOutTime: "17:02",
      clockOutMillis: Date.now() - 1000,
      clockOutPhotoId: "foto_out_1",
      clockOutLocationId: "lok_out_1",
      clockOutAddress: "Jl. Raya Pertanian No. 1",
      clockOutMockFlag: false,
      workDurationMinutes: 657,
      updatedAt: pastDate(1000),
    })
  );

  // Reject second clock-out modification by employee
  await assertFails(
    empADb.collection("kehadiran").doc(docId).update({
      clockOutTime: "18:00",
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    empADb.collection("kehadiran").doc(`${EMP_A_UID}_2026-12-31`).set({
      userId: EMP_A_UID,
      employeeName: "Budi Santoso",
      dateWib: "2026-12-31",
      clockInTime: "06:00",
      clockInMillis: Date.now(),
      clockInStatus: "TEPAT_WAKTU",
      clockInPhotoId: "f",
      clockInLocationId: "l",
      clockInAddress: "addr",
      clockInMockFlag: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Bootstrapped admin can manage schedule, leave approvals, and immutable audit logs", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const empADb = testEnv.authenticatedContext(EMP_A_UID, { email: EMP_A_EMAIL, email_verified: true }).firestore();
  const ts = pastDate(5000);

  // Spoofed unverified email rejected
  await assertFails(
    spoofAdminDb.collection("jadwal_kerja").doc("default").set({
      name: "Jadwal Reguler",
      startTime: "06:00",
      endTime: "17:00",
      graceMinutes: 15,
      workDays: [1, 2, 3, 4, 5, 6],
      timezone: "Asia/Jakarta",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Real admin creates schedule
  await assertSucceeds(
    adminDb.collection("jadwal_kerja").doc("default").set({
      name: "Jadwal Reguler",
      startTime: "06:00",
      endTime: "17:00",
      graceMinutes: 15,
      workDays: [1, 2, 3, 4, 5, 6],
      timezone: "Asia/Jakarta",
      updatedBy: ADMIN_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Employee can read schedule
  await assertSucceeds(empADb.collection("jadwal_kerja").doc("default").get());

  // Employee creates leave request
  await assertSucceeds(
    empADb.collection("permintaan_cuti").doc("cuti_1").set({
      userId: EMP_A_UID,
      employeeName: "Budi",
      type: "SAKIT",
      startDate: "2026-12-31",
      endDate: "2026-12-31",
      reason: "Demam",
      status: "MENUNGGU",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Employee cannot self-approve
  await assertFails(
    empADb.collection("permintaan_cuti").doc("cuti_1").update({
      status: "DISETUJUI",
      updatedAt: pastDate(1000),
    })
  );

  // Admin approves leave request
  await assertSucceeds(
    adminDb.collection("permintaan_cuti").doc("cuti_1").update({
      status: "DISETUJUI",
      adminNote: "Semoga lekas sembuh",
      reviewedBy: ADMIN_EMAIL,
      updatedAt: pastDate(1000),
    })
  );

  // Admin writes immutable audit log
  await assertSucceeds(
    adminDb.collection("log_audit").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      action: "APPROVE_LEAVE",
      targetCollection: "permintaan_cuti",
      targetId: "cuti_1",
      reason: "Disetujui pemilik",
      summary: "Menyetujui sakit Budi",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(adminDb.collection("log_audit").doc("log_1").delete());
  await assertFails(empADb.collection("log_audit").get());
});

test("Only primary admin can manage email-based admins; listed email gets admin access", async () => {
  const ownerDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const subAdminEmail = "manajer@hdtani.co.id";
  const subAdminDocId = "manajer__at__hdtani__dot__co__dot__id";
  const subAdminDb = testEnv.authenticatedContext("sub_admin_uid", { email: subAdminEmail, email_verified: true }).firestore();
  const empDb = testEnv.authenticatedContext(EMP_A_UID, { email: EMP_A_EMAIL, email_verified: true }).firestore();
  const ts = pastDate(2000);

  // Regular employee cannot list or create admins
  await assertFails(empDb.collection("admins").get());
  await assertFails(
    empDb.collection("admins").doc("emp_a_01__at__hdtani__dot__co__dot__id").set({
      userId: "",
      email: EMP_A_EMAIL,
      grantedBy: EMP_A_UID,
      createdAt: ts,
    })
  );

  // Primary admin adds admin by email
  await assertSucceeds(
    ownerDb.collection("admins").doc(subAdminDocId).set({
      userId: "",
      email: subAdminEmail,
      grantedBy: ADMIN_UID,
      createdAt: ts,
    })
  );

  // Added user can check their own email doc on login, and gets admin access to jadwal_kerja
  await assertSucceeds(subAdminDb.collection("admins").doc(subAdminDocId).get());
  await assertSucceeds(
    subAdminDb.collection("jadwal_kerja").doc("default").set({
      name: "Jadwal Sub Admin",
      startTime: "06:30",
      endTime: "16:30",
      graceMinutes: 15,
      workDays: [1, 2, 3, 4, 5],
      timezone: "Asia/Jakarta",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Sub-admin cannot list, add, or delete admins (only primary admin can)
  await assertFails(subAdminDb.collection("admins").get());
  await assertFails(subAdminDb.collection("admins").doc(subAdminDocId).delete());

  // Primary admin deletes sub-admin
  await assertSucceeds(ownerDb.collection("admins").doc(subAdminDocId).delete());
});
