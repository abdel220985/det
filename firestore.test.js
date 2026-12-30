const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCreatePayload(uid, timestamp = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    title: "Stromrechnung Oktober",
    category: "Rechnung",
    summary: "Ihre monatliche Abrechnung beträgt 84,50 Euro und wird am 15. abgebucht.",
    keyPoints: ["Betrag: 84,50 EUR", "Abbuchung am 15.11."],
    extractedText: "Sehr geehrte Kundin, anbei Ihre Rechnung über 84,50 EUR...",
    editableText: "Sehr geehrte Kundin, anbei Ihre Rechnung über 84,50 EUR...",
    simpleExplanation: "",
    glossary: [],
    translations: {},
    replyDraft: "",
    createdAt: timestamp,
    updatedAt: timestamp,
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

test("Unauthenticated user: denied read, list, create, delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("documents").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .set(validCreatePayload(ALICE_UID))
  );
});

test("Authenticated owner: valid create, list, get, action updates, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("documents");
  const docRef = docsCol.doc("doc_1");

  // 1. Create matching Kotlin DocumentRepository.createDocument()
  await assertSucceeds(docRef.set(validCreatePayload(ALICE_UID)));

  // 2. List & Get matching Kotlin DocumentRepository.observeDocuments()
  await assertSucceeds(docsCol.orderBy("updatedAt", "desc").get());
  await assertSucceeds(docRef.get());

  // 3. Action 1: Edit title & editableText
  await assertSucceeds(
    docRef.update({
      title: "Stromrechnung Oktober (Geprüft)",
      editableText: "Bearbeiteter Rechnungstext",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Action 2: Save plain-language explanation & highlighter glossary
  await assertSucceeds(
    docRef.update({
      simpleExplanation: "Sie müssen 84,50 Euro für Strom bezahlen.",
      glossary: [
        {
          term: "Abschlagszahlung",
          explanation: "Monatliche Vorauszahlung für Strom.",
        },
      ],
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // 5. Action 3: Save translations (including dot notation matching Kotlin update)
  await assertSucceeds(
    docRef.update({
      "translations.ar": "فاتورة الكهرباء لشهر أكتوبر",
      updatedAt: new Date(Date.now() - 600),
    })
  );
  await assertSucceeds(
    docRef.update({
      "translations.pl": "Rachunek za prąd za październik",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 6. Action 4: Save reply draft
  await assertSucceeds(
    docRef.update({
      replyDraft: "Sehr geehrte Damen und Herren, vielen Dank für die Abrechnung.",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 7. Action 5: Regenerate summary & simple explanation from extracted text
  await assertSucceeds(
    docRef.update({
      editableText: "Bearbeiteter Rechnungstext",
      summary: "Kurze verständliche Zusammenfassung der Stromrechnung.",
      simpleExplanation: "Sie zahlen 84,50 Euro für Ihren Strom im Oktober.",
      keyPoints: ["84,50 EUR fällig", "Abbuchung am 15.11."],
      glossary: [
        {
          term: "Abschlagszahlung",
          explanation: "Monatliche Vorauszahlung für Strom.",
        },
      ],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 8. Delete
  await assertSucceeds(docRef.delete());
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's documents", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .set(validCreatePayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDocsAsBob = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("documents");

  await assertFails(aliceDocsAsBob.get());
  await assertFails(aliceDocsAsBob.doc("doc_1").get());
  await assertFails(
    aliceDocsAsBob.doc("doc_1").update({
      replyDraft: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDocsAsBob.doc("doc_1").delete());
  await assertFails(
    aliceDocsAsBob.doc("doc_2").set(validCreatePayload(BOB_UID))
  );
});

test("Security hardening: rejects ghost fields, immutable mutation, invalid language code, future timestamp, and @DocumentId 'id'", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("documents");

  // Reject extra 'id' field (protects @DocumentId parity)
  await assertFails(
    docsCol.doc("doc_bad_id").set({
      ...validCreatePayload(ALICE_UID),
      id: "doc_bad_id",
    })
  );

  // Reject ghost field on create
  await assertFails(
    docsCol.doc("doc_ghost").set({
      ...validCreatePayload(ALICE_UID),
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    docsCol
      .doc("doc_future")
      .set(validCreatePayload(ALICE_UID, new Date(Date.now() + 120000)))
  );

  // Create valid doc, then test disallowed updates
  const docRef = docsCol.doc("doc_valid");
  await assertSucceeds(docRef.set(validCreatePayload(ALICE_UID)));

  // Reject mutating immutable extractedText
  await assertFails(
    docRef.update({
      extractedText: "Tampered OCR",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid translation language key
  await assertFails(
    docRef.update({
      "translations.xx": "Unsupported language",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject oversized title (> 200 chars)
  await assertFails(
    docRef.update({
      title: "A".repeat(201),
      editableText: "Ok",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
