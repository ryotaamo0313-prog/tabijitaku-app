import {
  isFirebaseConfigured,
  initFirebaseClient,
  resetFirebaseClient,
  signInWithGoogleSafari,
  consumeRedirectIfAny,
  watchAuth,
  logoutUser,
  watchUserTrips,
  watchTripSubcollection,
  joinTripByInviteCode,
  upsertMemberPresenceDoc,
  togglePackingPreparedDoc,
  togglePackingItemDoc,
  addPackingItemDoc,
  deletePackingItemDoc,
  addScheduleEventDoc,
  addHotelBookingDoc,
  togglePrepTaskDoc,
  setParkPlanStatusDoc,
  addJournalEntryDoc,
  downloadIcsCalendar,
  addDaysIso
} from "./firestore-client.js";
import {
  FIREBASE_WEB_CONFIG,
  consumeConfigFromUrlHash,
  saveRuntimeFirebaseConfig,
  clearRuntimeFirebaseConfig,
  extractFirebaseKeysFromSnippet,
  buildCompanionSyncUrl
} from "./firebase-config.js";
import { CALIFORNIA_PARKS, CALIFORNIA_PARK_SPOTS, TRAVEL_ENGLISH_PHRASES } from "./parks-data.js";

const PACKING_CATS = {
  ESSENTIALS: "貴重品・書類",
  CLOTHING: "衣類",
  GADGETS: "デジタル機器",
  TOILETRIES: "洗面・常備薬",
  OTHER: "その他"
};
const THEME_COLORS = {
  TEAL: "#0F7A7A",
  TERRACOTTA: "#C85A32",
  INDIGO: "#3B52A8",
  SAGE: "#3E7A56",
  AMBER: "#C27D1A"
};
const STATUS_NEXT = { NONE: "MUST", MUST: "WANT", WANT: "DONE", DONE: "NONE" };
const STATUS_LABEL = { NONE: "未設定", MUST: "絶対行く", WANT: "気になる", DONE: "体験済" };

const urlParams = new URLSearchParams(window.location.search);
const initialInviteParam = (urlParams.get("invite") || "").trim().toUpperCase();

const state = {
  user: null,
  authReady: false,
  trips: [],
  activeTripId: null,
  tab: "packing",
  manageSub: "bookings",
  toolsSub: "tools",
  selectedDate: null,
  parkFilter: "ALL",
  packing: [],
  schedule: [],
  bookings: [],
  prepTasks: [],
  expenses: [],
  parkPlans: [],
  journal: [],
  memberPresence: [],
  tipBill: "50",
  tipPct: 18,
  tipPeople: 2,
  authErrorDomain: ""
};

let auth = null;
let db = null;
let unsubAuth = null;
let unsubTrips = null;
let unsubSubs = [];
let presenceTimer = null;
let activePresenceTripId = null;

function el(tag, attrs, children) {
  const node = document.createElement(tag);
  if (attrs) {
    Object.entries(attrs).forEach(([k, v]) => {
      if (k === "className") node.className = v;
      else if (k === "text") node.textContent = v;
      else if (k.startsWith("on") && typeof v === "function") node.addEventListener(k.slice(2).toLowerCase(), v);
      else if (v !== null && v !== undefined) node.setAttribute(k, String(v));
    });
  }
  if (Array.isArray(children)) children.forEach(c => c && node.appendChild(c));
  return node;
}

let toastTimer = null;
function showToast(msg) {
  const t = document.getElementById("toast");
  t.textContent = msg;
  t.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.remove("show"), 2600);
}

function appleMapsLink(q, lat, lon) {
  return typeof lat === "number" && typeof lon === "number"
    ? `https://maps.apple.com/?ll=${lat},${lon}&q=${encodeURIComponent(q)}`
    : `https://maps.apple.com/?q=${encodeURIComponent(q)}`;
}

function generateDates(startIso, endIso) {
  if (!startIso) return [];
  const res = [];
  let cur = startIso;
  const end = endIso && endIso >= startIso ? endIso : startIso;
  for (let i = 0; i < 31 && cur <= end; i++) {
    res.push(cur);
    cur = addDaysIso(cur, 1);
  }
  return res;
}

function formatShortDate(iso) {
  if (!iso || iso.length < 10) return iso || "";
  const [y, m, d] = iso.split("-").map(Number);
  const wd = ["日", "月", "火", "水", "木", "金", "土"][new Date(Date.UTC(y, m - 1, d)).getUTCDay()];
  return `${m}/${d}(${wd})`;
}

function activeTrip() {
  return state.trips.find(t => t.id === state.activeTripId) || state.trips[0] || null;
}

function isPresenceActive(p) {
  if (!p || !p.online) return false;
  const ts = p.lastSeenAt;
  const ms = ts && typeof ts.toMillis === "function"
    ? ts.toMillis()
    : (ts && typeof ts.seconds === "number" ? ts.seconds * 1000 : 0);
  if (!ms) return true;
  return (Date.now() - ms) <= 3 * 60 * 1000;
}

function platformLabelJa(raw) {
  if (raw === "WEB_IOS") return "iPhone・Web";
  if (raw === "WEB") return "Web";
  return "Android";
}

function stopPresenceHeartbeat(markOffline = false) {
  if (presenceTimer) {
    clearInterval(presenceTimer);
    presenceTimer = null;
  }
  if (markOffline && activePresenceTripId && db && state.user) {
    upsertMemberPresenceDoc(db, activePresenceTripId, state.user, false).catch(() => {});
  }
  activePresenceTripId = null;
}

function startPresenceHeartbeat(tripId) {
  if (activePresenceTripId && activePresenceTripId !== tripId) {
    stopPresenceHeartbeat(true);
  } else if (presenceTimer) {
    clearInterval(presenceTimer);
    presenceTimer = null;
  }
  if (!tripId || !db || !state.user) return;
  activePresenceTripId = tripId;
  const send = () => {
    if (document.visibilityState === "hidden") return;
    upsertMemberPresenceDoc(db, tripId, state.user, true).catch(() => {});
  };
  send();
  presenceTimer = setInterval(send, 60_000);
}

function subscribeTripDetails(tripId) {
  unsubSubs.forEach(fn => fn && fn());
  unsubSubs = [];
  if (!tripId || !db) {
    stopPresenceHeartbeat(true);
    state.memberPresence = [];
    return;
  }
  startPresenceHeartbeat(tripId);
  unsubSubs.push(watchTripSubcollection(db, tripId, "packingItems", d => { state.packing = d; render(); }));
  unsubSubs.push(watchTripSubcollection(db, tripId, "scheduleEvents", d => { state.schedule = d; render(); }));
  unsubSubs.push(watchTripSubcollection(db, tripId, "bookings", d => { state.bookings = d; render(); }));
  unsubSubs.push(watchTripSubcollection(db, tripId, "prepTasks", d => { state.prepTasks = d; render(); }));
  unsubSubs.push(watchTripSubcollection(db, tripId, "expenses", d => { state.expenses = d; render(); }));
  unsubSubs.push(watchTripSubcollection(db, tripId, "parkPlans", d => { state.parkPlans = d; render(); }));
  unsubSubs.push(watchTripSubcollection(db, tripId, "journalEntries", d => { state.journal = d; render(); }));
  unsubSubs.push(watchTripSubcollection(db, tripId, "memberPresence", d => { state.memberPresence = d; render(); }));
}

function copyTextSafe(text, okMsg) {
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(text).then(() => showToast(okMsg)).catch(() => {
      window.prompt("以下をコピーしてください", text);
    });
  } else {
    window.prompt("以下をコピーしてください", text);
  }
}

function renderSetupGuide() {
  const root = document.getElementById("app-root");
  document.getElementById("header-root").innerHTML = "";
  document.getElementById("tabbar-root").classList.add("hidden");
  root.innerHTML = "";

  const snippetInput = el("textarea", {
    className: "textarea",
    placeholder: "Firebase Consoleの「ウェブアプリを追加」で表示された firebaseConfig のコードをそのまま貼り付けると自動入力されます"
  });
  const apiKeyInput = el("input", {
    className: "input",
    placeholder: "apiKey（例：AIzaSy...）",
    autocomplete: "off"
  });
  const appIdInput = el("input", {
    className: "input",
    placeholder: "appId（例：1:493312068260:web:...）",
    autocomplete: "off"
  });

  snippetInput.addEventListener("input", () => {
    const extracted = extractFirebaseKeysFromSnippet(snippetInput.value);
    if (extracted.apiKey) apiKeyInput.value = extracted.apiKey;
    if (extracted.appId) appIdInput.value = extracted.appId;
  });

  const currentHost = window.location.hostname || "(公開ドメイン)";

  root.appendChild(el("div", { className: "auth-wrap" }, [
    el("img", { src: "./icon.svg", alt: "旅じたく", className: "auth-logo" }),
    el("h1", { text: "旅じたく Web版 初期設定" }),
    el("p", {
      className: "muted",
      text: "最初の1回だけ Firebase Web 設定を入力すると、Android版「旅じたく」とリアルタイム同期できます（コード編集は不要です）。"
    }),
    el("div", { className: "card stack", style: "text-align:left" }, [
      el("div", { className: "badge badge-accent", text: "STEP 1：Firebase Console で取得" }),
      el("div", {
        className: "muted",
        text: `プロジェクト「${FIREBASE_WEB_CONFIG.projectId}」→ プロジェクトの設定 → マイアプリ → ウェブアプリを追加（</>）で表示されるコードをコピーしてください。`
      }),
      el("button", {
        className: "btn btn-sm",
        text: "プロジェクトIDをコピー",
        onClick: () => copyTextSafe(FIREBASE_WEB_CONFIG.projectId, "プロジェクトIDをコピーしました")
      }),
      el("div", { className: "badge badge-accent", style: "margin-top:6px", text: "STEP 2：ここに貼り付け（自動抽出）" }),
      snippetInput,
      apiKeyInput,
      appIdInput,
      el("button", {
        className: "btn btn-primary btn-full",
        text: "設定を保存してログイン画面へ",
        onClick: () => {
          try {
            saveRuntimeFirebaseConfig({ apiKey: apiKeyInput.value, appId: appIdInput.value });
            state.authErrorDomain = "";
            showToast("Firebase接続設定を保存しました！");
            bootFirebase();
          } catch (e) {
            showToast(e.message || "apiKey と appId を確認してください");
          }
        }
      }),
      el("div", {
        className: "muted",
        style: "margin-top:4px;font-size:12px",
        text: `※ Googleログインには Firebase Console「Authentication → 設定 → 承認済みドメイン」への「${currentHost}」追加も必要です。`
      })
    ])
  ]));
}

function renderAuthScreen() {
  const root = document.getElementById("app-root");
  document.getElementById("header-root").innerHTML = "";
  document.getElementById("tabbar-root").classList.add("hidden");
  root.innerHTML = "";

  const currentHost = window.location.hostname || "";
  const domainErrorCard = state.authErrorDomain ? el("div", { className: "card stack", style: "text-align:left;border-color:var(--danger)" }, [
    el("div", { className: "title", style: "color:var(--danger)", text: "承認済みドメインの登録が必要です" }),
    el("div", {
      className: "muted",
      text: `Firebase Console（${FIREBASE_WEB_CONFIG.projectId}）の「Authentication → 設定 → 承認済みドメイン」に以下のドメインを追加してから、もう一度ログインしてください。`
    }),
    el("div", { className: "row" }, [
      el("span", { className: "badge badge-accent", style: "font-size:13px", text: state.authErrorDomain }),
      el("button", {
        className: "btn btn-sm",
        text: "ドメインをコピー",
        onClick: () => copyTextSafe(state.authErrorDomain, "ドメイン名をコピーしました")
      })
    ])
  ]) : null;

  root.appendChild(el("div", { className: "auth-wrap" }, [
    el("img", { src: "./icon.svg", alt: "旅じたく", className: "auth-logo" }),
    el("h1", { text: "旅じたく（iPhone・Web版）" }),
    el("p", { className: "muted", text: "Googleアカウントでログインすると、Android版「旅じたく」と持ち物・旅程・宿泊ホテル・3パーク攻略をリアルタイム同期できます。" }),
    initialInviteParam ? el("div", { className: "card" }, [
      el("div", { className: "badge badge-accent", text: "招待コード検出: " + initialInviteParam }),
      el("div", { className: "muted", style: "margin-top:6px", text: "ログイン後に自動で参加できます。" })
    ]) : null,
    domainErrorCard,
    el("button", {
      className: "btn btn-primary btn-full",
      text: "Google でログイン",
      onClick: async () => {
        try {
          state.authErrorDomain = "";
          await signInWithGoogleSafari(auth);
        } catch (e) {
          if (e?.code === "auth/unauthorized-domain") {
            state.authErrorDomain = currentHost || window.location.host;
            render();
            showToast("承認済みドメインの追加が必要です");
          } else {
            showToast("ログイン失敗: " + (e.message || e.code));
          }
        }
      }
    }),
    el("button", {
      className: "btn btn-sm",
      style: "margin-top:16px",
      text: "Firebase接続設定を変更・リセット",
      onClick: async () => {
        clearRuntimeFirebaseConfig();
        if (unsubAuth) { unsubAuth(); unsubAuth = null; }
        await resetFirebaseClient();
        auth = null;
        db = null;
        state.authReady = false;
        state.user = null;
        state.authErrorDomain = "";
        renderSetupGuide();
      }
    })
  ]));
}

function renderJoinTripCard() {
  const input = el("input", {
    className: "input",
    placeholder: "招待コード（例：K7M2P9）",
    value: initialInviteParam,
    maxlength: "10"
  });
  return el("div", { className: "card" }, [
    el("div", { className: "title", text: "招待コードで旅行に参加" }),
    el("div", { className: "muted", style: "margin-bottom:8px", text: "Androidの「旅じたく」で発行された招待コードを入力するとリアルタイムで共有されます。" }),
    el("div", { className: "row" }, [
      el("div", { style: "flex:1" }, [input]),
      el("button", {
        className: "btn btn-primary",
        text: "参加する",
        onClick: async () => {
          try {
            const tripId = await joinTripByInviteCode(db, state.user, input.value);
            state.activeTripId = tripId;
            subscribeTripDetails(tripId);
            showToast("旅行プランに参加しました！");
          } catch (e) {
            showToast(e.message || "参加に失敗しました");
          }
        }
      })
    ])
  ]);
}

function renderPackingTab(root, trip) {
  const total = state.packing.length;
  const prepared = state.packing.filter(x => x.prepared).length;
  const packed = state.packing.filter(x => x.packed).length;
  const prepPct = total ? Math.round((prepared / total) * 100) : 0;
  const packPct = total ? Math.round((packed / total) * 100) : 0;

  root.appendChild(el("div", { className: "card stack" }, [
    el("div", { className: "title", text: "持ち物チェック進捗" }),
    el("div", {}, [
      el("div", { className: "between" }, [
        el("span", { className: "muted", style: "font-weight:700;color:var(--accent)", text: `① 準備（${prepared}/${total}）` }),
        el("strong", { style: "color:var(--accent)", text: `${prepPct}%` })
      ]),
      el("div", { className: "progress-bar" }, [el("div", { className: "progress-fill", style: `width:${prepPct}%` })])
    ]),
    el("div", {}, [
      el("div", { className: "between" }, [
        el("span", { className: "muted", style: "font-weight:700;color:#15803D", text: `② 荷入れ（${packed}/${total}）` }),
        el("strong", { style: "color:#15803D", text: `${packPct}%` })
      ]),
      el("div", { className: "progress-bar" }, [el("div", { className: "progress-fill pack", style: `width:${packPct}%` })])
    ])
  ]));

  const nameIn = el("input", { className: "input", placeholder: "持ち物を追加（例：モバイルバッテリー）" });
  const catSel = el("select", { className: "select" }, Object.entries(PACKING_CATS).map(([k, v]) => el("option", { value: k, text: v })));
  root.appendChild(el("div", { className: "card stack" }, [
    el("div", { className: "row" }, [
      el("div", { style: "flex:2" }, [nameIn]),
      el("div", { style: "flex:1" }, [catSel])
    ]),
    el("button", {
      className: "btn btn-primary btn-full",
      text: "＋ 持ち物を追加（リアルタイム同期）",
      onClick: async () => {
        if (!nameIn.value.trim()) return showToast("名前を入力してください");
        await addPackingItemDoc(db, trip.id, {
          name: nameIn.value,
          category: catSel.value,
          assigneeName: state.user?.displayName || ""
        });
        nameIn.value = "";
        showToast("持ち物を追加しました");
      }
    })
  ]));

  Object.entries(PACKING_CATS).forEach(([catKey, catLabel]) => {
    const items = state.packing.filter(p => (p.category || "OTHER") === catKey);
    if (!items.length) return;
    const catPrep = items.filter(x => x.prepared).length;
    const catPack = items.filter(x => x.packed).length;
    const card = el("div", { className: "card" }, [
      el("div", { className: "title", text: `${catLabel}（準備 ${catPrep}/${items.length} ・ 荷入れ ${catPack}/${items.length}）` })
    ]);
    items.forEach(item => {
      const fullyDone = Boolean(item.prepared && item.packed);
      const prepBtn = el("button", {
        type: "button",
        className: "stage-pill" + (item.prepared ? " is-prepared" : ""),
        text: (item.prepared ? "☑ " : "☐ ") + "準備",
        onClick: () => togglePackingPreparedDoc(db, trip.id, item.id, !item.prepared)
      });
      const packBtn = el("button", {
        type: "button",
        className: "stage-pill" + (item.packed ? " is-packed" : ""),
        text: (item.packed ? "☑ " : "☐ ") + "荷入れ",
        onClick: () => {
          const nextPacked = !item.packed;
          togglePackingItemDoc(db, trip.id, item.id, nextPacked, nextPacked && !item.prepared);
        }
      });

      card.appendChild(el("div", { className: "packing-card-row" }, [
        el("div", { className: "between", style: "align-items:center" }, [
          el("div", { style: "flex:1" }, [
            el("div", {
              className: fullyDone ? "checked-text" : "",
              style: "font-weight:600",
              text: item.name + (item.quantity > 1 ? ` ×${item.quantity}` : "")
            }),
            item.assigneeName ? el("div", { className: "muted", text: "担当: " + item.assigneeName }) : null
          ]),
          el("button", {
            className: "btn btn-sm btn-danger",
            text: "削除",
            onClick: () => deletePackingItemDoc(db, trip.id, item.id)
          })
        ]),
        el("div", { className: "stage-checks" }, [prepBtn, packBtn])
      ]));
    });
    root.appendChild(card);
  });
}

function renderTimelineTab(root, trip) {
  const hotels = state.bookings.filter(b => b.type === "HOTEL");
  const allDates = [...new Set([
    ...generateDates(trip.startDate, trip.endDate),
    ...state.schedule.map(e => e.date).filter(Boolean),
    ...hotels.map(h => h.date).filter(Boolean)
  ])].sort();

  const effectiveDate = state.selectedDate && allDates.includes(state.selectedDate)
    ? state.selectedDate : (allDates[0] || trip.startDate);
  state.selectedDate = effectiveDate;

  root.appendChild(el("div", { className: "row", style: "margin-bottom:8px" }, [
    el("button", {
      className: "btn btn-sm btn-primary",
      text: "📅 iPhone標準カレンダー(.ics)に追加",
      onClick: () => { downloadIcsCalendar(trip, state.schedule, state.bookings); showToast("カレンダーファイルを書き出しました"); }
    })
  ]));

  const chips = el("div", { className: "chips" });
  allDates.forEach((d, idx) => {
    const hasHotel = hotels.some(h => h.endDate && h.endDate > h.date ? (d >= h.date && d < h.endDate) : h.date === d);
    chips.appendChild(el("button", {
      className: "chip" + (d === effectiveDate ? " active" : ""),
      text: `DAY${idx + 1} ${formatShortDate(d)}${hasHotel ? " 🏨" : ""}`,
      onClick: () => { state.selectedDate = d; render(); }
    }));
  });
  root.appendChild(chips);

  // Stay hotels for selected date
  const staying = hotels.filter(h => h.endDate && h.endDate > h.date ? (effectiveDate >= h.date && effectiveDate < h.endDate) : h.date === effectiveDate);
  staying.forEach(h => {
    root.appendChild(el("div", { className: "card hotel-card" }, [
      el("div", { className: "row" }, [el("span", { className: "badge badge-hotel", text: "🏨 宿泊ホテル" }), h.confirmationCode ? el("span", { className: "badge", text: "予約: " + h.confirmationCode }) : null]),
      el("div", { className: "title", text: h.title }),
      h.location ? el("div", { className: "muted", text: "📍 " + h.location }) : null,
      h.location ? el("div", { className: "row", style: "margin-top:8px" }, [
        el("a", { className: "btn btn-sm", href: appleMapsLink(h.location), target: "_blank", text: "Appleマップ" })
      ]) : null
    ]));
  });

  // Quick add hotel form
  const hName = el("input", { className: "input", placeholder: "宿泊ホテル名を追加" });
  const hOut = el("input", { className: "input", type: "date", value: addDaysIso(effectiveDate, 1) });
  root.appendChild(el("details", { className: "card" }, [
    el("summary", { style: "font-weight:700;cursor:pointer", text: `＋ ${formatShortDate(effectiveDate)} の宿泊ホテルを登録` }),
    el("div", { className: "stack", style: "margin-top:10px" }, [
      hName,
      el("label", { className: "muted", text: "チェックアウト日" }),
      hOut,
      el("button", {
        className: "btn btn-primary btn-full",
        text: "ホテルを保存",
        onClick: async () => {
          if (!hName.value.trim()) return showToast("ホテル名を入力してください");
          await addHotelBookingDoc(db, trip.id, { title: hName.value, date: effectiveDate, endDate: hOut.value });
          showToast("宿泊ホテルを登録しました");
        }
      })
    ])
  ]));

  // Day events
  const dayEvents = state.schedule.filter(e => e.date === effectiveDate).sort((a, b) => (a.startTime || "").localeCompare(b.startTime || ""));
  if (!dayEvents.length) {
    root.appendChild(el("div", { className: "card empty", text: "この日の予定はまだ登録されていません" }));
  } else {
    dayEvents.forEach(ev => {
      root.appendChild(el("div", { className: "card between" }, [
        el("div", { className: "time-col", text: ev.startTime || "" }),
        el("div", { style: "flex:1" }, [
          el("div", { className: "title", text: ev.title }),
          ev.location ? el("div", { className: "muted", text: "📍 " + ev.location }) : null,
          ev.memo ? el("div", { className: "muted", text: ev.memo }) : null,
          ev.location ? el("div", { style: "margin-top:6px" }, [
            el("a", { className: "btn btn-sm", href: appleMapsLink(ev.location), target: "_blank", text: "Appleマップ" })
          ]) : null
        ])
      ]));
    });
  }

  // Quick add schedule event
  const evTime = el("input", { className: "input", type: "time", value: "10:00" });
  const evTitle = el("input", { className: "input", placeholder: "予定タイトル（例：ディズニーランド入園）" });
  const evLoc = el("input", { className: "input", placeholder: "場所（任意）" });
  root.appendChild(el("details", { className: "card" }, [
    el("summary", { style: "font-weight:700;cursor:pointer", text: `＋ ${formatShortDate(effectiveDate)} に予定を追加` }),
    el("div", { className: "stack", style: "margin-top:10px" }, [
      evTime, evTitle, evLoc,
      el("button", {
        className: "btn btn-primary btn-full",
        text: "予定を保存",
        onClick: async () => {
          if (!evTitle.value.trim()) return showToast("タイトルを入力してください");
          await addScheduleEventDoc(db, trip.id, { date: effectiveDate, startTime: evTime.value || "10:00", title: evTitle.value, location: evLoc.value, category: "SIGHTSEEING" });
          showToast("予定を追加しました");
        }
      })
    ])
  ]));
}

function renderManageTab(root, trip) {
  const seg = el("div", { className: "segmented" }, [
    ["bookings", "予約・控え"],
    ["prep", "準備タスク"],
    ["budget", "予算・支出"]
  ].map(([k, lbl]) => el("button", {
    className: "seg-btn" + (state.manageSub === k ? " active" : ""),
    text: lbl,
    onClick: () => { state.manageSub = k; render(); }
  })));
  root.appendChild(seg);

  if (state.manageSub === "bookings") {
    if (!state.bookings.length) root.appendChild(el("div", { className: "card empty", text: "予約情報はまだありません" }));
    state.bookings.forEach(b => {
      root.appendChild(el("div", { className: "card" }, [
        el("div", { className: "row" }, [el("span", { className: "badge badge-accent", text: b.type || "OTHER" }), b.date ? el("span", { className: "badge", text: b.date }) : null]),
        el("div", { className: "title", text: b.title }),
        b.location ? el("div", { className: "muted", text: "📍 " + b.location }) : null,
        b.confirmationCode ? el("button", {
          className: "btn btn-sm",
          style: "margin-top:8px",
          text: "予約番号コピー: " + b.confirmationCode,
          onClick: () => navigator.clipboard?.writeText(b.confirmationCode).then(() => showToast("予約番号をコピーしました"))
        }) : null
      ]));
    });
  } else if (state.manageSub === "prep") {
    if (!state.prepTasks.length) root.appendChild(el("div", { className: "card empty", text: "準備タスクはまだありません" }));
    state.prepTasks.forEach(t => {
      const cb = el("input", { type: "checkbox", className: "check-box" });
      cb.checked = !!t.completed;
      cb.addEventListener("change", () => togglePrepTaskDoc(db, trip.id, t.id, !t.completed));
      root.appendChild(el("div", { className: "card check-row" }, [
        cb,
        el("div", { className: t.completed ? "checked-text" : "", text: t.title })
      ]));
    });
  } else {
    const totalJpy = state.expenses.reduce((s, e) => s + (Number(e.amountJpy) || 0), 0);
    root.appendChild(el("div", { className: "card" }, [
      el("div", { className: "muted", text: "記録済み支出合計" }),
      el("div", { className: "title", style: "font-size:22px;color:var(--accent)", text: `¥${totalJpy.toLocaleString()}` })
    ]));
    state.expenses.forEach(e => {
      root.appendChild(el("div", { className: "card between" }, [
        el("div", {}, [el("div", { className: "title", text: e.title }), el("div", { className: "muted", text: `${e.date || ""} ${e.paidBy ? "· " + e.paidBy : ""}` })]),
        el("strong", { text: `¥${(Number(e.amountJpy) || 0).toLocaleString()}` })
      ]));
    });
  }
}

function renderToolsTab(root, trip) {
  root.appendChild(el("div", { className: "segmented" }, [
    ["tools", "現地ツール"],
    ["journal", "旅ログ"]
  ].map(([k, lbl]) => el("button", {
    className: "seg-btn" + (state.toolsSub === k ? " active" : ""),
    text: lbl,
    onClick: () => { state.toolsSub = k; render(); }
  }))));

  if (state.toolsSub === "tools") {
    const bill = parseFloat(state.tipBill) || 0;
    const tip = bill * (state.tipPct / 100);
    const total = bill + tip;
    const per = total / Math.max(1, state.tipPeople);
    const rate = Number(trip.exchangeRateToJpy) || 155;

    const billIn = el("input", { className: "input", type: "number", inputmode: "decimal", value: state.tipBill, placeholder: "会計金額（USD）" });
    billIn.addEventListener("input", e => { state.tipBill = e.target.value; render(); });

    root.appendChild(el("div", { className: "card stack" }, [
      el("div", { className: "title", text: "米国チップ・割り勘計算" }),
      billIn,
      el("div", { className: "chips" }, [15, 18, 20, 22].map(p => el("button", {
        className: "chip" + (state.tipPct === p ? " active" : ""),
        text: `${p}%`,
        onClick: () => { state.tipPct = p; render(); }
      }))),
      el("div", { className: "between" }, [
        el("span", { className: "muted", text: `チップ $${tip.toFixed(2)} / 合計 $${total.toFixed(2)}` }),
        el("strong", { style: "color:var(--accent)", text: `1人 $${per.toFixed(2)} (約¥${Math.round(per * rate).toLocaleString()})` })
      ])
    ]));

    const phraseCard = el("div", { className: "card stack" }, [el("div", { className: "title", text: "英会話フレーズ（iPhone音声読み上げ）" })]);
    TRAVEL_ENGLISH_PHRASES.forEach(p => {
      phraseCard.appendChild(el("div", { className: "between", style: "border-top:1px solid var(--border);padding-top:8px" }, [
        el("div", { style: "flex:1" }, [
          el("span", { className: "badge", text: p.cat }),
          el("div", { style: "font-weight:700;margin-top:2px", text: p.ja }),
          el("div", { className: "muted", text: p.en })
        ]),
        el("button", {
          className: "btn btn-sm",
          text: "🔊 発音",
          onClick: () => {
            if (!window.speechSynthesis) return showToast("音声読み上げに未対応です");
            window.speechSynthesis.cancel();
            const u = new SpeechSynthesisUtterance(p.en);
            u.lang = "en-US";
            window.speechSynthesis.speak(u);
          }
        })
      ]));
    });
    root.appendChild(phraseCard);
  } else {
    const jTitle = el("input", { className: "input", placeholder: "今日のハイライト（例：カーズランド最高！）" });
    const jBody = el("textarea", { className: "textarea", placeholder: "感想や思い出メモ" });
    root.appendChild(el("div", { className: "card stack" }, [
      el("div", { className: "title", text: "旅ログを記録（リアルタイム同期）" }),
      jTitle, jBody,
      el("button", {
        className: "btn btn-primary btn-full",
        text: "思い出を保存",
        onClick: async () => {
          if (!jTitle.value.trim()) return showToast("タイトルを入力してください");
          await addJournalEntryDoc(db, trip.id, {
            date: new Date().toISOString().slice(0, 10),
            title: jTitle.value,
            rating: 5,
            mood: "AMAZING",
            content: jBody.value,
            authorName: state.user?.displayName || ""
          });
          jTitle.value = "";
          jBody.value = "";
          showToast("旅ログを保存しました");
        }
      })
    ]));
    state.journal.slice().sort((a, b) => (b.date || "").localeCompare(a.date || "")).forEach(j => {
      root.appendChild(el("div", { className: "card" }, [
        el("div", { className: "row" }, [el("span", { className: "badge badge-accent", text: j.date }), el("span", { text: "★".repeat(j.rating || 5) })]),
        el("div", { className: "title", text: j.title }),
        j.content ? el("div", { className: "muted", text: j.content }) : null
      ]));
    });
  }
}

function renderParksTab(root, trip) {
  const planMap = Object.fromEntries(state.parkPlans.map(p => [p.spotId, p.status]));
  root.appendChild(el("div", { className: "chips" }, [
    ["ALL", "3パークすべて"], ["DLR", "ディズニーランド"], ["DCA", "DCA"], ["USH", "ユニバーサル"]
  ].map(([k, lbl]) => el("button", {
    className: "chip" + (state.parkFilter === k ? " active" : ""),
    text: lbl,
    onClick: () => { state.parkFilter = k; render(); }
  }))));

  const spots = state.parkFilter === "ALL"
    ? CALIFORNIA_PARK_SPOTS
    : CALIFORNIA_PARK_SPOTS.filter(s => s.parkId === state.parkFilter);

  spots.forEach(s => {
    const cur = planMap[s.id] || "NONE";
    const badgeClass = cur === "MUST" ? "badge-must" : cur === "WANT" ? "badge-want" : cur === "DONE" ? "badge-done" : "";
    root.appendChild(el("div", { className: "card" }, [
      el("div", { className: "row" }, [
        el("span", { className: "badge badge-accent", text: CALIFORNIA_PARKS[s.parkId].shortLabel }),
        el("span", { className: "badge", text: s.land }),
        el("span", { className: "badge " + badgeClass, text: STATUS_LABEL[cur] })
      ]),
      el("div", { className: "title", text: s.titleJa }),
      el("div", { className: "muted", text: `${s.titleEn} · ${s.passTag}` }),
      el("div", { className: "row", style: "margin-top:8px" }, [
        el("button", {
          className: "btn btn-sm btn-primary",
          text: `ステータス変更 → ${STATUS_LABEL[STATUS_NEXT[cur]]}`,
          onClick: () => setParkPlanStatusDoc(db, trip.id, s, STATUS_NEXT[cur])
        }),
        el("a", { className: "btn btn-sm", href: appleMapsLink(s.titleEn, s.lat, s.lon), target: "_blank", text: "Appleマップ" })
      ])
    ]));
  });
}

function render() {
  if (!isFirebaseConfigured()) { renderSetupGuide(); return; }
  if (!state.authReady) return;
  if (!state.user) { renderAuthScreen(); return; }

  const trip = activeTrip();
  const headerRoot = document.getElementById("header-root");
  const appRoot = document.getElementById("app-root");
  const tabbar = document.getElementById("tabbar-root");
  headerRoot.innerHTML = "";
  appRoot.innerHTML = "";

  if (!trip) {
    tabbar.classList.add("hidden");
    const c = el("div", { className: "container" }, [
      el("div", { className: "between", style: "margin:16px 0" }, [
        el("h2", { style: "margin:0", text: "旅じたく（Web版）" }),
        el("button", { className: "btn btn-sm", text: "ログアウト", onClick: () => logoutUser(auth) })
      ]),
      renderJoinTripCard()
    ]);
    appRoot.appendChild(c);
    return;
  }

  document.documentElement.style.setProperty("--accent", THEME_COLORS[trip.themeColor] || "#0F7A7A");
  tabbar.classList.remove("hidden");
  document.querySelectorAll(".tab-btn").forEach(btn => btn.classList.toggle("active", btn.dataset.tab === state.tab));

  const tripSelect = el("select", { className: "pill", style: "max-width:55%" }, state.trips.map(t => {
    const opt = el("option", { value: t.id, text: t.title });
    if (t.id === trip.id) opt.selected = true;
    return opt;
  }));
  tripSelect.addEventListener("change", e => {
    state.activeTripId = e.target.value;
    state.selectedDate = null;
    subscribeTripDetails(state.activeTripId);
    render();
  });

  const presenceByUid = Object.fromEntries(
    state.memberPresence.map(p => [p.uid || p.id, p])
  );
  const memberUids = Array.isArray(trip.memberUids) ? trip.memberUids : [];
  const onlineCount = memberUids.filter(uid => uid === state.user?.uid || isPresenceActive(presenceByUid[uid])).length;
  const memberPills = memberUids.map(uid => {
    const p = presenceByUid[uid];
    const isMe = uid === state.user?.uid;
    const online = isMe || isPresenceActive(p);
    const name = (p?.displayName || trip.memberNames?.[uid] || (isMe ? (state.user?.displayName || state.user?.email?.split("@")[0] || "自分") : "メンバー"));
    const plat = p ? platformLabelJa(p.platform) : (isMe ? "Web" : "");
    return el("span", { className: "member-pill" + (online ? " is-online" : "") }, [
      el("span", { className: online ? "dot-online" : "dot-offline" }),
      el("span", { text: `${name}${isMe ? "(自分)" : ""}${plat ? "・" + plat : ""}` })
    ]);
  });

  headerRoot.appendChild(el("header", { className: "hero" }, [
    el("div", { className: "hero-top" }, [
      state.trips.length > 1 ? tripSelect : el("span", { className: "pill", text: "☁️ リアルタイム同期中" }),
      el("div", { className: "row", style: "gap:6px" }, [
        el("button", {
          className: "pill",
          text: "🔗 同行者リンク",
          onClick: () => {
            const url = buildCompanionSyncUrl(trip.inviteCode || "");
            copyTextSafe(url, "設定引き継ぎ済みの同行者リンクをコピーしました！");
          }
        }),
        el("button", {
          className: "pill",
          text: "ログアウト",
          onClick: async () => {
            stopPresenceHeartbeat(true);
            await logoutUser(auth);
          }
        })
      ])
    ]),
    el("h1", { text: trip.title }),
    el("div", { className: "hero-meta" }, [
      el("span", { text: "📍 " + trip.destination }),
      el("span", { text: `📅 ${formatShortDate(trip.startDate)} 〜 ${formatShortDate(trip.endDate)}` })
    ]),
    el("div", { className: "member-strip" }, [
      el("div", { className: "member-strip-head" }, [
        el("span", { text: `👥 共有 ${memberUids.length}名・オンライン ${onlineCount}名` }),
        state.user?.email ? el("span", { style: "opacity:0.85", text: `ログイン：${state.user.email}` }) : null
      ]),
      el("div", { className: "member-pills" }, memberPills)
    ])
  ]));

  const container = el("div", { className: "container" });
  if (initialInviteParam && !state.trips.some(t => t.inviteCode === initialInviteParam)) {
    container.appendChild(renderJoinTripCard());
  }
  if (state.tab === "packing") renderPackingTab(container, trip);
  else if (state.tab === "timeline") renderTimelineTab(container, trip);
  else if (state.tab === "manage") renderManageTab(container, trip);
  else if (state.tab === "tools") renderToolsTab(container, trip);
  else renderParksTab(container, trip);
  appRoot.appendChild(container);
}

document.querySelectorAll(".tab-btn").forEach(btn => {
  btn.addEventListener("click", () => {
    state.tab = btn.dataset.tab;
    window.scrollTo({ top: 0, behavior: "smooth" });
    render();
  });
});

function bootFirebase() {
  if (!isFirebaseConfigured()) {
    renderSetupGuide();
    return;
  }
  const client = initFirebaseClient();
  auth = client.auth;
  db = client.db;
  consumeRedirectIfAny(auth);
  if (unsubAuth) { unsubAuth(); unsubAuth = null; }
  unsubAuth = watchAuth(auth, user => {
    state.user = user;
    state.authReady = true;
    if (unsubTrips) { unsubTrips(); unsubTrips = null; }
    unsubSubs.forEach(fn => fn && fn());
    unsubSubs = [];
    if (user) {
      unsubTrips = watchUserTrips(db, user.uid, trips => {
        state.trips = trips;
        const nextId = state.activeTripId && trips.some(t => t.id === state.activeTripId)
          ? state.activeTripId : (trips[0]?.id || null);
        if (nextId !== state.activeTripId) {
          state.activeTripId = nextId;
          subscribeTripDetails(nextId);
        }
        render();
      }, err => showToast("同期エラー: " + err.message));
    }
    render();
  });
}

document.addEventListener("visibilitychange", () => {
  if (!activePresenceTripId || !db || !state.user) return;
  upsertMemberPresenceDoc(db, activePresenceTripId, state.user, document.visibilityState === "visible").catch(() => {});
});
window.addEventListener("pagehide", () => {
  if (activePresenceTripId && db && state.user) {
    upsertMemberPresenceDoc(db, activePresenceTripId, state.user, false).catch(() => {});
  }
});

const appliedFromHash = consumeConfigFromUrlHash();
if (appliedFromHash) {
  showToast("接続設定を自動読み込みしました");
}
bootFirebase();
