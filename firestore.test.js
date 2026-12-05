const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_hr_101";
const BOB_UID = "bob_hr_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// --- 1. WORKSPACE PROFILE ---
test("WorkspaceProfile: owner create/update succeeds; unauth & cross-user fail", async () => {
  const now = pastDate(5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validProfile = {
    userId: ALICE_UID,
    displayName: "Alice Vance",
    email: "alice@peopledesk.io",
    organizationName: "Northstar Labs",
    jobTitle: "VP of People",
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).set(validProfile));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get()); // list forbidden on /users

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      organizationName: "Northstar Global",
      updatedAt: pastDate(1000),
    })
  );

  // Shadow update & immutable createdAt blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

// --- 2. EMPLOYEES ---
test("Employees: owner CRUD & list succeed; invalid payloads, shadow keys & cross-user fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validEmployee = {
    userId: ALICE_UID,
    employeeCode: "EMP-101",
    fullName: "Elena Rostova",
    email: "elena@northstar.io",
    phone: "+1 415-555-0192",
    department: "ENGINEERING",
    roleTitle: "Staff Android Engineer",
    workLocation: "San Francisco HQ",
    employmentStatus: "ACTIVE",
    monthlySalaryCents: 1450000,
    joinDate: "2025-03-10",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("employees").doc("emp_1").set(validEmployee)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("employees").doc("emp_1").set(validEmployee)
  );

  // @DocumentId `id` key in body MUST fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("employees")
      .doc("emp_extra")
      .set({ ...validEmployee, id: "emp_extra" })
  );

  // Future timestamp tampered MUST fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("employees")
      .doc("emp_future")
      .set({ ...validEmployee, createdAt: new Date(Date.now() + 60000) })
  );

  // Valid create & list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("employees").doc("emp_1").set(validEmployee)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("employees").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("employees").get()
  );

  // Quick status update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("employees").doc("emp_1").update({
      employmentStatus: "ON_LEAVE",
      updatedAt: pastDate(1000),
    })
  );

  // Invalid department enum blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("employees").doc("emp_1").update({
      department: "UNKNOWN_DEPT",
      updatedAt: pastDate(1000),
    })
  );

  // Delete allowed for owner, denied for non-owner
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("employees").doc("emp_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("employees").doc("emp_1").delete()
  );
});

// --- 3. ATTENDANCE (CLOCK-IN / CLOCK-OUT & TERMINAL LOCK) ---
test("Attendance: clock-in without clockOutMillis, clock-out succeeds, completed shift locked", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const clockInMs = Date.now() - 3600000;
  const clockInPayload = {
    userId: ALICE_UID,
    employeeName: "Alice Vance",
    dateKey: "2026-11-22",
    clockInMillis: clockInMs,
    durationMinutes: 0,
    workMode: "OFFICE",
    status: "CLOCKED_IN",
    note: "",
    createdAt: created,
    updatedAt: created,
  };

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("att_1");
  await assertSucceeds(ref.set(clockInPayload));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("attendance").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("attendance").get());

  // Clock out succeeds
  await assertSucceeds(
    ref.update({
      clockOutMillis: clockInMs + 3600000,
      durationMinutes: 60,
      status: "COMPLETED",
      note: "Wrapped sprint review",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal lock: updating COMPLETED shift fails
  await assertFails(
    ref.update({
      durationMinutes: 480,
      note: "Tampered hours",
      updatedAt: pastDate(500),
    })
  );
});

// --- 4. LEAVE REQUESTS (APPROVAL WORKFLOW & TERMINAL LOCK) ---
test("LeaveRequests: must start PENDING, approve/reject allowed once, terminal state locked", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const validLeave = {
    userId: ALICE_UID,
    employeeId: "emp_1",
    employeeName: "Elena Rostova",
    leaveType: "ANNUAL",
    startDate: "2026-12-01",
    endDate: "2026-12-05",
    daysCount: 5,
    reason: "Family vacation",
    status: "PENDING",
    reviewerNote: "",
    createdAt: created,
    updatedAt: created,
  };

  // State shortcutting: creating directly as APPROVED fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaveRequests")
      .doc("lr_shortcut")
      .set({ ...validLeave, status: "APPROVED" })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("leaveRequests").doc("lr_1");
  await assertSucceeds(ref.set(validLeave));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("leaveRequests").get());

  // Review action: approve
  await assertSucceeds(
    ref.update({
      status: "APPROVED",
      reviewerNote: "Enjoy your time off!",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal lock: changing APPROVED back to REJECTED fails
  await assertFails(
    ref.update({
      status: "REJECTED",
      reviewerNote: "Changed mind",
      updatedAt: pastDate(500),
    })
  );
});

// --- 5. PAYROLL (NET PAY INTEGRITY, WORKFLOW & TERMINAL LOCK) ---
test("Payroll: enforces netPayCents math, DRAFT edits, status progression, and locks PAID", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const validPayroll = {
    userId: ALICE_UID,
    employeeId: "emp_1",
    employeeName: "Elena Rostova",
    department: "ENGINEERING",
    payPeriod: "2026-11",
    baseSalaryCents: 1000000,
    bonusCents: 100000,
    deductionsCents: 250000,
    netPayCents: 850000,
    status: "DRAFT",
    notes: "November cycle",
    createdAt: created,
    updatedAt: created,
  };

  // Mismatched netPayCents math fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payroll")
      .doc("pay_badmath")
      .set({ ...validPayroll, netPayCents: 999999 })
  );

  // Creating directly as PAID fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payroll")
      .doc("pay_paid")
      .set({ ...validPayroll, status: "PAID" })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("payroll").doc("pay_1");
  await assertSucceeds(ref.set(validPayroll));

  // Edit bonus while DRAFT succeeds
  await assertSucceeds(
    ref.update({
      baseSalaryCents: 1000000,
      bonusCents: 150000,
      deductionsCents: 250000,
      netPayCents: 900000,
      notes: "Added spot bonus",
      updatedAt: pastDate(2000),
    })
  );

  // Advance DRAFT -> PROCESSING -> PAID
  await assertSucceeds(
    ref.update({ status: "PROCESSING", updatedAt: pastDate(1500) })
  );
  await assertSucceeds(
    ref.update({ status: "PAID", updatedAt: pastDate(1000) })
  );

  // Once PAID, updates & deletes are locked
  await assertFails(
    ref.update({ status: "DRAFT", updatedAt: pastDate(500) })
  );
  await assertFails(ref.delete());
});

// --- 6. ANNOUNCEMENTS ---
test("Announcements: owner CRUD succeeds; cross-user and oversized body fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validAnnouncement = {
    userId: ALICE_UID,
    title: "Q4 Performance Reviews Open",
    body: "Please submit self-evaluations by Friday 5 PM.",
    priority: "IMPORTANT",
    authorName: "Alice Vance",
    createdAt: created,
    updatedAt: created,
  };

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("announcements").doc("ann_1");
  await assertSucceeds(ref.set(validAnnouncement));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("announcements").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("announcements").get());

  // Oversized body (> 600 chars) rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("announcements")
      .doc("ann_big")
      .set({ ...validAnnouncement, body: "x".repeat(601) })
  );

  await assertSucceeds(ref.delete());
});

// --- 7. EMPLOYEE CHECK-INS (CHECK-IN / CHECK-OUT & TERMINAL LOCK) ---
test("CheckIns: owner check-in/out succeeds; unauth, cross-user, future timestamps, immutable edits & terminal updates fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validCheckIn = {
    userId: ALICE_UID,
    employeeId: "emp_1",
    employeeName: "Elena Rostova",
    designation: "Staff Android Engineer",
    department: "ENGINEERING",
    dateKey: "2026-11-30",
    workMode: "OFFICE",
    status: "CHECKED_IN",
    checkInTimestamp: created,
    note: "Morning standup",
    createdAt: created,
    updatedAt: created,
  };

  // Unauthenticated & cross-user blocked
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("checkIns").doc("ci_unauth").set(validCheckIn)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("checkIns").doc("ci_bob").set(validCheckIn)
  );

  // @DocumentId `id` key in body rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkIns")
      .doc("ci_id")
      .set({ ...validCheckIn, id: "ci_id" })
  );

  // Future checkInTimestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkIns")
      .doc("ci_future")
      .set({ ...validCheckIn, checkInTimestamp: new Date(Date.now() + 60000) })
  );

  // State shortcutting: creating directly as CHECKED_OUT rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkIns")
      .doc("ci_shortcut")
      .set({ ...validCheckIn, status: "CHECKED_OUT" })
  );

  // Providing checkOutTimestamp on initial check-in rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkIns")
      .doc("ci_with_out")
      .set({ ...validCheckIn, checkOutTimestamp: pastDate(5000) })
  );

  // Valid check-in create & list
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("checkIns").doc("ci_1");
  await assertSucceeds(ref.set(validCheckIn));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("checkIns").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("checkIns").get());

  // Mutating immutable checkInTimestamp or employeeId rejected
  await assertFails(
    ref.update({
      status: "CHECKED_OUT",
      checkInTimestamp: pastDate(2000),
      checkOutTimestamp: pastDate(1000),
      note: "Tampered in-time",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    ref.update({
      status: "CHECKED_OUT",
      employeeId: "emp_other",
      checkOutTimestamp: pastDate(1000),
      note: "Tampered emp",
      updatedAt: pastDate(1000),
    })
  );

  // Check-out timestamp earlier than checkInTimestamp rejected
  await assertFails(
    ref.update({
      status: "CHECKED_OUT",
      checkOutTimestamp: pastDate(20000),
      note: "Invalid out time",
      updatedAt: pastDate(1000),
    })
  );

  // Valid check-out update
  await assertSucceeds(
    ref.update({
      status: "CHECKED_OUT",
      checkOutTimestamp: pastDate(2000),
      note: "Wrapped sprint demo",
      updatedAt: pastDate(2000),
    })
  );

  // Terminal lock: updating CHECKED_OUT record fails
  await assertFails(
    ref.update({
      status: "CHECKED_IN",
      note: "Re-opened",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    ref.update({
      note: "Post-checkout edit",
      updatedAt: pastDate(1000),
    })
  );

  // Delete denied for cross-user, allowed for owner
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("checkIns").doc("ci_1").delete()
  );
  await assertSucceeds(ref.delete());
});

// --- 8. LEADS (CRM PIPELINE, OWNERSHIP & WON LOCK) ---
test("Leads: owner CRUD & stage transitions succeed; unauth, cross-user, invalid enums, shadow keys & editing WON fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validLead = {
    userId: ALICE_UID,
    fullName: "Marcus Sterling",
    companyName: "Apex Cloud Systems",
    email: "marcus@apexcloud.io",
    phone: "+1 415-555-0148",
    source: "LINKEDIN",
    status: "NEW",
    priority: "HOT",
    estimatedValueCents: 4500000,
    assignedEmployeeId: "emp_1",
    assignedEmployeeName: "Elena Rostova",
    nextFollowUpDate: "2026-12-05",
    notes: "Requested enterprise HRIS demo for 250 seats.",
    createdAt: created,
    updatedAt: created,
  };

  // Unauth & cross-user writes rejected
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("leads").doc("lead_unauth").set(validLead)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("leads").doc("lead_bob").set(validLead)
  );

  // @DocumentId `id` key rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leads")
      .doc("lead_id")
      .set({ ...validLead, id: "lead_id" })
  );

  // Creating directly as WON rejected (pipeline shortcutting)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leads")
      .doc("lead_won")
      .set({ ...validLead, status: "WON" })
  );

  // Negative deal value rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leads")
      .doc("lead_neg")
      .set({ ...validLead, estimatedValueCents: -100 })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leads")
      .doc("lead_future")
      .set({ ...validLead, createdAt: new Date(Date.now() + 60000) })
  );

  // Valid create & owner list (cross-user list blocked)
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("leads").doc("lead_1");
  await assertSucceeds(ref.set(validLead));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("leads").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("leads").get());

  // Quick stage progression succeeds
  await assertSucceeds(
    ref.update({ status: "QUALIFIED", updatedAt: pastDate(5000) })
  );

  // Full lead edit succeeds while open
  await assertSucceeds(
    ref.update({
      fullName: "Marcus Sterling",
      companyName: "Apex Cloud Systems",
      email: "marcus@apexcloud.io",
      phone: "+1 415-555-0148",
      source: "REFERRAL",
      status: "PROPOSAL",
      priority: "HOT",
      estimatedValueCents: 5200000,
      assignedEmployeeId: "emp_1",
      assignedEmployeeName: "Elena Rostova",
      nextFollowUpDate: "2026-12-08",
      notes: "Sent revised annual proposal.",
      updatedAt: pastDate(3000),
    })
  );

  // Invalid priority enum blocked
  await assertFails(
    ref.update({ priority: "SUPER_HOT", updatedAt: pastDate(2500) })
  );

  // Immutable createdAt mutation blocked
  await assertFails(
    ref.update({ createdAt: pastDate(2000), updatedAt: pastDate(2000) })
  );

  // Close deal as WON succeeds
  await assertSucceeds(
    ref.update({ status: "WON", updatedAt: pastDate(1500) })
  );

  // Terminal lock: editing WON deal fails
  await assertFails(
    ref.update({ estimatedValueCents: 9999999, updatedAt: pastDate(1000) })
  );
  await assertFails(
    ref.update({ status: "LOST", updatedAt: pastDate(1000) })
  );

  // Cross-user delete blocked; owner delete allowed
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("leads").doc("lead_1").delete()
  );
  await assertSucceeds(ref.delete());
});

// --- 9. INVENTORY MANAGEMENT ---
test("Inventory: owner CRUD & stock adjustment succeed; negative stock, cross-user & shadow keys fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validItem = {
    userId: ALICE_UID,
    sku: "SKU-1001",
    name: "Standing Desk Pro",
    category: "EQUIPMENT",
    unitPriceCents: 65000,
    quantityOnHand: 25,
    reorderLevel: 5,
    unitLabel: "pcs",
    status: "IN_STOCK",
    notes: "Warehouse A",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("inventory").doc("inv_1").set(validItem)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("inv_neg").set({
      ...validItem,
      quantityOnHand: -1,
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("inv_1");
  await assertSucceeds(ref.set(validItem));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory").get());

  // Quick stock adjustment succeeds
  await assertSucceeds(
    ref.update({ quantityOnHand: 3, status: "LOW_STOCK", updatedAt: pastDate(2000) })
  );

  // Invalid category blocked
  await assertFails(
    ref.update({ category: "MAGIC", updatedAt: pastDate(1000) })
  );

  await assertSucceeds(ref.delete());
});

// --- 10. QUOTATION MANAGEMENT ---
test("Quotations: enforces total math, status transitions, and locks CONVERTED quotes", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validQuote = {
    userId: ALICE_UID,
    quoteNumber: "QT-2026-101",
    customerName: "Marcus Sterling",
    companyName: "Apex Cloud",
    itemSummary: "10x Standing Desk Pro",
    subtotalCents: 650000,
    taxCents: 65000,
    discountCents: 15000,
    totalCents: 700000,
    validUntil: "2026-12-31",
    status: "DRAFT",
    notes: "Net 30 terms",
    createdAt: created,
    updatedAt: created,
  };

  // Bad math rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quotations").doc("qt_bad").set({
      ...validQuote,
      totalCents: 999999,
    })
  );
  // Creating directly as CONVERTED rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quotations").doc("qt_conv").set({
      ...validQuote,
      status: "CONVERTED",
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("quotations").doc("qt_1");
  await assertSucceeds(ref.set(validQuote));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("quotations").get());

  await assertSucceeds(ref.update({ status: "SENT", updatedAt: pastDate(3000) }));
  await assertSucceeds(ref.update({ status: "ACCEPTED", updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.update({ status: "CONVERTED", updatedAt: pastDate(1000) }));

  // Once CONVERTED, update & delete locked
  await assertFails(ref.update({ status: "DRAFT", updatedAt: pastDate(500) }));
  await assertFails(ref.delete());
});

// --- 11. ORDER MANAGEMENT ---
test("Orders: owner workflow, invoiced flag, and CANCELLED lock enforced", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validOrder = {
    userId: ALICE_UID,
    orderNumber: "ORD-2026-101",
    quotationId: "qt_1",
    customerName: "Marcus Sterling",
    companyName: "Apex Cloud",
    itemSummary: "10x Standing Desk Pro",
    itemCount: 10,
    totalCents: 700000,
    orderDate: "2026-12-01",
    status: "PENDING",
    invoiced: false,
    notes: "Deliver to HQ",
    createdAt: created,
    updatedAt: created,
  };

  // Creating pre-invoiced or FULFILLED rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_bad1").set({
      ...validOrder,
      invoiced: true,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_bad2").set({
      ...validOrder,
      status: "FULFILLED",
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1");
  await assertSucceeds(ref.set(validOrder));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("orders").get());

  await assertSucceeds(ref.update({ status: "CONFIRMED", updatedAt: pastDate(3000) }));
  await assertSucceeds(ref.update({ status: "FULFILLED", updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.update({ invoiced: true, updatedAt: pastDate(1000) }));

  // Deleting an invoiced order is blocked
  await assertFails(ref.delete());

  // Uninvoiced order can be cancelled and locked
  const ref2 = aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_2");
  await assertSucceeds(ref2.set({ ...validOrder, orderNumber: "ORD-2026-102" }));
  await assertSucceeds(ref2.update({ status: "CANCELLED", updatedAt: pastDate(1000) }));
  await assertFails(ref2.update({ status: "CONFIRMED", updatedAt: pastDate(500) }));
  await assertSucceeds(ref2.delete());
});

// --- 12. INVOICING ---
test("Invoices: enforces subtotal+tax=total math, payment transitions, and locks PAID invoices", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validInvoice = {
    userId: ALICE_UID,
    invoiceNumber: "INV-2026-101",
    orderId: "ord_1",
    customerName: "Marcus Sterling",
    companyName: "Apex Cloud",
    itemSummary: "10x Standing Desk Pro",
    subtotalCents: 636364,
    taxCents: 63636,
    totalCents: 700000,
    issueDate: "2026-12-01",
    dueDate: "2026-12-31",
    status: "DRAFT",
    notes: "Wire transfer preferred",
    createdAt: created,
    updatedAt: created,
  };

  // Bad math & creating directly as PAID rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_bad").set({
      ...validInvoice,
      totalCents: 500000,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_paid").set({
      ...validInvoice,
      status: "PAID",
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1");
  await assertSucceeds(ref.set(validInvoice));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").get());

  await assertSucceeds(ref.update({ status: "SENT", updatedAt: pastDate(3000) }));
  await assertSucceeds(ref.update({ status: "OVERDUE", updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.update({ status: "PAID", updatedAt: pastDate(1000) }));

  // Terminal lock: PAID invoices cannot be edited or deleted
  await assertFails(ref.update({ status: "SENT", updatedAt: pastDate(500) }));
  await assertFails(ref.delete());
});

// --- 13. BARCODES MANAGEMENT ---
test("Barcodes: owner CRUD & archive toggle succeed; invalid format, shadow keys & cross-user fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validBarcode = {
    userId: ALICE_UID,
    codeValue: "SKU-1001-A",
    format: "CODE_128",
    label: "Standing Desk Pro Label",
    linkedInventoryId: "inv_1",
    linkedSku: "SKU-1001",
    category: "PRODUCT",
    batchOrBin: "Aisle 2 • Bin C4",
    status: "ACTIVE",
    notes: "Main warehouse label",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("barcodes").doc("bc_unauth").set(validBarcode)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("barcodes").doc("bc_bob").set(validBarcode)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("barcodes").doc("bc_badfmt").set({
      ...validBarcode,
      format: "INVALID_FMT",
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("barcodes").doc("bc_1");
  await assertSucceeds(ref.set(validBarcode));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("barcodes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("barcodes").get());

  await assertSucceeds(ref.update({ status: "ARCHIVED", updatedAt: pastDate(2000) }));
  await assertFails(ref.update({ isPrimary: true, updatedAt: pastDate(1000) }));
  await assertSucceeds(ref.delete());
});

// --- 14. SCAN MANAGEMENT (SCAN LOGS) ---
test("ScanLogs: owner log create & note update succeed; tampering codeValue/scannedAt & cross-user fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validScan = {
    userId: ALICE_UID,
    codeValue: "SKU-1001-A",
    format: "CODE_128",
    matchedBarcodeId: "bc_1",
    matchedInventoryId: "inv_1",
    matchedLabel: "Standing Desk Pro",
    actionType: "STOCK_IN",
    quantityDelta: 5,
    operatorName: "Alice Vance",
    notes: "Received pallet #4",
    scannedAt: created,
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scanLogs").doc("sc_bob").set(validScan)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scanLogs").doc("sc_future").set({
      ...validScan,
      scannedAt: new Date(Date.now() + 60000),
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("scanLogs").doc("sc_1");
  await assertSucceeds(ref.set(validScan));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("scanLogs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scanLogs").get());

  // Updating note succeeds
  await assertSucceeds(ref.update({ notes: "Verified count", updatedAt: pastDate(2000) }));
  // Tampering scanned codeValue fails
  await assertFails(ref.update({ codeValue: "TAMPERED", updatedAt: pastDate(1000) }));
  await assertSucceeds(ref.delete());
});

// --- 15. CRM CUSTOMERS ---
test("CrmCustomers: owner CRUD & status updates succeed; invalid tier & cross-user fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validCustomer = {
    userId: ALICE_UID,
    accountName: "Apex Cloud Systems",
    contactName: "Marcus Sterling",
    email: "marcus@apexcloud.io",
    phone: "+1 415-555-0148",
    industry: "TECHNOLOGY",
    tier: "ENTERPRISE",
    status: "ACTIVE",
    lifetimeValueCents: 12000000,
    ownerName: "Elena Rostova",
    notes: "Strategic Q4 enterprise account",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("crmCustomers").doc("cust_bob").set(validCustomer)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("crmCustomers").doc("cust_bad").set({
      ...validCustomer,
      tier: "VIP_PLATINUM",
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("crmCustomers").doc("cust_1");
  await assertSucceeds(ref.set(validCustomer));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("crmCustomers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("crmCustomers").get());

  await assertSucceeds(ref.update({ status: "AT_RISK", updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.delete());
});

// --- 16. CRM DEALS ---
test("CrmDeals: stage progression succeeds; shortcutting to CLOSED_WON & editing/deleting CLOSED_WON fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validDeal = {
    userId: ALICE_UID,
    title: "Apex Cloud Annual Expansion",
    customerId: "cust_1",
    customerName: "Apex Cloud Systems",
    stage: "PROPOSAL",
    valueCents: 7500000,
    probabilityPercent: 60,
    expectedCloseDate: "2026-12-20",
    ownerName: "Elena Rostova",
    notes: "Security review completed",
    createdAt: created,
    updatedAt: created,
  };

  // Creating directly as CLOSED_WON rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("crmDeals").doc("deal_shortcut").set({
      ...validDeal,
      stage: "CLOSED_WON",
    })
  );
  // Probability > 100 rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("crmDeals").doc("deal_prob").set({
      ...validDeal,
      probabilityPercent: 120,
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("crmDeals").doc("deal_1");
  await assertSucceeds(ref.set(validDeal));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("crmDeals").get());

  await assertSucceeds(ref.update({ stage: "NEGOTIATION", probabilityPercent: 80, updatedAt: pastDate(3000) }));
  await assertSucceeds(ref.update({ stage: "CLOSED_WON", probabilityPercent: 100, updatedAt: pastDate(2000) }));

  // Terminal lock on CLOSED_WON
  await assertFails(ref.update({ valueCents: 9999999, updatedAt: pastDate(1000) }));
  await assertFails(ref.delete());
});

// --- 17. CRM ACTIVITIES ---
test("CrmActivities: owner CRUD & completion toggle succeed; cross-user & invalid type fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validActivity = {
    userId: ALICE_UID,
    activityType: "DEMO",
    subject: "Live inventory scanner walkthrough",
    relatedEntityName: "Apex Cloud Systems",
    dueDate: "2026-12-03",
    status: "SCHEDULED",
    ownerName: "Elena Rostova",
    notes: "Show barcode stock-in workflow",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("crmActivities").doc("act_bob").set(validActivity)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("crmActivities").doc("act_bad").set({
      ...validActivity,
      activityType: "SMOKE_SIGNAL",
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("crmActivities").doc("act_1");
  await assertSucceeds(ref.set(validActivity));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("crmActivities").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("crmActivities").get());

  await assertSucceeds(ref.update({ status: "COMPLETED", updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.delete());
});

// --- 18. STOCK GROUPS MASTER ---
test("StockGroups: owner CRUD succeeds; cross-user, invalid GST, and shadow keys fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validGroup = {
    userId: ALICE_UID,
    name: "Electronics & Hardware",
    parentGroup: "Primary",
    hsnPrefix: "8471",
    defaultGstPercent: 18,
    notes: "Laptops, servers, and peripherals",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("stockGroups").doc("grp_bob").set(validGroup)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("stockGroups").doc("grp_gst").set({
      ...validGroup,
      defaultGstPercent: 99,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("stockGroups").doc("grp_shadow").set({
      ...validGroup,
      extraField: true,
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("stockGroups").doc("grp_1");
  await assertSucceeds(ref.set(validGroup));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("stockGroups").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("stockGroups").get());
  await assertSucceeds(ref.update({ defaultGstPercent: 28, updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.delete());
});

// --- 19. STOCK UNITS MASTER ---
test("StockUnits: owner CRUD succeeds; cross-user and invalid decimals fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validUnit = {
    userId: ALICE_UID,
    symbol: "PCS",
    formalName: "Pieces",
    uqcCode: "PCS-PIECES",
    decimalPlaces: 0,
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("stockUnits").doc("unit_bob").set(validUnit)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("stockUnits").doc("unit_dec").set({
      ...validUnit,
      decimalPlaces: 6,
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("stockUnits").doc("unit_1");
  await assertSucceeds(ref.set(validUnit));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("stockUnits").get());
  await assertSucceeds(ref.update({ formalName: "Units / Pieces", decimalPlaces: 2, updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.delete());
});

// --- 20. GODOWNS MASTER ---
test("Godowns: owner CRUD succeeds; cross-user and negative capacity fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validGodown = {
    userId: ALICE_UID,
    code: "GDW-BLR-01",
    name: "Bengaluru Central Hub",
    location: "Peenya Industrial Area, Bengaluru",
    managerName: "Rohan Mehta",
    capacityUnits: 25000,
    notes: "Primary dispatch warehouse",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("godowns").doc("gdw_bob").set(validGodown)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("godowns").doc("gdw_neg").set({
      ...validGodown,
      capacityUnits: -10,
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("godowns").doc("gdw_1");
  await assertSucceeds(ref.set(validGodown));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("godowns").get());
  await assertSucceeds(ref.update({ capacityUnits: 30000, updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.delete());
});

// --- 21. LEDGER ACCOUNTS MASTER ---
test("Ledgers: owner CRUD and balance updates succeed; invalid group, side, and cross-user fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validLedger = {
    userId: ALICE_UID,
    name: "HDFC Bank Current A/c",
    groupType: "BANK_ACCOUNT",
    gstin: "29ABCDE1234F1Z5",
    openingBalanceCents: 25000000,
    balanceType: "DR",
    currentBalanceCents: 25000000,
    currentBalanceType: "DR",
    contactPhone: "+91 98450 11223",
    notes: "Primary operating account",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ledgers").doc("ldg_bob").set(validLedger)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledgers").doc("ldg_bad_grp").set({
      ...validLedger,
      groupType: "CRYPTO_WALLET",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledgers").doc("ldg_bad_side").set({
      ...validLedger,
      balanceType: "BOTH",
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("ledgers").doc("ldg_1");
  await assertSucceeds(ref.set(validLedger));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ledgers").get());

  // Atomic balance update path (used when posting vouchers)
  await assertSucceeds(
    ref.update({
      currentBalanceCents: 30000000,
      currentBalanceType: "DR",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(ref.delete());
});

// --- 22. ACCOUNTING VOUCHERS / DAY BOOK ---
test("Vouchers: owner CRUD succeeds; zero amount, invalid type, and cross-user fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validVoucher = {
    userId: ALICE_UID,
    voucherNumber: "VCH-2026-001",
    voucherType: "RECEIPT",
    voucherDate: "2026-12-02",
    ledgerId: "ldg_1",
    ledgerName: "HDFC Bank Current A/c",
    entrySide: "DR",
    amountCents: 5000000,
    referenceNo: "NEFT-88291",
    narration: "Invoice payment received from client",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vouchers").doc("vch_bob").set(validVoucher)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vouchers").doc("vch_zero").set({
      ...validVoucher,
      amountCents: 0,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vouchers").doc("vch_bad_type").set({
      ...validVoucher,
      voucherType: "IOU",
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("vouchers").doc("vch_1");
  await assertSucceeds(ref.set(validVoucher));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("vouchers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vouchers").get());
  await assertSucceeds(ref.update({ narration: "NEFT settled & verified", updatedAt: pastDate(2000) }));
  await assertSucceeds(ref.delete());
});

// --- 23. LEARNED UPI & BANK PAYMENT MAPPING RULES ---
test("PaymentMappingRules: owner CRUD & learning reinforcement succeed; invalid mode, zero count, and cross-user fail", async () => {
  const created = pastDate(10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validRule = {
    userId: ALICE_UID,
    patternKey: "sharmatraders@okicici",
    displayPattern: "sharmatraders@okicici",
    paymentMode: "UPI",
    direction: "CREDIT",
    targetLedgerName: "Sharma Traders",
    targetLedgerGroup: "SUNDRY_DEBTORS",
    preferredVoucherType: "RECEIPT",
    matchCount: 1,
    lastNarrationSample: "UPI/CR/431228990112/SHARMA TRADERS",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("paymentMappingRules").doc("rule_unauth").set(validRule)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("paymentMappingRules").doc("rule_bob").set(validRule)
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("paymentMappingRules").doc("rule_bad_mode").set({
      ...validRule,
      paymentMode: "CRYPTO",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("paymentMappingRules").doc("rule_bad_dir").set({
      ...validRule,
      direction: "SIDEWAYS",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("paymentMappingRules").doc("rule_zero_count").set({
      ...validRule,
      matchCount: 0,
    })
  );

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("paymentMappingRules").doc("rule_1");
  await assertSucceeds(ref.set(validRule));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("paymentMappingRules").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("paymentMappingRules").get());

  await assertSucceeds(
    ref.update({
      targetLedgerName: "Sharma Traders Pvt Ltd",
      matchCount: 2,
      lastNarrationSample: "UPI/CR/431299001122/SHARMA TRADERS",
      updatedAt: pastDate(2000),
    })
  );

  await assertFails(
    ref.update({
      patternKey: "other@upi",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    ref.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(ref.delete());
});

// 24. Business Settings
test("BusinessSettings: owner CRUD, field validation, and cross-tenant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("businessSettings").doc("default");
  const validSettings = {
    userId: ALICE_UID,
    companyLegalName: "PeopleDesk Enterprise Pvt Ltd",
    tradeName: "PeopleDesk ERP",
    gstin: "27AABCP1234K1Z5",
    stateCode: "27",
    stateName: "Maharashtra",
    address: "101 Tech Park, Mumbai 400001",
    phone: "+91 9820011223",
    email: "accounts@peopledesk.in",
    bankName: "HDFC Bank",
    bankAccountNo: "50200012345678",
    bankIfsc: "HDFC0000240",
    upiId: "peopledesk@hdfcbank",
    financialYear: "FY 2026-27",
    invoicePrefix: "INV-",
    purchasePrefix: "PUR-",
    creditNotePrefix: "CN-",
    debitNotePrefix: "DN-",
    defaultGstPercent: 18,
    termsAndConditions: "Payment due within 15 days.",
    autoPostToLedger: true,
    autoAdjustStock: true,
    createdAt: pastDate(5000),
    updatedAt: pastDate(4000),
  };

  await assertSucceeds(ref.set(validSettings));
  await assertSucceeds(ref.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("businessSettings").doc("default").get());

  await assertSucceeds(
    ref.update({
      tradeName: "PeopleDesk Business Suite",
      defaultGstPercent: 12,
      updatedAt: pastDate(2000),
    })
  );

  // Reject invalid GST percent (> 50)
  await assertFails(
    ref.update({
      defaultGstPercent: 80,
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    ref.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(ref.delete());
});

// 25. Purchase Bills & ITC
test("PurchaseBills: owner CRUD, GST math validation, partial payment, and overpayment denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("purchaseBills").doc("bill_1");
  const validBill = {
    userId: ALICE_UID,
    billNumber: "PUR-2026-001",
    vendorName: "Bharat Electronics Supplies",
    vendorGstin: "27AABCB9988L1Z2",
    billDate: "2026-04-10",
    dueDate: "2026-04-25",
    itemSummary: "Barcode Scanners x10",
    hsnCode: "847160",
    taxableCents: 100000,
    cgstCents: 9000,
    sgstCents: 9000,
    igstCents: 0,
    totalCents: 118000,
    paidAmountCents: 0,
    status: "UNPAID",
    category: "INVENTORY_PURCHASE",
    itcEligible: true,
    postedToLedger: true,
    notes: "Received at Mumbai warehouse",
    createdAt: pastDate(5000),
    updatedAt: pastDate(4000),
  };

  // Reject mismatched totalCents
  await assertFails(ref.set({ ...validBill, totalCents: 120000 }));

  await assertSucceeds(ref.set(validBill));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("purchaseBills").get());

  // Partial payment succeeds
  await assertSucceeds(
    ref.update({
      paidAmountCents: 50000,
      status: "PARTIAL",
      updatedAt: pastDate(2000),
    })
  );

  // Overpayment (> totalCents) rejected
  await assertFails(
    ref.update({
      paidAmountCents: 200000,
      status: "PAID",
      updatedAt: pastDate(1000),
    })
  );

  // Full payment succeeds
  await assertSucceeds(
    ref.update({
      paidAmountCents: 118000,
      status: "PAID",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(ref.delete());
});

// 26. Credit & Debit Notes
test("CreditDebitNotes: owner CRUD, total math validation, and status update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("creditDebitNotes").doc("cn_1");
  const validNote = {
    userId: ALICE_UID,
    noteNumber: "CN-2026-001",
    noteType: "CREDIT_NOTE",
    partyName: "Sharma Traders",
    partyGstin: "27AAACS1122M1Z4",
    originalDocNumber: "INV-2026-010",
    noteDate: "2026-04-12",
    reason: "Damaged units returned",
    taxableCents: 10000,
    taxCents: 1800,
    totalCents: 11800,
    status: "ISSUED",
    notes: "Credit adjusted against next invoice",
    createdAt: pastDate(5000),
    updatedAt: pastDate(4000),
  };

  await assertFails(ref.set({ ...validNote, totalCents: 9999 }));
  await assertSucceeds(ref.set(validNote));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("creditDebitNotes").get());

  await assertSucceeds(
    ref.update({
      status: "ADJUSTED",
      notes: "Adjusted in April statement",
      updatedAt: pastDate(2000),
    })
  );

  await assertSucceeds(ref.delete());
});

// 27. Enhanced Invoices (GST Split + Partial Payment) & Double-Entry Vouchers
test("Enhanced Invoices (GST split & PARTIAL payment) and Double-Entry Vouchers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const invRef = aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_gst_1");
  const gstInvoice = {
    userId: ALICE_UID,
    invoiceNumber: "INV-2026-501",
    orderId: "",
    customerName: "Ananya Verma",
    companyName: "Verma Logistics",
    itemSummary: "ERP License x5",
    subtotalCents: 200000,
    taxCents: 36000,
    totalCents: 236000,
    paidAmountCents: 0,
    partyGstin: "29AAACV5566B1Z8",
    hsnCode: "998314",
    cgstCents: 0,
    sgstCents: 0,
    igstCents: 36000,
    issueDate: "2026-04-14",
    dueDate: "2026-04-29",
    status: "SENT",
    notes: "Inter-state IGST supply",
    createdAt: pastDate(5000),
    updatedAt: pastDate(4000),
  };

  await assertSucceeds(invRef.set(gstInvoice));

  // Partial payment update succeeds
  await assertSucceeds(
    invRef.update({
      paidAmountCents: 100000,
      status: "PARTIAL",
      updatedAt: pastDate(2000),
    })
  );

  // Overpayment denied
  await assertFails(
    invRef.update({
      paidAmountCents: 300000,
      status: "PAID",
      updatedAt: pastDate(1500),
    })
  );

  // Double-entry voucher with contraLedgerId/contraLedgerName
  const voucherRef = aliceDb.collection("users").doc(ALICE_UID).collection("vouchers").doc("vch_de_1");
  await assertSucceeds(
    voucherRef.set({
      userId: ALICE_UID,
      voucherNumber: "RCPT-2026-101",
      voucherType: "RECEIPT",
      voucherDate: "2026-04-15",
      ledgerId: "led_verma",
      ledgerName: "Verma Logistics",
      contraLedgerId: "led_hdfc",
      contraLedgerName: "HDFC Bank A/c",
      entrySide: "CR",
      amountCents: 100000,
      referenceNo: "UTR99887766",
      narration: "Partial receipt against INV-2026-501",
      createdAt: pastDate(5000),
      updatedAt: pastDate(4000),
    })
  );

  await assertSucceeds(voucherRef.delete());
  await assertSucceeds(invRef.delete());
});





