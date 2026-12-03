const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";
const ADMIN_UID = "admin_conecteam_1";
const ADMIN_EMAIL = "Joelgomeselduque@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validOrderPayload(uid, orderNumber = "CS-100001") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    studentName: "Maria António",
    studentWhatsapp: "+244 923456789",
    orderNumber,
    topic: "A Independência de Angola em 1975",
    title: "A Independência de Angola e os Acordos de Alvor",
    subject: "História",
    schoolClass: "11.ª Classe",
    courseTrack: "PUNIV — Ciências Humanas",
    levelLabel: "Padrão",
    totalPages: 12,
    priceKz: 1000,
    orderCodeToken: "CS1|CS-100001|EncryptedBase64TokenPayload123",
    pdfStatus: "PENDENTE",
    createdAt: now,
    updatedAt: now,
  };
}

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

test("Unauthenticated user cannot read or write orders, users, or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("orders").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("orders").doc("CS-100001").set(validOrderPayload(ALICE_UID))
  );
});

test("Student can create profile and own order, and query own orders", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Manuel",
      whatsappNumber: "+244 923111222",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("orders").doc("CS-100001").set(validOrderPayload(ALICE_UID))
  );

  // Scoped query succeeds
  await assertSucceeds(
    aliceDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered query for non-admin must fail
  await assertFails(aliceDb.collection("orders").get());
});

test("Student cannot self-approve order, set releaseCode, or spoof admin email without email_verified", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const badOrder = validOrderPayload(ALICE_UID);
  badOrder.pdfStatus = "LIBERADO";
  await assertFails(aliceDb.collection("orders").doc("CS-100001").set(badOrder));

  const orderWithCode = validOrderPayload(ALICE_UID);
  orderWithCode.releaseCode = "ABCDEFGHJKLMNPQR";
  await assertFails(aliceDb.collection("orders").doc("CS-100001").set(orderWithCode));

  // Valid create, then try illegal status update
  await assertSucceeds(
    aliceDb.collection("orders").doc("CS-100001").set(validOrderPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("orders").doc("CS-100001").update({
      pdfStatus: "LIBERADO",
      releaseCode: "ABCDEFGHJKLMNPQR",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Spoofed admin email with email_verified: false must fail
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("orders").get());
});

test("Cross-user isolation prevents Bob from reading or updating Alice's order or chat", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("orders").doc("CS-100001").set(validOrderPayload(ALICE_UID))
  );

  await assertFails(bobDb.collection("orders").doc("CS-100001").get());
  await assertFails(
    bobDb.collection("orders").doc("CS-100001").update({
      proofSummary: "Fake",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("orders").doc("CS-100001").collection("messages").doc("msg1").set({
      orderOwnerId: ALICE_UID,
      senderId: BOB_UID,
      senderName: "Bob",
      senderRole: "ALUNO",
      text: "Tentativa indevida",
      messageType: "CHAT",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verified Admin can list all orders, Liberar PDF, Bloquear PDF, and chat with student", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("orders").doc("CS-100001").set(validOrderPayload(ALICE_UID))
  );

  // Student posts a message in internal chat
  await assertSucceeds(
    aliceDb.collection("orders").doc("CS-100001").collection("messages").doc("msg_1").set({
      orderOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderName: "Maria António",
      senderRole: "ALUNO",
      text: "Enviei o comprovativo Multicaixa Express de 1000 Kz.",
      messageType: "COMPROVATIVO",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Student cannot spoof ADMIN role in chat
  await assertFails(
    aliceDb.collection("orders").doc("CS-100001").collection("messages").doc("msg_spoof").set({
      orderOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderName: "Admin",
      senderRole: "ADMIN",
      text: "Liberado",
      messageType: "LIBERACAO",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can list all orders ordered by createdAt
  await assertSucceeds(
    adminDb.collection("orders").orderBy("createdAt", "asc").get()
  );

  // Admin clicks "Liberar PDF"
  await assertSucceeds(
    adminDb.collection("orders").doc("CS-100001").update({
      pdfStatus: "LIBERADO",
      releaseCode: "A7K9M2P4Q8X3Z5W1",
      adminNote: "Pagamento confirmado via Express",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin posts release notification in internal chat
  await assertSucceeds(
    adminDb.collection("orders").doc("CS-100001").collection("messages").doc("msg_2").set({
      orderOwnerId: ALICE_UID,
      senderId: ADMIN_UID,
      senderName: "Administração Conecteam",
      senderRole: "ADMIN",
      text: "PDF liberado! Código: A7K9M2P4Q8X3Z5W1",
      messageType: "LIBERACAO",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Admin clicks "Bloquear PDF"
  await assertSucceeds(
    adminDb.collection("orders").doc("CS-100001").update({
      pdfStatus: "BLOQUEADO",
      releaseCode: "",
      adminNote: "Comprovativo inválido ou pendente",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Student queries chat messages with matching filter
  await assertSucceeds(
    aliceDb
      .collection("orders")
      .doc("CS-100001")
      .collection("messages")
      .where("orderOwnerId", "==", ALICE_UID)
      .orderBy("createdAt", "asc")
      .get()
  );
});
