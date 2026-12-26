/**
 * 旅じたく Web版（iPhone対応 PWA）Firebase 接続設定
 *
 * Android版「旅じたく」とまったく同じ Firestore データベースにリアルタイム同期します。
 * ここに直接 apiKey / appId を記入して公開することもできますが、
 * 空欄（プレースホルダー）のまま公開した場合でも、Web版初回アクセス時の
 * ブラウザ内セットアップウィザードから貼り付けて即座に接続できます。
 */
export const FIREBASE_WEB_CONFIG = {
  apiKey: "YOUR_FIREBASE_WEB_API_KEY",
  authDomain: "gen-lang-client-0967786542.firebaseapp.com",
  projectId: "gen-lang-client-0967786542",
  storageBucket: "gen-lang-client-0967786542.firebasestorage.app",
  messagingSenderId: "493312068260",
  appId: "YOUR_FIREBASE_WEB_APP_ID"
};

/** Android版と共通の名前付き Firestore データベースID */
export const FIRESTORE_DATABASE_ID = "ai-studio-android-6e7bf537-e4ed-4044-aed9-a732ac5a8217";

const STORAGE_KEY = "tabijitaku_firebase_web_cfg_v1";

function isValidValue(val) {
  return typeof val === "string" && val.trim().length > 10 && !val.trim().startsWith("YOUR_");
}

function encodeBase64Url(obj) {
  const json = JSON.stringify(obj);
  const bytes = new TextEncoder().encode(json);
  let bin = "";
  bytes.forEach(b => { bin += String.fromCharCode(b); });
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function decodeBase64Url(raw) {
  const padded = raw.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((raw.length + 3) % 4);
  const bin = atob(padded);
  const bytes = Uint8Array.from(bin, ch => ch.charCodeAt(0));
  return JSON.parse(new TextDecoder().decode(bytes));
}

export function consumeConfigFromUrlHash() {
  try {
    const hash = window.location.hash || "";
    const match = hash.match(/cfg=([A-Za-z0-9_-]+)/);
    if (!match) return false;
    const parsed = decodeBase64Url(match[1]);
    if (isValidValue(parsed?.apiKey) && isValidValue(parsed?.appId)) {
      saveRuntimeFirebaseConfig({
        apiKey: parsed.apiKey.trim(),
        appId: parsed.appId.trim()
      });
      const cleanUrl = window.location.pathname + window.location.search;
      window.history.replaceState(null, "", cleanUrl);
      return true;
    }
  } catch (_) {
    // Ignore malformed hash payloads safely.
  }
  return false;
}

export function loadRuntimeFirebaseConfig() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (isValidValue(parsed?.apiKey) && isValidValue(parsed?.appId)) {
      return {
        apiKey: parsed.apiKey.trim(),
        appId: parsed.appId.trim()
      };
    }
  } catch (_) {}
  return null;
}

export function saveRuntimeFirebaseConfig({ apiKey, appId }) {
  const cleanApiKey = String(apiKey || "").trim();
  const cleanAppId = String(appId || "").trim();
  if (!isValidValue(cleanApiKey) || !isValidValue(cleanAppId)) {
    throw new Error("apiKey と appId を正しく入力してください。");
  }
  window.localStorage.setItem(
    STORAGE_KEY,
    JSON.stringify({ apiKey: cleanApiKey, appId: cleanAppId })
  );
}

export function clearRuntimeFirebaseConfig() {
  try {
    window.localStorage.removeItem(STORAGE_KEY);
  } catch (_) {}
}

export function getEffectiveFirebaseConfig() {
  const runtime = loadRuntimeFirebaseConfig();
  return {
    ...FIREBASE_WEB_CONFIG,
    apiKey: runtime?.apiKey || FIREBASE_WEB_CONFIG.apiKey,
    appId: runtime?.appId || FIREBASE_WEB_CONFIG.appId
  };
}

export function hasEffectiveFirebaseConfig() {
  const cfg = getEffectiveFirebaseConfig();
  return isValidValue(cfg.apiKey) && isValidValue(cfg.appId);
}

export function extractFirebaseKeysFromSnippet(snippet) {
  const text = String(snippet || "");
  const apiKeyMatch = text.match(/apiKey\s*[:=]\s*["']([^"']+)["']/) || text.match(/(AIza[0-9A-Za-z_-]{20,})/);
  const appIdMatch = text.match(/appId\s*[:=]\s*["']([^"']+)["']/) || text.match(/(1:[0-9]+:web:[0-9a-fA-F]+)/);
  return {
    apiKey: apiKeyMatch ? apiKeyMatch[1].trim() : "",
    appId: appIdMatch ? appIdMatch[1].trim() : ""
  };
}

export function buildCompanionSyncUrl(inviteCode) {
  const cfg = getEffectiveFirebaseConfig();
  const base = window.location.origin + window.location.pathname;
  const query = inviteCode ? `?invite=${encodeURIComponent(inviteCode)}` : "";
  if (isValidValue(cfg.apiKey) && isValidValue(cfg.appId)) {
    const hash = `#cfg=${encodeBase64Url({ apiKey: cfg.apiKey, appId: cfg.appId })}`;
    return `${base}${query}${hash}`;
  }
  return `${base}${query}`;
}
