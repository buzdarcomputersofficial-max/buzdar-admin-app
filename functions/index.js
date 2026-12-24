const { initializeApp } = require("firebase-admin/app");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");

initializeApp();
const db = getFirestore();

async function notifyAdmin(event, kind) {
  const snap = event.data;
  if (!snap) return;
  const data = snap.data() || {};
  const customer = data.customerName || data.name || "Customer";
  await getMessaging().send({
    topic: "admin_orders",
    data: {
      eventId: snap.id,
      kind,
      title: "New BUZDAR NEXORA " + kind,
      body: kind + " received from " + String(customer).slice(0, 70)
    },
    android: { priority: "high" }
  });
}

exports.notifyNewProductOrder = onDocumentCreated("orders/{orderId}", (event) => notifyAdmin(event, "Product Order"));
exports.notifyNewRepairRequest = onDocumentCreated("repairRequests/{requestId}", (event) => notifyAdmin(event, "Repair Request"));
exports.notifyNewPubgOrder = onDocumentCreated("pubgRequests/{requestId}", (event) => notifyAdmin(event, "PUBG UC Order"));

exports.expireFlashDeals = onSchedule("every 15 minutes", async () => {
  const now = Timestamp.now();
  const activeDeals = await db.collection("inventory")
    .where("flashDealActive", "==", true)
    .limit(400)
    .get();
  const expiredDocs = activeDeals.docs.filter((doc) => {
    const end = doc.get("flashDealEndsAt");
    return end && typeof end.toMillis === "function" && end.toMillis() <= now.toMillis();
  });
  if (expiredDocs.length === 0) return;
  const batch = db.batch();
  expiredDocs.forEach((doc) => batch.update(doc.ref, {
    flashDealActive: false,
    flashDealExpiredAt: now
  }));
  await batch.commit();
});
