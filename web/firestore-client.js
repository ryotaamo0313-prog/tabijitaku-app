import { initializeApp, getApps, deleteApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  setDoc,
  addDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  query,
  where,
  arrayUnion,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";
import {
  FIRESTORE_DATABASE_ID,
  getEffectiveFirebaseConfig,
  hasEffectiveFirebaseConfig
} from "./firebase-config.js";

export function isFirebaseConfigured() {
  return hasEffectiveFirebaseConfig();
}

let _app = null;
let _auth = null;
let _db = null;

export function initFirebaseClient() {
  if (_auth && _db) return { auth: _auth, db: _db };
  const cfg = getEffectiveFirebaseConfig();
  _app = getApps().length > 0 ? getApps()[0] : initializeApp(cfg);
  _auth = getAuth(_app);
  _db = getFirestore(_app, FIRESTORE_DATABASE_ID);
  return { auth: _auth, db: _db };
}

export async function resetFirebaseClient() {
  try {
    if (_app) await deleteApp(_app);
  } catch (_) {}
  _app = null;
  _auth = null;
  _db = null;
}

export async function signInWithGoogleSafari(auth) {
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  try {
    await signInWithPopup(auth, provider);
  } catch (err) {
    if (err?.code === "auth/popup-blocked" || err?.code === "auth/operation-not-supported-in-this-environment") {
      await signInWithRedirect(auth, provider);
    } else {
      throw err;
    }
  }
}

export async function consumeRedirectIfAny(auth) {
  try { await getRedirectResult(auth); } catch (_) {}
}

export function watchAuth(auth, cb) {
  return onAuthStateChanged(auth, cb);
}

export function logoutUser(auth) {
  return signOut(auth);
}

export function watchUserTrips(db, uid, onData, onError) {
  const q = query(collection(db, "trips"), where("memberUids", "array-contains", uid));
  return onSnapshot(
    q,
    snap => {
      const trips = snap.docs.map(d => ({ id: d.id, ...d.data() }))
        .sort((a, b) => (a.startDate || "").localeCompare(b.startDate || ""));
      onData(trips);
    },
    onError
  );
}

export function watchTripSubcollection(db, tripId, subName, onData) {
  return onSnapshot(collection(db, "trips", tripId, subName), snap => {
    onData(snap.docs.map(d => ({ id: d.id, ...d.data() })));
  });
}

export async function joinTripByInviteCode(db, user, rawCode) {
  const code = rawCode.trim().toUpperCase();
  if (code.length < 6 || code.length > 10 || !/^[A-Z0-9]+$/.test(code)) {
    throw new Error("招待コードは6〜10文字の英数字で入力してください");
  }
  const inviteSnap = await getDoc(doc(db, "tripInvites", code));
  if (!inviteSnap.exists()) {
    throw new Error("招待コードが見つかりませんでした");
  }
  const tripId = inviteSnap.data().tripId;
  const displayName = (user.displayName || user.email?.split("@")[0] || "メンバー").slice(0, 40);
  await updateDoc(doc(db, "trips", tripId), {
    memberUids: arrayUnion(user.uid),
    [`memberNames.${user.uid}`]: displayName,
    updatedAt: serverTimestamp()
  });
  return tripId;
}

export function detectWebPlatform() {
  if (typeof navigator !== "undefined" && /iPhone|iPad|iPod/i.test(navigator.userAgent || "")) {
    return "WEB_IOS";
  }
  return "WEB";
}

export async function upsertMemberPresenceDoc(db, tripId, user, online = true) {
  if (!db || !tripId || !user?.uid) return;
  const displayName = (user.displayName || user.email?.split("@")[0] || "メンバー").trim().slice(0, 40) || "メンバー";
  const email = (user.email || "").trim().slice(0, 120);
  await setDoc(
    doc(db, "trips", tripId, "memberPresence", user.uid),
    {
      tripId,
      uid: user.uid,
      displayName,
      email,
      platform: detectWebPlatform(),
      online: Boolean(online),
      lastSeenAt: serverTimestamp()
    },
    { merge: true }
  );
}

export async function togglePackingPreparedDoc(db, tripId, itemId, nextPrepared) {
  await updateDoc(doc(db, "trips", tripId, "packingItems", itemId), {
    prepared: Boolean(nextPrepared),
    updatedAt: serverTimestamp()
  });
}

export async function togglePackingItemDoc(db, tripId, itemId, nextPacked, alsoMarkPrepared = false) {
  const payload = {
    packed: Boolean(nextPacked),
    updatedAt: serverTimestamp()
  };
  if (alsoMarkPrepared) {
    payload.prepared = true;
  }
  await updateDoc(doc(db, "trips", tripId, "packingItems", itemId), payload);
}

export async function addPackingItemDoc(db, tripId, { name, category, quantity = 1, essential = false, assigneeName = "" }) {
  await addDoc(collection(db, "trips", tripId, "packingItems"), {
    tripId,
    name: name.trim().slice(0, 80),
    category,
    quantity: Math.max(1, Math.min(99, Number(quantity) || 1)),
    prepared: false,
    packed: false,
    essential: Boolean(essential),
    assigneeName: assigneeName.trim().slice(0, 40),
    note: "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
}

export async function deletePackingItemDoc(db, tripId, itemId) {
  await deleteDoc(doc(db, "trips", tripId, "packingItems", itemId));
}

export async function addScheduleEventDoc(db, tripId, { date, startTime, endTime, title, location, category, memo }) {
  const payload = {
    tripId,
    date,
    startTime,
    timeZoneMode: "LOCAL",
    title: title.trim().slice(0, 80),
    location: (location || "").trim().slice(0, 120),
    category: category || "SIGHTSEEING",
    memo: (memo || "").trim().slice(0, 300),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  if (endTime && endTime >= startTime) payload.endTime = endTime;
  await addDoc(collection(db, "trips", tripId, "scheduleEvents"), payload);
}

export async function addHotelBookingDoc(db, tripId, { title, date, endDate, location, confirmationCode, memo }) {
  await addDoc(collection(db, "trips", tripId, "bookings"), {
    tripId,
    type: "HOTEL",
    title: title.trim().slice(0, 80),
    provider: "",
    confirmationCode: (confirmationCode || "").trim().slice(0, 60),
    date,
    time: "15:00",
    endDate: endDate && endDate >= date ? endDate : "",
    location: (location || "").trim().slice(0, 120),
    seatOrRoom: "",
    memo: (memo || "").trim().slice(0, 300),
    localImagePath: "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
}

export async function togglePrepTaskDoc(db, tripId, taskId, nextDone) {
  await updateDoc(doc(db, "trips", tripId, "prepTasks", taskId), {
    completed: nextDone,
    updatedAt: serverTimestamp()
  });
}

export async function setParkPlanStatusDoc(db, tripId, spot, nextStatus) {
  const ref = doc(db, "trips", tripId, "parkPlans", spot.id);
  if (nextStatus === "NONE") {
    await deleteDoc(ref);
  } else {
    const snap = await getDoc(ref);
    if (snap.exists()) {
      await updateDoc(ref, { status: nextStatus, updatedAt: serverTimestamp() });
    } else {
      await setDoc(ref, {
        tripId,
        parkId: spot.parkId,
        spotId: spot.id,
        status: nextStatus,
        memo: "",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    }
  }
}

export async function addJournalEntryDoc(db, tripId, { date, title, location, rating, mood, content, authorName }) {
  await addDoc(collection(db, "trips", tripId, "journalEntries"), {
    tripId,
    date,
    title: title.trim().slice(0, 80),
    location: (location || "").trim().slice(0, 120),
    rating: Math.max(1, Math.min(5, Number(rating) || 5)),
    mood: mood || "AMAZING",
    content: (content || "").trim().slice(0, 600),
    localImagePath: "",
    authorName: (authorName || "").trim().slice(0, 40),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
}

export function downloadIcsCalendar(trip, events, bookings) {
  const esc = s => String(s || "").replace(/\\/g, "\\\\").replace(/\n/g, "\\n").replace(/;/g, "\\;").replace(/,/g, "\\,");
  const lines = [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//Tabijitaku Web//iPhone Calendar//JA",
    "CALSCALE:GREGORIAN",
    "METHOD:PUBLISH",
    "X-WR-CALNAME:" + esc("旅じたく - " + trip.title)
  ];
  const stamp = new Date().toISOString().replace(/[-:]/g, "").slice(0, 15) + "Z";

  events.forEach((ev, idx) => {
    if (!ev.date || !ev.startTime) return;
    const d = ev.date.replace(/-/g, "");
    const st = ev.startTime.replace(":", "") + "00";
    const et = (ev.endTime || ev.startTime).replace(":", "") + "00";
    lines.push("BEGIN:VEVENT", `UID:ev-${ev.id || idx}@tabijitaku`, `DTSTAMP:${stamp}`, `DTSTART:${d}T${st}`, `DTEND:${d}T${et}`, `SUMMARY:${esc(ev.title)}`);
    if (ev.location) lines.push(`LOCATION:${esc(ev.location)}`);
    if (ev.memo) lines.push(`DESCRIPTION:${esc(ev.memo)}`);
    lines.push("END:VEVENT");
  });

  bookings.filter(b => b.type === "HOTEL" && b.date).forEach((h, idx) => {
    const start = h.date.replace(/-/g, "");
    const endIso = h.endDate && h.endDate > h.date ? h.endDate : addDaysIso(h.date, 1);
    lines.push("BEGIN:VEVENT", `UID:hotel-${h.id || idx}@tabijitaku`, `DTSTAMP:${stamp}`, `DTSTART;VALUE=DATE:${start}`, `DTEND;VALUE=DATE:${endIso.replace(/-/g, "")}`, `SUMMARY:${esc("[宿泊] " + h.title)}`);
    if (h.location) lines.push(`LOCATION:${esc(h.location)}`);
    if (h.confirmationCode) lines.push(`DESCRIPTION:${esc("予約番号: " + h.confirmationCode)}`);
    lines.push("END:VEVENT");
  });

  lines.push("END:VCALENDAR");
  const blob = new Blob([lines.join("\r\n") + "\r\n"], { type: "text/calendar;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `tabijitaku_${trip.startDate || "trip"}.ics`;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1500);
}

export function addDaysIso(iso, delta) {
  const [y, m, d] = iso.split("-").map(Number);
  const dt = new Date(Date.UTC(y, (m || 1) - 1, (d || 1) + delta));
  return dt.toISOString().slice(0, 10);
}
