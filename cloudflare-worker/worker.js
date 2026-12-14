/**
 * QR GAME API — versão definitiva (v1.3.0)
 * Autenticação: ECDSA P-256 + SHA-256 (Android API 24+)
 * Escopo: identificação de jogadores e sistema de indicações.
 * Não calcula saldos, cashback, recompensas, níveis, conquistas ou compras.
 *
 * v1.3.0 — adiciona POST /v1/users/delete (exclusão integral de conta).
 *          Nenhum endpoint, campo ou regra existente foi removido ou alterado.
 */

import { DurableObject } from "cloudflare:workers";

const SERVICE = "QR Game API";
const API_VERSION = "1.3.0";
const SCHEMA_VERSION = 2;
const AUTH_ALG = "ECDSA P-256 / SHA-256";

const REPO = "dietasmilenares/json";
const BRANCH = "main";
const DEFAULT_REGISTRY_PATH = "qr-game/registry.json";
const GH_API = "https://api.github.com";

const MAX_BODY_BYTES = 8192;
const TS_WINDOW_SEC = 300;
const NONCE_TTL_SEC = 900;
const IDEMPOTENCY_TTL_SEC = 86400;
const LOCK_TTL_MS = 10000;
const LOCK_WAIT_MS = 2500;
const MAX_WRITE_ATTEMPTS = 10;

const TOMBSTONE_DOMAIN = "tombstone|v1|";

const enc = new TextEncoder();

class ApiError extends Error {
  constructor(status, code, message, details) {
    super(message || code);
    this.status = status;
    this.code = code;
    this.details = details || null;
  }
}

function b64urlEncode(buf) {
  const b = new Uint8Array(buf);
  let s = "";
  for (let i = 0; i < b.length; i += 0x8000) {
    s += String.fromCharCode.apply(null, b.subarray(i, i + 0x8000));
  }
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function b64urlDecode(str) {
  if (typeof str !== "string" || str.length === 0 || !/^[A-Za-z0-9_-]+$/.test(str)) {
    throw new ApiError(400, "INVALID_BASE64URL", "Valor base64url inválido.");
  }
  let s = str.replace(/-/g, "+").replace(/_/g, "/");
  while (s.length % 4 !== 0) s += "=";
  let bin;
  try {
    bin = atob(s);
  } catch {
    throw new ApiError(400, "INVALID_BASE64URL", "Valor base64url inválido.");
  }
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

function toBase64Utf8(str) {
  const bytes = enc.encode(str);
  let s = "";
  for (let i = 0; i < bytes.length; i += 0x8000) {
    s += String.fromCharCode.apply(null, bytes.subarray(i, i + 0x8000));
  }
  return btoa(s);
}

function fromBase64Utf8(b64) {
  const bin = atob(String(b64).replace(/\s/g, ""));
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return new TextDecoder().decode(bytes);
}

async function sha256Hex(str) {
  const d = await crypto.subtle.digest("SHA-256", enc.encode(str));
  return [...new Uint8Array(d)].map((x) => x.toString(16).padStart(2, "0")).join("");
}

async function hmacSha256Hex(secret, msg) {
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(String(secret)),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", key, enc.encode(msg));
  return [...new Uint8Array(sig)].map((x) => x.toString(16).padStart(2, "0")).join("");
}

function nowSec() {
  return Math.floor(Date.now() / 1000);
}

function nowIso() {
  return new Date().toISOString();
}

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers":
    "Content-Type, X-QR-Id, X-QR-Timestamp, X-QR-Nonce, X-QR-Signature, Idempotency-Key",
  "Access-Control-Max-Age": "86400",
};

function ok(data, status, requestId) {
  return Response.json(
    { ok: true, data: data, request_id: requestId || crypto.randomUUID() },
    { status: status || 200, headers: Object.assign({ "Cache-Control": "no-store" }, CORS) }
  );
}

function fail(err, requestId) {
  const status = err instanceof ApiError ? err.status : 500;
  const code = err instanceof ApiError ? err.code : "INTERNAL_ERROR";
  const message =
    err instanceof ApiError ? err.message : "Erro interno. Nenhum detalhe sensível é exposto.";
  const body = {
    ok: false,
    error: { code: code, message: message },
    request_id: requestId || crypto.randomUUID(),
  };
  if (err instanceof ApiError && err.details) body.error.details = err.details;
  return Response.json(body, {
    status: status,
    headers: Object.assign({ "Cache-Control": "no-store" }, CORS),
  });
}

const ID_RE = /^[0-9]{4,8}$/;
const NONCE_RE = /^[A-Za-z0-9_-]{16,64}$/;
const IDEM_RE = /^[A-Za-z0-9._:-]{8,128}$/;

function assertId(value, field) {
  if (typeof value !== "string") {
    throw new ApiError(400, "INVALID_ID_TYPE", field + " deve ser string (preserva zeros à esquerda).");
  }
  if (!ID_RE.test(value)) {
    throw new ApiError(400, "INVALID_ID_FORMAT", field + " deve conter de 4 a 8 dígitos numéricos.");
  }
  return value;
}

function assertPublicKey(value) {
  if (typeof value !== "string") {
    throw new ApiError(400, "INVALID_PUBLIC_KEY", "public_key deve ser string base64url.");
  }
  const raw = b64urlDecode(value);
  if (raw.length !== 65 || raw[0] !== 0x04) {
    throw new ApiError(
      400,
      "INVALID_PUBLIC_KEY",
      "public_key deve ser ponto P-256 não comprimido (65 bytes, prefixo 0x04) em base64url."
    );
  }
  return value;
}

function assertJsonContentType(request) {
  const ct = request.headers.get("content-type") || "";
  if (!ct.toLowerCase().includes("application/json")) {
    throw new ApiError(415, "UNSUPPORTED_MEDIA_TYPE", "Content-Type deve ser application/json.");
  }
}

function parseJsonBody(text) {
  if (typeof text !== "string") {
    throw new ApiError(400, "INVALID_BODY", "Corpo ausente.");
  }
  if (text.length > MAX_BODY_BYTES) {
    throw new ApiError(413, "PAYLOAD_TOO_LARGE", "Corpo máximo de " + MAX_BODY_BYTES + " bytes.");
  }
  if (!text.trim()) return {};
  let parsed;
  try {
    parsed = JSON.parse(text);
  } catch {
    throw new ApiError(400, "INVALID_JSON", "Corpo JSON inválido.");
  }
  if (parsed === null || typeof parsed !== "object" || Array.isArray(parsed)) {
    throw new ApiError(400, "INVALID_BODY", "Corpo deve ser um objeto JSON.");
  }
  return parsed;
}

async function readJsonBody(request) {
  assertJsonContentType(request);
  return parseJsonBody(await request.text());
}

function canonicalString(method, path, timestamp, nonce, bodyHash) {
  return "QRGAME-V1\n" + method + "\n" + path + "\n" + timestamp + "\n" + nonce + "\n" + bodyHash;
}

function derToP1363(der) {
  let i = 0;
  if (der.length < 8 || der[i++] !== 0x30) return null;
  let lb = der[i++];
  if (lb & 0x80) {
    const n = lb & 0x7f;
    if (n < 1 || n > 2) return null;
    let len = 0;
    for (let k = 0; k < n; k++) len = (len << 8) | der[i++];
    lb = len;
  }
  if (der[i++] !== 0x02) return null;
  const rLen = der[i++];
  const r = der.subarray(i, i + rLen);
  i += rLen;
  if (der[i++] !== 0x02) return null;
  const sLen = der[i++];
  const s = der.subarray(i, i + sLen);
  const out = new Uint8Array(64);
  const put = (v0, off) => {
    let v = v0;
    while (v.length > 32 && v[0] === 0) v = v.subarray(1);
    if (v.length > 32) return false;
    out.set(v, off + (32 - v.length));
    return true;
  };
  if (!put(r, 0) || !put(s, 32)) return null;
  return out;
}

function normalizeSignature(sig) {
  if (sig.length === 64) return sig;
  if (sig.length > 64 && sig.length <= 72) return derToP1363(sig);
  return null;
}

async function verifySignature(publicKeyB64url, message, signatureB64url) {
  let raw, sig;
  try {
    raw = b64urlDecode(publicKeyB64url);
    sig = b64urlDecode(signatureB64url);
  } catch {
    return false;
  }
  if (raw.length !== 65 || raw[0] !== 0x04) return false;
  const norm = normalizeSignature(sig);
  if (!norm) return false;
  try {
    const key = await crypto.subtle.importKey(
      "raw",
      raw,
      { name: "ECDSA", namedCurve: "P-256" },
      false,
      ["verify"]
    );
    return await crypto.subtle.verify({ name: "ECDSA", hash: "SHA-256" }, key, norm, enc.encode(message));
  } catch {
    return false;
  }
}

function authHeaders(request) {
  return {
    id: request.headers.get("x-qr-id"),
    timestamp: request.headers.get("x-qr-timestamp"),
    nonce: request.headers.get("x-qr-nonce"),
    signature: request.headers.get("x-qr-signature"),
  };
}

function assertAuthHeadersPresent(h) {
  if (!h.timestamp || !h.nonce || !h.signature) {
    throw new ApiError(
      401,
      "AUTH_HEADERS_MISSING",
      "Cabeçalhos X-QR-Timestamp, X-QR-Nonce e X-QR-Signature são obrigatórios."
    );
  }
  if (!NONCE_RE.test(h.nonce)) {
    throw new ApiError(400, "INVALID_NONCE", "X-QR-Nonce deve ter 16 a 64 caracteres base64url.");
  }
  const ts = Number(h.timestamp);
  if (!Number.isInteger(ts)) {
    throw new ApiError(400, "INVALID_TIMESTAMP", "X-QR-Timestamp deve ser inteiro (unix seconds).");
  }
  const drift = Math.abs(nowSec() - ts);
  if (drift > TS_WINDOW_SEC) {
    throw new ApiError(401, "TIMESTAMP_OUT_OF_WINDOW", "Requisição fora da janela de tempo permitida.", {
      window_seconds: TS_WINDOW_SEC,
      server_time: nowSec(),
    });
  }
  return ts;
}

export class RegistryState extends DurableObject {
  async ping() {
    return { ok: true };
  }

  async rateLimit(bucket, limit, windowSec) {
    const now = nowSec();
    const w = Math.floor(now / windowSec) * windowSec;
    const key = "rl:" + bucket + ":" + w;
    const cur = (await this.ctx.storage.get(key)) || 0;
    const count = cur + 1;
    await this.ctx.storage.put(key, count);
    if (Math.random() < 0.02) {
      const all = await this.ctx.storage.list({ prefix: "rl:" });
      const stale = [];
      for (const [k] of all) {
        const ws = Number(k.split(":").pop());
        if (Number.isFinite(ws) && ws + windowSec * 3 < now) stale.push(k);
      }
      if (stale.length) await this.ctx.storage.delete(stale);
    }
    return { allowed: count <= limit, count: count, limit: limit, reset: w + windowSec };
  }

  async consumeNonce(keyHash, nonce, ttl) {
    const key = "n:" + keyHash + ":" + nonce;
    const existing = await this.ctx.storage.get(key);
    if (existing) return false;
    await this.ctx.storage.put(key, nowSec() + ttl);
    if (Math.random() < 0.05) {
      const all = await this.ctx.storage.list({ prefix: "n:" });
      const now = nowSec();
      const stale = [];
      for (const [k, v] of all) if (typeof v === "number" && v < now) stale.push(k);
      if (stale.length) await this.ctx.storage.delete(stale);
    }
    return true;
  }

  async idemGet(key) {
    return (await this.ctx.storage.get("i:" + key)) || null;
  }

  async idemPut(key, value) {
    await this.ctx.storage.put("i:" + key, value);
    if (Math.random() < 0.05) {
      const all = await this.ctx.storage.list({ prefix: "i:" });
      const cutoff = nowSec() - IDEMPOTENCY_TTL_SEC;
      const stale = [];
      for (const [k, v] of all) {
        if (v && typeof v.createdAt === "number" && v.createdAt < cutoff) stale.push(k);
      }
      if (stale.length) await this.ctx.storage.delete(stale);
    }
  }

  async acquireLock(name, ttlMs) {
    const now = Date.now();
    const key = "l:" + name;
    const cur = (await this.ctx.storage.get(key)) || 0;
    if (cur > now) return false;
    await this.ctx.storage.put(key, now + ttlMs);
    return true;
  }

  async releaseLock(name) {
    await this.ctx.storage.put("l:" + name, 0);
  }

  /* ---- v1.3.0: tombstones de exclusão de conta (fonte autoritativa) ---- */

  async tombstonePut(idHash, record) {
    await this.ctx.storage.put("d:" + idHash, record);
    return true;
  }

  async tombstoneGet(idHash) {
    return (await this.ctx.storage.get("d:" + idHash)) || null;
  }

  async tombstoneDelete(idHash) {
    await this.ctx.storage.delete("d:" + idHash);
    return true;
  }

  async purgeNonces(keyHash) {
    const all = await this.ctx.storage.list({ prefix: "n:" + keyHash + ":" });
    const keys = [...all.keys()];
    if (keys.length) await this.ctx.storage.delete(keys);
    return keys.length;
  }
}

function stateStub(env) {
  return env.RG_STATE.get(env.RG_STATE.idFromName("global"));
}

async function rateLimit(env, bucket, limit, windowSec) {
  try {
    return await stateStub(env).rateLimit(bucket, limit, windowSec);
  } catch {
    return { allowed: true, count: 0, limit: limit, reset: nowSec() + windowSec };
  }
}

async function enforceRateLimit(env, bucket, limit, windowSec) {
  const r = await rateLimit(env, bucket, limit, windowSec);
  if (!r.allowed) {
    throw new ApiError(429, "RATE_LIMITED", "Muitas requisições. Tente novamente mais tarde.", {
      limit: r.limit,
      window_seconds: windowSec,
      retry_after: Math.max(1, r.reset - nowSec()),
    });
  }
}

async function consumeNonce(env, keyHash, nonce) {
  let fresh;
  try {
    fresh = await stateStub(env).consumeNonce(keyHash, nonce, NONCE_TTL_SEC);
  } catch {
    throw new ApiError(503, "STATE_UNAVAILABLE", "Serviço de proteção anti-replay indisponível.");
  }
  if (!fresh) {
    throw new ApiError(401, "REPLAY_DETECTED", "Nonce já utilizado. Requisição rejeitada.");
  }
  return true;
}

async function idempotencyLookup(env, key, reqHash) {
  let row = null;
  try {
    row = await stateStub(env).idemGet(key);
  } catch {
    return null;
  }
  if (!row) return null;
  if (row.reqHash !== reqHash) {
    throw new ApiError(
      409,
      "IDEMPOTENCY_KEY_REUSED",
      "Idempotency-Key já utilizada com um corpo diferente."
    );
  }
  return { status: row.status, body: row.body };
}

async function idempotencyStore(env, key, reqHash, status, body) {
  try {
    await stateStub(env).idemPut(key, { reqHash: reqHash, status: status, body: body, createdAt: nowSec() });
  } catch {
    /* noop */
  }
}

async function acquireLock(env, name) {
  const deadline = Date.now() + LOCK_WAIT_MS;
  for (;;) {
    try {
      if (await stateStub(env).acquireLock(name, LOCK_TTL_MS)) return true;
    } catch {
      return false;
    }
    if (Date.now() > deadline) return false;
    await new Promise((r) => setTimeout(r, 50 + Math.floor(Math.random() * 70)));
  }
}

async function releaseLock(env, name) {
  try {
    await stateStub(env).releaseLock(name);
  } catch {
    /* noop */
  }
}

/* ---- v1.3.0: helpers de tombstone ---- */

async function tombstoneIdHash(env, id) {
  return await hmacSha256Hex(env.TOMBSTONE_PEPPER || env.GITHUB_TOKEN || "qr-game", TOMBSTONE_DOMAIN + id);
}

async function tombstoneGet(env, idHash) {
  try {
    return await stateStub(env).tombstoneGet(idHash);
  } catch {
    throw new ApiError(503, "STATE_UNAVAILABLE", "Armazenamento de estado indisponível.");
  }
}

async function tombstonePut(env, idHash, record) {
  try {
    return await stateStub(env).tombstonePut(idHash, record);
  } catch {
    throw new ApiError(503, "STATE_UNAVAILABLE", "Armazenamento de estado indisponível.");
  }
}

async function purgeUserEphemera(env, keyHash) {
  try {
    return await stateStub(env).purgeNonces(keyHash);
  } catch {
    return 0;
  }
}

function ghHeaders(env) {
  return {
    Authorization: "Bearer " + env.GITHUB_TOKEN,
    "User-Agent": "QR-Game-Worker",
    Accept: "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "Content-Type": "application/json",
  };
}

function registryPath(env) {
  return env.REGISTRY_PATH || DEFAULT_REGISTRY_PATH;
}

async function ghReadFile(env, path) {
  const res = await fetch(GH_API + "/repos/" + REPO + "/contents/" + path + "?ref=" + BRANCH, {
    headers: ghHeaders(env),
  });
  if (res.status === 404) return { exists: false, sha: null, data: null };
  if (!res.ok) {
    throw new ApiError(502, "GITHUB_READ_FAILED", "Falha ao ler arquivo no GitHub.", {
      github_status: res.status,
      path: path,
    });
  }
  const j = await res.json();
  if (j.encoding !== "base64" || typeof j.content !== "string") {
    throw new ApiError(502, "GITHUB_READ_UNSUPPORTED", "Formato de conteúdo do GitHub não suportado.");
  }
  let data = null;
  try {
    data = JSON.parse(fromBase64Utf8(j.content));
  } catch {
    throw new ApiError(502, "REGISTRY_CORRUPT", "O arquivo remoto não é um JSON válido.");
  }
  return { exists: true, sha: j.sha, data: data };
}

async function ghWriteFile(env, path, data, sha, message) {
  const body = {
    message: message,
    branch: BRANCH,
    content: toBase64Utf8(JSON.stringify(data, null, 2) + "\n"),
  };
  if (sha) body.sha = sha;
  const res = await fetch(GH_API + "/repos/" + REPO + "/contents/" + path, {
    method: "PUT",
    headers: ghHeaders(env),
    body: JSON.stringify(body),
  });
  if (res.status === 409 || res.status === 422) return { conflict: true };
  if (!res.ok) {
    throw new ApiError(502, "GITHUB_WRITE_FAILED", "Falha ao gravar arquivo no GitHub.", {
      github_status: res.status,
      path: path,
    });
  }
  const j = await res.json();
  return { conflict: false, commit: (j.commit && j.commit.sha) || null };
}

async function ghReadRegistry(env) {
  const r = await ghReadFile(env, registryPath(env));
  if (!r.exists) {
    return {
      exists: false,
      sha: null,
      data: { version: SCHEMA_VERSION, users: [], referrals: [], deleted_users: [] },
    };
  }
  return { exists: true, sha: r.sha, data: normalizeRegistry(r.data) };
}

function normalizeRegistry(data) {
  const reg = data && typeof data === "object" && !Array.isArray(data) ? data : {};
  if (!Array.isArray(reg.users)) reg.users = [];
  if (!Array.isArray(reg.referrals)) reg.referrals = [];
  if (!Array.isArray(reg.deleted_users)) reg.deleted_users = [];
  if (typeof reg.version !== "number") reg.version = SCHEMA_VERSION;
  return reg;
}

function findUser(reg, id) {
  return reg.users.find((u) => u && String(u.id) === id) || null;
}

function publicUser(u) {
  return {
    id: String(u.id),
    created_at: u.created_at || null,
    referred_by: u.referred_by || null,
    has_public_key: typeof u.public_key === "string" && u.public_key.length > 0,
  };
}

function referralEvent(r, viewerId) {
  return {
    event_id: r.event_id,
    type: "referral.created",
    role: r.referrer_id === viewerId ? "referrer" : "referee",
    referrer_id: r.referrer_id,
    referee_id: r.referee_id,
    created_at: r.created_at,
  };
}

async function mutateRegistry(env, mutator, commitMessage) {
  const lockName = "registry:" + registryPath(env);
  const locked = await acquireLock(env, lockName);
  try {
    let lastErr = null;
    for (let attempt = 0; attempt < MAX_WRITE_ATTEMPTS; attempt++) {
      const current = await ghReadRegistry(env);
      const reg = normalizeRegistry(current.data);
      const result = mutator(reg);
      if (result && result.noop) return result.value;

      reg.version = SCHEMA_VERSION;
      reg.updated_at = new Date().toISOString();

      const write = await ghWriteFile(env, registryPath(env), reg, current.sha, commitMessage);
      if (write.conflict) {
        lastErr = new ApiError(409, "REGISTRY_CONFLICT", "Conflito de escrita concorrente.");
        await new Promise((r) => setTimeout(r, 60 + attempt * 90 + Math.floor(Math.random() * 60)));
        continue;
      }
      return Object.assign({}, result.value, { commit: write.commit });
    }
    throw lastErr || new ApiError(409, "REGISTRY_CONFLICT", "Não foi possível gravar o registro.");
  } finally {
    if (locked) await releaseLock(env, lockName);
  }
}

async function handleRoot(env) {
  return ok({
    service: SERVICE,
    api_version: API_VERSION,
    schema_version: SCHEMA_VERSION,
    status: "online",
    auth: AUTH_ALG,
    auth_headers: ["X-QR-Id", "X-QR-Timestamp", "X-QR-Nonce", "X-QR-Signature"],
    public_key_format: "P-256 uncompressed point, 65 bytes (0x04||X||Y), base64url",
    signature_format: "P1363 (r||s, 64 bytes) ou DER, base64url",
    scope: "identificação de jogadores e indicações",
    out_of_scope: ["saldos", "cashback", "recompensas", "níveis", "conquistas", "compras"],
    endpoints: [
      { method: "GET", path: "/" },
      { method: "GET", path: "/v1/health" },
      { method: "POST", path: "/v1/users/check" },
      { method: "POST", path: "/v1/users/register" },
      { method: "POST", path: "/v1/users/delete" },
      { method: "POST", path: "/v1/referrals/validate" },
      { method: "POST", path: "/v1/referrals/sync" },
      { method: "POST", path: "/v1/auth/verify" },
      { method: "POST", path: "/v1/auth/rotate-key" },
    ],
    server_time: nowSec(),
  });
}

async function handleHealth(env) {
  const out = {
    status: "ok",
    service: SERVICE,
    api_version: API_VERSION,
    schema_version: SCHEMA_VERSION,
    auth: AUTH_ALG,
    server_time: nowSec(),
    github: { reachable: false },
    storage: { durable_object: false },
    registry: null,
  };
  try {
    await stateStub(env).ping();
    out.storage.durable_object = true;
  } catch {
    out.storage.durable_object = false;
  }
  try {
    const raw = await ghReadFile(env, registryPath(env));
    const reg = normalizeRegistry(raw.data);
    out.github.reachable = true;
    out.registry = {
      path: registryPath(env),
      file_exists: raw.exists,
      version: reg.version,
      users: reg.users.length,
      referrals: reg.referrals.length,
      deleted_users: reg.deleted_users.length,
      updated_at: reg.updated_at || null,
      user_fields: [...new Set(reg.users.flatMap((u) => (u && typeof u === "object" ? Object.keys(u) : [])))],
    };
  } catch (e) {
    out.status = "degraded";
    out.github.error = e instanceof ApiError ? e.code : "GITHUB_UNREACHABLE";
  }
  if (!out.storage.durable_object) out.status = "degraded";
  return ok(out, out.status === "ok" ? 200 : 503);
}

async function handleUsersCheck(env, request) {
  const body = await readJsonBody(request);
  const id = assertId(body.id, "id");
  const r = await ghReadRegistry(env);
  const reg = normalizeRegistry(r.data);
  const user = findUser(reg, id);
  return ok({
    id: id,
    valid_format: true,
    available: !user,
    registered: !!user,
    reason: user ? "ID_ALREADY_REGISTERED" : "ID_AVAILABLE",
    server_time: nowSec(),
  });
}

async function handleReferralsValidate(env, request) {
  const body = await readJsonBody(request);
  const id = assertId(body.id, "id");
  const referredBy = assertId(body.referred_by, "referred_by");

  if (id === referredBy) {
    return ok({
      valid: false,
      reason: "SELF_REFERRAL",
      message: "Um jogador não pode indicar a si mesmo.",
    });
  }

  const r = await ghReadRegistry(env);
  const reg = normalizeRegistry(r.data);
  const referee = findUser(reg, id);
  const referrer = findUser(reg, referredBy);

  if (referee) {
    return ok({
      valid: false,
      reason: "ID_ALREADY_REGISTERED",
      message: "O ID do indicado já está registrado.",
      referrer_exists: !!referrer,
    });
  }
  if (!referrer) {
    return ok({
      valid: false,
      reason: "REFERRER_NOT_FOUND",
      message: "O ID do indicador não existe.",
      referrer_exists: false,
    });
  }
  const alreadyReferred = reg.referrals.some((x) => x && x.referee_id === id);
  if (alreadyReferred) {
    return ok({
      valid: false,
      reason: "REFERRAL_ALREADY_EXISTS",
      message: "Já existe uma indicação para este ID.",
      referrer_exists: true,
    });
  }
  return ok({
    valid: true,
    reason: "OK",
    referrer_exists: true,
    referrer: publicUser(referrer),
  });
}

async function handleUsersRegister(env, request, rawBody) {
  const body = parseJsonBody(rawBody);
  const id = assertId(body.id, "id");
  const publicKey = assertPublicKey(body.public_key);
  const referredBy =
    body.referred_by === undefined || body.referred_by === null
      ? null
      : assertId(body.referred_by, "referred_by");

  const h = authHeaders(request);
  const ts = assertAuthHeadersPresent(h);

  const bodyHash = await sha256Hex(rawBody);
  const message = canonicalString("POST", "/v1/users/register", ts, h.nonce, bodyHash);
  const valid = await verifySignature(publicKey, message, h.signature);
  if (!valid) {
    throw new ApiError(401, "INVALID_SIGNATURE", "Assinatura inválida para a chave pública informada.");
  }

  const keyHash = await sha256Hex(publicKey);
  await consumeNonce(env, keyHash, h.nonce);

  if (referredBy && referredBy === id) {
    throw new ApiError(400, "SELF_REFERRAL", "Um jogador não pode indicar a si mesmo.");
  }

  /* v1.3.0: impede reutilização de credenciais de conta excluída. */
  const tomb = await tombstoneGet(env, await tombstoneIdHash(env, id));
  if (tomb && tomb.key_hash === keyHash) {
    throw new ApiError(
      409,
      "ID_TOMBSTONED",
      "Este ID foi excluído. O cadastro exige uma nova chave pública."
    );
  }

  const result = await mutateRegistry(
    env,
    (reg) => {
      if (findUser(reg, id)) {
        throw new ApiError(409, "ID_ALREADY_REGISTERED", "Este ID já está registrado.");
      }
      let referrer = null;
      if (referredBy) {
        referrer = findUser(reg, referredBy);
        if (!referrer) {
          throw new ApiError(400, "REFERRER_NOT_FOUND", "O ID do indicador não existe.");
        }
        if (reg.referrals.some((x) => x && x.referee_id === id)) {
          throw new ApiError(409, "REFERRAL_ALREADY_EXISTS", "Já existe uma indicação para este ID.");
        }
      }

      const createdAt = new Date().toISOString();
      const user = { id: id, public_key: publicKey, created_at: createdAt, referred_by: referredBy };
      reg.users.push(user);

      let referral = null;
      if (referrer) {
        referral = {
          event_id: crypto.randomUUID(),
          referrer_id: referredBy,
          referee_id: id,
          created_at: createdAt,
        };
        reg.referrals.push(referral);
      }
      return { value: { user: publicUser(user), referral: referral } };
    },
    "feat(qr-game): registrar jogador " + id + (referredBy ? " (indicado por " + referredBy + ")" : "")
  );

  return ok(
    {
      user: result.user,
      referral: result.referral
        ? {
            event_id: result.referral.event_id,
            referrer_id: result.referral.referrer_id,
            referee_id: result.referral.referee_id,
            created_at: result.referral.created_at,
          }
        : null,
      commit: result.commit || null,
      server_time: nowSec(),
    },
    201
  );
}

async function authenticate(env, request, rawBody) {
  const h = authHeaders(request);
  const ts = assertAuthHeadersPresent(h);
  if (!h.id) {
    throw new ApiError(401, "AUTH_ID_MISSING", "Cabeçalho X-QR-Id é obrigatório.");
  }
  const id = assertId(h.id, "X-QR-Id");

  const r = await ghReadRegistry(env);
  const reg = normalizeRegistry(r.data);
  const user = findUser(reg, id);
  if (!user) throw new ApiError(401, "USER_NOT_FOUND", "ID não registrado.");
  if (typeof user.public_key !== "string" || !user.public_key) {
    throw new ApiError(403, "LEGACY_USER_NO_KEY", "Registro legado sem chave pública. Requer migração.");
  }

  const bodyHash = await sha256Hex(rawBody);
  const path = new URL(request.url).pathname;
  const message = canonicalString(request.method, path, ts, h.nonce, bodyHash);
  const valid = await verifySignature(user.public_key, message, h.signature);
  if (!valid) throw new ApiError(401, "INVALID_SIGNATURE", "Assinatura inválida.");

  const keyHash = await sha256Hex(user.public_key);

  /* v1.3.0: tombstone revoga credenciais mesmo se um backup antigo
     reintroduzir o registro do titular no arquivo do GitHub. */
  const tomb = await tombstoneGet(env, await tombstoneIdHash(env, id));
  if (tomb && tomb.key_hash === keyHash) {
    throw new ApiError(401, "ACCOUNT_DELETED", "Conta excluída. Credenciais revogadas.");
  }

  await consumeNonce(env, keyHash, h.nonce);
  return { user: user, reg: reg };
}

async function handleReferralsSync(env, request, rawBody) {
  const auth = await authenticate(env, request, rawBody);
  const user = auth.user;
  const reg = auth.reg;
  let body = {};
  if (rawBody && rawBody.trim()) {
    try {
      body = JSON.parse(rawBody);
    } catch {
      throw new ApiError(400, "INVALID_JSON", "Corpo JSON inválido.");
    }
  }
  const since = typeof body.since === "string" ? body.since : null;
  const limit = Math.min(Math.max(Number(body.limit) || 100, 1), 500);

  let events = reg.referrals
    .filter((x) => x && (x.referrer_id === user.id || x.referee_id === user.id))
    .map((x) => referralEvent(x, user.id))
    .sort((a, b) => String(a.created_at).localeCompare(String(b.created_at)));

  if (since) events = events.filter((e) => String(e.created_at) > since);
  const page = events.slice(0, limit);

  return ok({
    id: user.id,
    events: page,
    count: page.length,
    total_matching: events.length,
    cursor: page.length ? page[page.length - 1].created_at : since,
    has_more: events.length > page.length,
    server_time: nowSec(),
  });
}

async function handleAuthVerify(env, request, rawBody) {
  const auth = await authenticate(env, request, rawBody);
  return ok({
    authenticated: true,
    id: auth.user.id,
    created_at: auth.user.created_at || null,
    referred_by: auth.user.referred_by || null,
    auth: AUTH_ALG,
    server_time: nowSec(),
  });
}

async function handleRotateKey(env, request, rawBody) {
  const auth = await authenticate(env, request, rawBody);
  let body;
  try {
    body = JSON.parse(rawBody || "{}");
  } catch {
    throw new ApiError(400, "INVALID_JSON", "Corpo JSON inválido.");
  }
  const newKey = assertPublicKey(body.new_public_key);

  const result = await mutateRegistry(
    env,
    (reg) => {
      const target = findUser(reg, auth.user.id);
      if (!target) throw new ApiError(404, "USER_NOT_FOUND", "ID não registrado.");
      if (target.public_key === newKey) {
        return { noop: true, value: { id: auth.user.id, rotated: false } };
      }
      target.public_key = newKey;
      target.key_rotated_at = new Date().toISOString();
      return { value: { id: auth.user.id, rotated: true } };
    },
    "chore(qr-game): rotacionar chave do jogador " + auth.user.id
  );

  return ok(Object.assign({}, result, { server_time: nowSec() }));
}

/* =====================================================================
 * v1.3.0 — POST /v1/users/delete
 * Exclusão definitiva da conta do próprio titular.
 *
 * Ordem de execução (fail-safe):
 *   1. Valida identidade (X-QR-Id == body.id) e assinatura ECDSA P-256.
 *   2. Grava o tombstone no Durable Object  → credenciais revogadas de imediato.
 *   3. Remove o usuário e anonimiza os vínculos de indicação no registro GitHub.
 *   4. Confirma o tombstone e purga nonces efêmeros da chave.
 *   5. Só então retorna 200.
 * Se o passo 3 falhar, a conta permanece inacessível e a repetição
 * idempotente conclui a operação.
 * ===================================================================== */
async function handleUsersDelete(env, request, rawBody) {
  const body = parseJsonBody(rawBody);
  const h = authHeaders(request);
  const ts = assertAuthHeadersPresent(h);

  if (!h.id) {
    throw new ApiError(401, "AUTH_ID_MISSING", "Cabeçalho X-QR-Id é obrigatório.");
  }
  const headerId = assertId(h.id, "X-QR-Id");
  const bodyId = body.id === undefined || body.id === null ? headerId : assertId(body.id, "id");

  if (bodyId !== headerId) {
    throw new ApiError(
      403,
      "IDENTITY_MISMATCH",
      "O id do corpo deve ser idêntico ao X-QR-Id. Exclusão de conta de terceiros é proibida."
    );
  }

  const idHash = await tombstoneIdHash(env, headerId);
  const tomb = await tombstoneGet(env, idHash);

  /* ---- Caminho idempotente: conta já excluída ---- */
  if (tomb) {
    const pk =
      body.public_key === undefined || body.public_key === null ? null : assertPublicKey(body.public_key);
    if (!pk) {
      throw new ApiError(
        401,
        "ACCOUNT_DELETED",
        "Conta já excluída. Reenvie a solicitação com public_key para confirmação idempotente."
      );
    }
    const kh = await sha256Hex(pk);
    if (kh !== tomb.key_hash) {
      throw new ApiError(
        403,
        "IDENTITY_MISMATCH",
        "A chave informada não corresponde ao titular da conta excluída."
      );
    }
    const message = canonicalString("POST", "/v1/users/delete", ts, h.nonce, await sha256Hex(rawBody));
    if (!(await verifySignature(pk, message, h.signature))) {
      throw new ApiError(401, "INVALID_SIGNATURE", "Assinatura inválida.");
    }
    await consumeNonce(env, kh, h.nonce);
    return ok({
      deleted: true,
      already_deleted: true,
      id: headerId,
      deleted_at: tomb.deleted_at || null,
      referrals_anonymized: 0,
      registry_updated: false,
      commit: null,
      server_time: nowSec(),
    });
  }

  /* ---- Caminho normal: autenticação completa ---- */
  const auth = await authenticate(env, request, rawBody);
  const keyHash = await sha256Hex(auth.user.public_key);

  const lockName = "delete:" + headerId;
  const locked = await acquireLock(env, lockName);
  if (!locked) {
    throw new ApiError(
      409,
      "DELETE_IN_PROGRESS",
      "Exclusão já em andamento para esta conta. Repita com um novo nonce."
    );
  }

  try {
    const deletedAt = nowIso();

    // 2) Tombstone primeiro — revoga credenciais antes de tocar no registro.
    await tombstonePut(env, idHash, {
      id_hash: idHash,
      key_hash: keyHash,
      deleted_at: deletedAt,
      status: "pending",
    });

    // 3) Remoção do titular + anonimização dos vínculos de indicação.
    const result = await mutateRegistry(
      env,
      (reg) => {
        const idx = reg.users.findIndex((u) => u && String(u.id) === headerId);
        if (idx === -1) return { noop: true, value: { removed: false, anonymized: 0 } };

        reg.users.splice(idx, 1);

        let anonymized = 0;
        for (const r of reg.referrals) {
          if (!r) continue;
          let touched = false;
          if (r.referee_id === headerId) {
            r.referee_id = null;
            touched = true;
          }
          if (r.referrer_id === headerId) {
            r.referrer_id = null;
            touched = true;
          }
          if (touched) {
            r.anonymized = true;
            r.anonymized_at = deletedAt;
            anonymized++;
          }
        }

        if (!Array.isArray(reg.deleted_users)) reg.deleted_users = [];
        if (!reg.deleted_users.some((d) => d && d.id_hash === idHash)) {
          reg.deleted_users.push({ id_hash: idHash, key_hash: keyHash, deleted_at: deletedAt });
        }

        return { value: { removed: true, anonymized: anonymized } };
      },
      "chore(qr-game): excluir conta " + headerId
    );

    // 4) Confirma o tombstone e purga efêmeros.
    await tombstonePut(env, idHash, {
      id_hash: idHash,
      key_hash: keyHash,
      deleted_at: deletedAt,
      status: "complete",
    });
    await purgeUserEphemera(env, keyHash);

    // 5) Confirmação somente após conclusão efetiva.
    return ok({
      deleted: true,
      already_deleted: false,
      id: headerId,
      deleted_at: deletedAt,
      referrals_anonymized: result.anonymized || 0,
      registry_updated: !!result.removed,
      commit: result.commit || null,
      server_time: nowSec(),
    });
  } finally {
    await releaseLock(env, lockName);
  }
}

function clientIp(request) {
  return request.headers.get("cf-connecting-ip") || "unknown";
}

async function handleIdempotent(env, request, runner) {
  const raw = await request.text();
  const idemKey = request.headers.get("idempotency-key");
  const reqHash = await sha256Hex(raw);

  if (idemKey) {
    if (!IDEM_RE.test(idemKey)) {
      throw new ApiError(400, "INVALID_IDEMPOTENCY_KEY", "Idempotency-Key inválida (8-128 chars).");
    }
    const cached = await idempotencyLookup(env, idemKey, reqHash);
    if (cached) {
      return Response.json(cached.body, {
        status: cached.status,
        headers: Object.assign(
          { "Cache-Control": "no-store", "Idempotent-Replay": "true" },
          CORS
        ),
      });
    }
  }

  const res = await runner(raw);
  const bodyText = await res.clone().text();
  if (idemKey && res.status < 500) {
    await idempotencyStore(env, idemKey, reqHash, res.status, JSON.parse(bodyText));
  }
  return res;
}

async function handle(request, env) {
  const requestId = crypto.randomUUID();
  const url = new URL(request.url);
  const path = url.pathname.replace(/\/+$/, "") || "/";

  if (request.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: CORS });
  }

  try {
    if (!env.GITHUB_TOKEN) {
      throw new ApiError(503, "TOKEN_NOT_CONFIGURED", "Integração com o GitHub não configurada.");
    }

    await enforceRateLimit(env, "ip:" + clientIp(request), 300, 60);

    if (path === "/" && request.method === "GET") return await handleRoot(env);
    if (path === "/v1/health" && request.method === "GET") return await handleHealth(env);

    if (path === "/v1/users/check") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      await enforceRateLimit(env, "check:" + clientIp(request), 60, 60);
      return await handleUsersCheck(env, request);
    }

    if (path === "/v1/referrals/validate") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      await enforceRateLimit(env, "validate:" + clientIp(request), 60, 60);
      return await handleReferralsValidate(env, request);
    }

    if (path === "/v1/users/register") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      assertJsonContentType(request);
      await enforceRateLimit(env, "register:" + clientIp(request), 10, 60);
      return await handleIdempotent(env, request, (raw) => handleUsersRegister(env, request, raw));
    }

    if (path === "/v1/users/delete") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      assertJsonContentType(request);
      await enforceRateLimit(env, "delete:" + clientIp(request), 5, 60);
      return await handleIdempotent(env, request, (raw) => handleUsersDelete(env, request, raw));
    }

    if (path === "/v1/referrals/sync") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      const raw = await request.text();
      await enforceRateLimit(env, "sync:" + clientIp(request), 120, 60);
      return await handleReferralsSync(env, request, raw);
    }

    if (path === "/v1/auth/verify") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      const raw = await request.text();
      await enforceRateLimit(env, "auth:" + clientIp(request), 120, 60);
      return await handleAuthVerify(env, request, raw);
    }

    if (path === "/v1/auth/rotate-key") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      const raw = await request.text();
      await enforceRateLimit(env, "rotate:" + clientIp(request), 10, 60);
      return await handleRotateKey(env, request, raw);
    }

    throw new ApiError(404, "NOT_FOUND", "Endpoint não encontrado.");
  } catch (err) {
    return fail(err, requestId);
  }
}

export default {
  async fetch(request, env) {
    return handle(request, env);
  },
};
