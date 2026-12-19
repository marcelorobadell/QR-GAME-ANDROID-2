/**
 * QR GAME API — versão definitiva (v1.3.0)
 * Autenticação: ECDSA P-256 + SHA-256 (Android API 24+)
 * Escopo: identificação de jogadores e sistema de indicações.
 * Não calcula saldos, cashback, recompensas, níveis, conquistas ou compras.
 *
 * v1.3.2 — candidato de correção CW-001–CW-011 e X20, sem homologação ou deploy.
 * Original v1.3.0 preservado no commit 73d5b22. Ver CONTRATO-CANDIDATO.md.
 */

import { DurableObject } from "cloudflare:workers";

const SERVICE = "QR Game API";
const API_VERSION = "1.3.3"; // candidato: reconciliação de privacidade, contrato aditivo v1
const SCHEMA_VERSION = 2;
const AUTH_ALG = "ECDSA P-256 / SHA-256";

const REPO = "dietasmilenares/json";
const BRANCH = "main";
const PRODUCTION_REGISTRY_PATH = "qr-game/registry.json";
const GH_API = "https://api.github.com";

const MAX_BODY_BYTES = 8192;
const TS_WINDOW_SEC = 300;
const NONCE_TTL_SEC = 900;
const IDEMPOTENCY_TTL_SEC = 86400;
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
  if (b64urlEncode(raw) !== value) throw new ApiError(400, "INVALID_PUBLIC_KEY", "Chave deve usar base64url canônico.");
  return value;
}

async function validateNewPublicKey(value) {
  const key = assertPublicKey(value);
  try {
    await crypto.subtle.importKey("raw", b64urlDecode(key), { name: "ECDSA", namedCurve: "P-256" }, false, ["verify"]);
  } catch { throw new ApiError(400, "INVALID_PUBLIC_KEY", "Ponto P-256 inválido."); }
  return key;
}

function assertJsonContentType(request) {
  const ct = request.headers.get("content-type") || "";
  if (ct.split(";")[0].trim().toLowerCase() !== "application/json") {
    throw new ApiError(415, "UNSUPPORTED_MEDIA_TYPE", "Content-Type deve ser application/json.");
  }
}

function parseJsonBody(text) {
  if (typeof text !== "string") {
    throw new ApiError(400, "INVALID_BODY", "Corpo ausente.");
  }
  if (enc.encode(text).length > MAX_BODY_BYTES) {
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

async function readBoundedBody(request) {
  assertJsonContentType(request);
  const declared = request.headers.get("content-length");
  if (declared !== null && (!/^\d+$/.test(declared) || Number(declared) > MAX_BODY_BYTES)) {
    throw new ApiError(413, "PAYLOAD_TOO_LARGE", "Corpo excede o limite.");
  }
  if (!request.body) return "";
  const reader = request.body.getReader();
  const chunks = [];
  let size = 0;
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > MAX_BODY_BYTES) {
        await reader.cancel().catch(() => {});
        throw new ApiError(413, "PAYLOAD_TOO_LARGE", "Corpo excede o limite.");
      }
      chunks.push(value);
    }
  } finally { reader.releaseLock(); }
  const bytes = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) { bytes.set(chunk, offset); offset += chunk.byteLength; }
  try { return new TextDecoder("utf-8", { fatal: true, ignoreBOM: true }).decode(bytes); }
  catch { throw new ApiError(400, "INVALID_BODY", "Corpo UTF-8 inválido."); }
}
async function readJsonBody(request) { return parseJsonBody(await readBoundedBody(request)); }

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
  if (!/^\d{1,12}$/.test(h.timestamp)) throw new ApiError(400, "INVALID_TIMESTAMP", "Timestamp inválido.");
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
  async ping() { return { ok: true }; }

  // Todas as mutações passam pelo mesmo escritor serializado.
  // Sem lease que expire durante o I/O; CAS e revalidação continuam obrigatórios.
  async executeMutation(input) {
    const run = async () => {
      const request = new Request(input.url, { method: "POST", headers: input.headers, body: input.raw });
      const env = {
        GITHUB_TOKEN: this.env.GITHUB_TOKEN,
        TOMBSTONE_PEPPER: this.env.TOMBSTONE_PEPPER,
        REGISTRY_MODE: this.env.REGISTRY_MODE,
        REGISTRY_REPO: this.env.REGISTRY_REPO,
        REGISTRY_BRANCH: this.env.REGISTRY_BRANCH,
        REGISTRY_PATH: this.env.REGISTRY_PATH,
        RG_STATE: this.env.RG_STATE,
        localState: this,
      };
      try {
        assertConfiguration(env);
        const path = new URL(request.url).pathname;
        let response;
        if (path === "/v1/users/register") response = await handleUsersRegister(env, request, input.raw);
        else if (path === "/v1/users/delete") response = await handleUsersDelete(env, request, input.raw);
        else if (path === "/v1/auth/rotate-key") response = await handleRotateKey(env, request, input.raw);
        else throw new ApiError(404, "NOT_FOUND", "Operação desconhecida.");
        return { status: response.status, body: await response.text() };
      } catch (err) {
        const response = fail(err);
        return { status: response.status, body: await response.text() };
      }
    };
    const previous = this.mutationTail || Promise.resolve();
    const current = previous.then(run, run);
    this.mutationTail = current.then(() => {}, () => {});
    return current;
  }

  async scheduleCleanup() {
    if (await this.ctx.storage.getAlarm() === null) await this.ctx.storage.setAlarm(Date.now() + 60000);
  }

  async alarm() {
    const now = nowSec();
    let live = false;
    for (const prefix of ["n:", "i:", "rot:", "rl:"]) {
      let startAfter;
      for (;;) {
        const rows = await this.ctx.storage.list({ prefix, limit: 128, ...(startAfter ? { startAfter } : {}) });
        if (!rows.size) break;
        for (const [key, value] of rows) {
          startAfter = key;
          const expiry = typeof value === "number" ? value : value?.expiresAt;
          if (!Number.isFinite(expiry) || expiry <= now) {
            await this.ctx.storage.transaction(async txn => {
              const latest = await txn.get(key);
              const exp = typeof latest === "number" ? latest : latest?.expiresAt;
              if (!Number.isFinite(exp) || exp <= nowSec()) await txn.delete(key);
              else live = true;
            });
          } else live = true;
        }
        if (rows.size < 128) break;
      }
    }
    if (live) await this.ctx.storage.setAlarm(Date.now() + 60000);
  }

  async rateLimit(bucket, limit, windowSec) {
    const now = nowSec(), w = Math.floor(now / windowSec) * windowSec;
    const key = "rl:" + bucket + ":" + w;
    const count = await this.ctx.storage.transaction(async txn => {
      const row = await txn.get(key);
      const next = (typeof row === "number" ? row : row?.count || 0) + 1;
      await txn.put(key, { count: next, expiresAt: w + windowSec });
      return next;
    });
    await this.scheduleCleanup();
    return { allowed: count <= limit, count, limit, reset: w + windowSec };
  }

  async consumeNonce(keyHash, nonce, ttl) {
    const key = "n:" + keyHash + ":" + nonce;
    const fresh = await this.ctx.storage.transaction(async txn => {
      const existing = await txn.get(key);
      if (typeof existing === "number" && existing > nowSec()) return false;
      await txn.put(key, nowSec() + ttl);
      return true;
    });
    await this.scheduleCleanup();
    return fresh;
  }

  async idemClaim(key, reqHash) {
    const storageKey = "i:" + key;
    const result = await this.ctx.storage.transaction(async txn => {
      const row = await txn.get(storageKey);
      if (row && row.expiresAt > nowSec()) return row.reqHash === reqHash ? "repeat" : "conflict";
      await txn.put(storageKey, { reqHash, expiresAt: nowSec() + IDEMPOTENCY_TTL_SEC });
      return "new";
    });
    await this.scheduleCleanup();
    return result;
  }

  async rotationGet(key) {
    const row = await this.ctx.storage.get("rot:" + key);
    return row && row.expiresAt > nowSec() ? row : null;
  }
  async rotationPut(key, value) {
    await this.ctx.storage.put("rot:" + key, { ...value, expiresAt: nowSec() + IDEMPOTENCY_TTL_SEC });
    await this.scheduleCleanup();
  }

  async tombstonePut(idHash, record) {
    await this.ctx.storage.put("d:" + idHash, record);
    return true;
  }
  async tombstoneGet(idHash) {
    return (await this.ctx.storage.get("d:" + idHash)) || null;
  }
}

function registryRepo(env) { return env.REGISTRY_REPO || REPO; }
function registryBranch(env) { return env.REGISTRY_BRANCH || BRANCH; }
function assertConfiguration(env) {
  if (!env.GITHUB_TOKEN) throw new ApiError(503, "TOKEN_NOT_CONFIGURED", "Integração não configurada.");
  if (!env.RG_STATE && !env.localState) throw new ApiError(503, "STATE_UNAVAILABLE", "Estado indisponível.");
  if (typeof env.TOMBSTONE_PEPPER !== "string" || enc.encode(env.TOMBSTONE_PEPPER).length < 32) {
    throw new ApiError(503, "REVOCATION_NOT_CONFIGURED", "Revogação não configurada.");
  }
  if (!["staging", "production"].includes(env.REGISTRY_MODE) ||
      typeof env.REGISTRY_PATH !== "string" || !/^[A-Za-z0-9_-]+(?:\/[A-Za-z0-9_.-]+)*\.json$/.test(env.REGISTRY_PATH) ||
      env.REGISTRY_PATH.split("/").some(p => p === "." || p === "..") ||
      !/^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/.test(registryRepo(env)) ||
      !/^[A-Za-z0-9_.\/-]+$/.test(registryBranch(env))) {
    throw new ApiError(503, "REGISTRY_NOT_CONFIGURED", "Ambiente de registro não configurado.");
  }
  if (env.REGISTRY_MODE === "staging" &&
      registryRepo(env).toLowerCase() === REPO.toLowerCase() &&
      env.REGISTRY_PATH === PRODUCTION_REGISTRY_PATH) {
    throw new ApiError(503, "UNSAFE_STAGING", "Registro de produção não permitido em staging.");
  }
}

function stateStub(env) {
  if (env.localState) return env.localState;
  const name = env.REGISTRY_MODE === "production" ? "global" :
    "staging:" + registryRepo(env) + ":" + registryBranch(env) + ":" + registryPath(env);
  return env.RG_STATE.get(env.RG_STATE.idFromName(name));
}
async function rateLimit(env, bucket, limit, windowSec) {
  try { return await stateStub(env).rateLimit(bucket, limit, windowSec); }
  catch { throw new ApiError(503, "STATE_UNAVAILABLE", "Proteção de requisições indisponível."); }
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

function idempotencyKey(request) {
  const key = request.headers.get("idempotency-key");
  if (key !== null && !IDEM_RE.test(key)) throw new ApiError(400, "INVALID_IDEMPOTENCY_KEY", "Idempotency-Key inválida.");
  return key;
}
async function claimIdempotency(env, request, operation, id, keyHash, rawBody) {
  const key = idempotencyKey(request);
  if (key === null) return false;
  const scope = await sha256Hex(JSON.stringify([operation, id, keyHash, key]));
  let result;
  try { result = await stateStub(env).idemClaim(scope, await sha256Hex(rawBody)); }
  catch { throw new ApiError(503, "STATE_UNAVAILABLE", "Idempotência indisponível."); }
  if (result === "conflict") throw new ApiError(409, "IDEMPOTENCY_KEY_REUSED", "Chave reutilizada com corpo diferente.");
  return result === "repeat";
}
async function tombstoneIdHash(env, id) {
  return await hmacSha256Hex(env.TOMBSTONE_PEPPER, TOMBSTONE_DOMAIN + id);
}
async function tombstoneGet(env, idHash) {
  try { return await stateStub(env).tombstoneGet(idHash); }
  catch { throw new ApiError(503, "STATE_UNAVAILABLE", "Revogação indisponível."); }
}
async function tombstonePut(env, idHash, record) {
  try { return await stateStub(env).tombstonePut(idHash, record); }
  catch { throw new ApiError(503, "STATE_UNAVAILABLE", "Revogação indisponível."); }
}
// Histórico autenticado de rotações: somente tags HMAC, sem chaves antigas
// em texto claro. A prova da conta ativa acompanha a troca de chave no
// mesmo CAS; a prova de revogação acompanha o tombstone em DO e registro.
function validLineageShape(lineage) {
  return lineage && Array.isArray(lineage.tags) && lineage.tags.length > 0 &&
    lineage.tags.every(tag => typeof tag === "string" && /^[0-9a-f]{64}$/.test(tag)) &&
    new Set(lineage.tags).size === lineage.tags.length &&
    typeof lineage.seal === "string" && /^[0-9a-f]{64}$/.test(lineage.seal);
}
async function ancestorTag(env, idHash, user) {
  return hmacSha256Hex(env.TOMBSTONE_PEPPER, JSON.stringify([
    "rotation-ancestor|v1", idHash, user.created_at ?? null, user.public_key
  ]));
}
async function lineageSeal(env, domain, idHash, keyHash, createdAt, tags) {
  return hmacSha256Hex(env.TOMBSTONE_PEPPER, JSON.stringify([
    domain, idHash, keyHash, createdAt, tags
  ]));
}
async function readActiveLineage(env, idHash, user) {
  if (user.key_lineage === undefined) return [];
  const proof = user.key_lineage;
  if (!validLineageShape(proof) || proof.seal !== await lineageSeal(
    env, "active-lineage|v1", idHash, await sha256Hex(user.public_key),
    user.created_at ?? null, proof.tags)) {
    throw new ApiError(409, "LINEAGE_CONFLICT", "Histórico de rotação requer reconciliação.");
  }
  return [...proof.tags];
}
async function buildRotatedLineage(env, idHash, user, newKey) {
  const tags = [...new Set([...(await readActiveLineage(env, idHash, user)),
    await ancestorTag(env, idHash, user)])].sort();
  return { tags, seal: await lineageSeal(env, "active-lineage|v1", idHash,
    await sha256Hex(newKey), user.created_at ?? null, tags) };
}
async function buildRevokedLineage(env, idHash, user, keyHash) {
  const tags = await readActiveLineage(env, idHash, user);
  if (!tags.length) return undefined;
  return { tags, seal: await lineageSeal(env, "revoked-lineage|v1", idHash, keyHash, null, tags) };
}
async function verifiedRevokedLineage(env, idHash, record) {
  if (!record || record.lineage === undefined) return undefined;
  const proof = record.lineage;
  if (!validLineageShape(proof) || proof.seal !== await lineageSeal(
    env, "revoked-lineage|v1", idHash, record.key_hash, null, proof.tags)) {
    throw new ApiError(409, "LINEAGE_CONFLICT", "Histórico revogado requer reconciliação.");
  }
  return proof;
}
async function assertDeletionIdentity(env, idHash, user, publicKey, proof) {
  if (!user || user.public_key === publicKey) return;
  // Uma chave diferente só pode ser removida se for predecessora comprovada
  // do mesmo ID e data de criação. Nunca aceitar uma chave desconhecida.
  if (typeof user.public_key === "string" && proof &&
      proof.tags.includes(await ancestorTag(env, idHash, user))) return;
  throw new ApiError(409, "IDENTITY_CHANGED", "Registro requer reconciliação.");
}
function sameLineage(a, b) {
  return (a?.seal ?? null) === (b?.seal ?? null) &&
    JSON.stringify(a?.tags ?? null) === JSON.stringify(b?.tags ?? null);
}
async function revocation(env, reg, id) {
  const idHash = await tombstoneIdHash(env, id);
  const state = await tombstoneGet(env, idHash);
  const durable = reg.deleted_users.find(d => d && d.id_hash === idHash);
  if (state && durable && (state.key_hash !== durable.key_hash ||
      !sameLineage(state.lineage, durable.lineage))) {
    throw new ApiError(409, "REVOCATION_CONFLICT", "Revogação requer reconciliação administrativa.");
  }
  return { idHash, record: state || (durable ? { ...durable, status: "complete" } : null) };
}
async function assertNotRevoked(env, reg, id) {
  if ((await revocation(env, reg, id)).record) throw new ApiError(401, "ACCOUNT_DELETED", "Identidade revogada.");
}
async function assertCurrentKey(env, reg, id, publicKey) {
  await assertNotRevoked(env, reg, id);
  const user = findUser(reg, id);
  if (!user || user.public_key !== publicKey) throw new ApiError(409, "IDENTITY_CHANGED", "Identidade alterada; operação recusada.");
  return user;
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
  return env.REGISTRY_PATH;
}

async function ghReadFile(env, path) {
  const res = await fetch(GH_API + "/repos/" + registryRepo(env) + "/contents/" + path.split("/").map(encodeURIComponent).join("/") + "?ref=" + encodeURIComponent(registryBranch(env)), {
    headers: ghHeaders(env),
  });
  if (res.status === 404) return { exists: false, sha: null, data: null };
  if (!res.ok) {
    throw new ApiError(502, "GITHUB_READ_FAILED", "Falha ao ler arquivo no GitHub.", {
      github_status: res.status,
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
    branch: registryBranch(env),
    content: toBase64Utf8(JSON.stringify(data, null, 2) + "\n"),
  };
  if (sha) body.sha = sha;
  const res = await fetch(GH_API + "/repos/" + registryRepo(env) + "/contents/" + path.split("/").map(encodeURIComponent).join("/"), {
    method: "PUT",
    headers: ghHeaders(env),
    body: JSON.stringify(body),
  });
  if (res.status === 409 || res.status === 422) return { conflict: true };
  if (!res.ok) {
    throw new ApiError(502, "GITHUB_WRITE_FAILED", "Falha ao gravar arquivo no GitHub.", {
      github_status: res.status,
    });
  }
  const j = await res.json();
  return { conflict: false, commit: (j.commit && j.commit.sha) || null };
}

async function ghReadRegistry(env) {
  const r = await ghReadFile(env, registryPath(env));
  if (!r.exists) throw new ApiError(503, "REGISTRY_NOT_FOUND", "Registro não disponível.");
  return { exists: true, sha: r.sha, data: normalizeRegistry(r.data) };
}
function normalizeRegistry(data) {
  if (!data || typeof data !== "object" || Array.isArray(data) ||
      data.version !== SCHEMA_VERSION || !Array.isArray(data.users) || !Array.isArray(data.referrals) ||
      (data.deleted_users !== undefined && !Array.isArray(data.deleted_users))) {
    throw new ApiError(502, "REGISTRY_CORRUPT", "Registro incompatível.");
  }
  if (!Array.isArray(data.deleted_users)) data.deleted_users = [];
  return data;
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
    event_id: r.event_id, type: "referral.created",
    role: r.referrer_id === viewerId ? "referrer" : "referee",
    referrer_id: r.referrer_id, referee_id: r.referee_id, created_at: r.created_at,
    ...(r.anonymized ? { anonymized: true } : {}),
  };
}
async function mutateRegistry(env, mutator, commitMessage) {
  if (!env.localState) throw new ApiError(503, "STATE_UNAVAILABLE", "Escritor não serializado.");
  for (let attempt = 0; attempt < MAX_WRITE_ATTEMPTS; attempt++) {
    const current = await ghReadRegistry(env);
    const reg = current.data;
    const result = await mutator(reg);
    if (result && result.noop) return result.value;
    reg.updated_at = nowIso();
    const write = await ghWriteFile(env, registryPath(env), reg, current.sha, commitMessage);
    if (!write.conflict) return { ...result.value, commit: write.commit };
    await new Promise(r => setTimeout(r, 60 + attempt * 90));
  }
  throw new ApiError(409, "REGISTRY_CONFLICT", "Não foi possível gravar o registro.");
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
    const raw = await ghReadRegistry(env);
    const reg = raw.data;
    out.github.reachable = true;
    out.registry = {
      path: registryPath(env),
      file_exists: raw.exists,
      version: reg.version,
      users: reg.users.length,
      referrals: reg.referrals.length,
      deleted_users: reg.deleted_users.length,
      updated_at: reg.updated_at || null,
    };
  } catch (e) {
    out.status = "degraded";
    out.github.error = e instanceof ApiError ? e.code : "GITHUB_UNREACHABLE";
  }
  if (!out.storage.durable_object) out.status = "degraded";
  return Response.json({ ...out, ok: out.status === "ok", data: out, request_id: crypto.randomUUID() },
    { status: out.status === "ok" ? 200 : 503, headers: { ...CORS, "Cache-Control": "no-store" } });
}

async function handleUsersCheck(env, request) {
  const body = await readJsonBody(request);
  const id = assertId(body.id, "id");
  const r = await ghReadRegistry(env);
  const reg = normalizeRegistry(r.data);
  const user = findUser(reg, id);
  const revoked = !!(await revocation(env, reg, id)).record;
  return ok({
    id: id,
    valid_format: true,
    available: !user && !revoked,
    registered: !!user && !revoked,
    reason: revoked ? "ID_TOMBSTONED" : user ? "ID_ALREADY_REGISTERED" : "ID_AVAILABLE",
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
  if ((await revocation(env, reg, id)).record || (await revocation(env, reg, referredBy)).record) {
    return ok({ valid: false, reason: "ID_TOMBSTONED", message: "Identidade indisponível." });
  }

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
  const publicKey = await validateNewPublicKey(body.public_key);
  const referredBy = body.referred_by == null ? null : assertId(body.referred_by, "referred_by");
  const h = authHeaders(request);
  const ts = assertAuthHeadersPresent(h);
  if (h.id !== id) throw new ApiError(403, "IDENTITY_MISMATCH", "ID incompatível.");
  const message = canonicalString("POST", "/v1/users/register", ts, h.nonce, await sha256Hex(rawBody));
  if (!(await verifySignature(publicKey, message, h.signature))) throw new ApiError(401, "INVALID_SIGNATURE", "Assinatura inválida.");
  const keyHash = await sha256Hex(publicKey);
  await consumeNonce(env, keyHash, h.nonce);
  if (referredBy === id) throw new ApiError(400, "SELF_REFERRAL", "Autoindicação proibida.");
  const repeated = await claimIdempotency(env, request, "register", id, keyHash, rawBody);
  const result = await mutateRegistry(env, async reg => {
    if ((await revocation(env, reg, id)).record) {
      // Regra definitiva aprovada: IDs excluídos não são reutilizáveis,
      // inclusive com uma nova chave pública.
      throw new ApiError(409, "ID_TOMBSTONED", "ID revogado e indisponível.");
    }
    const existing = findUser(reg, id);
    if (existing) {
      if (repeated && existing.public_key === publicKey && (existing.referred_by || null) === referredBy) {
        const referral = reg.referrals.find(r => r && r.referee_id === id && r.referrer_id === referredBy) || null;
        return { noop: true, value: { user: publicUser(existing), referral } };
      }
      throw new ApiError(409, "ID_ALREADY_REGISTERED", "Este ID já está registrado.");
    }
    if (referredBy) {
      await assertNotRevoked(env, reg, referredBy);
      if (!findUser(reg, referredBy)) throw new ApiError(400, "REFERRER_NOT_FOUND", "Indicador inexistente.");
      if (reg.referrals.some(r => r && r.referee_id === id)) throw new ApiError(409, "REFERRAL_ALREADY_EXISTS", "Indicação existente.");
    }
    const createdAt = nowIso();
    const user = { id, public_key: publicKey, created_at: createdAt, referred_by: referredBy };
    reg.users.push(user);
    let referral = null;
    if (referredBy) {
      referral = { event_id: crypto.randomUUID(), referrer_id: referredBy, referee_id: id, created_at: createdAt };
      reg.referrals.push(referral);
    }
    return { value: { user: publicUser(user), referral } };
  }, "feat(qr-game): registrar jogador");
  return ok({ user: result.user, referral: result.referral || null, commit: result.commit || null, server_time: nowSec() }, 201);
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
  await assertNotRevoked(env, reg, id);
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

  await consumeNonce(env, keyHash, h.nonce);
  return { user, reg, keyHash };
}

function eventOrder(a, b) {
  const at = String(a.created_at), bt = String(b.created_at);
  if (at !== bt) return at < bt ? -1 : 1;
  const ai = String(a.event_id), bi = String(b.event_id);
  return ai === bi ? 0 : ai < bi ? -1 : 1;
}
function decodeCursor(since) {
  if (since == null || since === "") return null;
  if (typeof since !== "string" || since.length > 1024) throw new ApiError(400, "INVALID_CURSOR", "Cursor inválido.");
  if (!since.startsWith("v2:")) {
    if (!Number.isFinite(Date.parse(since))) throw new ApiError(400, "INVALID_CURSOR", "Cursor inválido.");
    return { created_at: since, event_id: "" }; // legado inclusivo; deduplicar por event_id
  }
  try {
    const tuple = JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(b64urlDecode(since.slice(3))));
    if (!Array.isArray(tuple) || tuple.length !== 2 || typeof tuple[0] !== "string" ||
        !Number.isFinite(Date.parse(tuple[0])) || typeof tuple[1] !== "string" || !tuple[1]) throw Error();
    return { created_at: tuple[0], event_id: tuple[1] };
  } catch { throw new ApiError(400, "INVALID_CURSOR", "Cursor inválido."); }
}
async function handleReferralsSync(env, request, rawBody) {
  const { user, reg } = await authenticate(env, request, rawBody);
  const body = parseJsonBody(rawBody);
  const since = decodeCursor(body.since);
  const limit = Math.min(Math.max(Math.trunc(Number(body.limit) || 100), 1), 500);
  let events = reg.referrals.filter(r => r && (r.referrer_id === user.id || r.referee_id === user.id))
    .map(r => referralEvent(r, user.id)).sort(eventOrder);
  if (since) events = events.filter(e => eventOrder(e, since) > 0);
  const page = events.slice(0, limit);
  const last = page[page.length - 1];
  return ok({ id: user.id, events: page, count: page.length, total_matching: events.length,
    cursor: last ? "v2:" + b64urlEncode(enc.encode(JSON.stringify([last.created_at, last.event_id]))) : (body.since || null),
    has_more: events.length > page.length, server_time: nowSec() });
}

// Independent of the reward cursor; only authenticated participants can discover their own redactions.
async function handleReferralPrivacy(env, request, rawBody) {
  const { user, reg } = await authenticate(env, request, rawBody);
  const body = parseJsonBody(rawBody);
  const ids = body.event_ids;
  if (!Array.isArray(ids) || ids.length < 1 || ids.length > 50 ||
      ids.some(id => typeof id !== "string" || id.length < 1 || id.length > 120) ||
      new Set(ids).size !== ids.length) {
    throw new ApiError(400, "INVALID_EVENT_IDS", "Informe de 1 a 50 identificadores distintos de eventos.");
  }
  const wanted = new Set(ids);
  const events = reg.referrals.filter(r => r && wanted.has(r.event_id) && r.anonymized === true &&
    ((r.referrer_id === user.id && r.referee_id === null) ||
     (r.referee_id === user.id && r.referrer_id === null))).map(r => referralEvent(r, user.id));
  // No peer IDs, no existence oracle for unrelated events, no monetary data or writes.
  return ok({ id: user.id, privacy_version: 1, events, count: events.length, server_time: nowSec() });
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
  const body = parseJsonBody(rawBody);
  const newKey = await validateNewPublicKey(body.new_public_key);
  const h = authHeaders(request);
  const ts = assertAuthHeadersPresent(h);
  const id = assertId(h.id, "X-QR-Id");
  const idem = idempotencyKey(request);
  const receiptKey = idem === null ? null : await sha256Hex(JSON.stringify(["rotate", id, idem]));
  const current = await ghReadRegistry(env);
  await assertNotRevoked(env, current.data, id);
  const user = findUser(current.data, id);
  if (!user?.public_key) throw new ApiError(401, "USER_NOT_FOUND", "ID não registrado.");
  const reqHash = await sha256Hex(rawBody);
  const canonical = canonicalString("POST", "/v1/auth/rotate-key", ts, h.nonce, reqHash);
  const receipt = receiptKey === null ? null : await stateStub(env).rotationGet(receiptKey);
  let authenticatedKey = user.public_key;
  if (!(await verifySignature(authenticatedKey, canonical, h.signature))) {
    if (!receipt || !(await verifySignature(receipt.oldKey, canonical, h.signature))) {
      throw new ApiError(401, "INVALID_SIGNATURE", "Assinatura inválida.");
    }
    authenticatedKey = receipt.oldKey;
    await consumeNonce(env, await sha256Hex(authenticatedKey), h.nonce);
    if (receipt.reqHash !== reqHash) throw new ApiError(409, "IDEMPOTENCY_KEY_REUSED", "Chave reutilizada.");
    if (receipt.newKey !== newKey || user.public_key !== newKey) throw new ApiError(409, "IDENTITY_CHANGED", "Rotação não confirmada.");
    return ok({ id, rotated: true, already_rotated: true, commit: null, server_time: nowSec() });
  }
  await consumeNonce(env, await sha256Hex(authenticatedKey), h.nonce);
  if (receipt && receipt.reqHash !== reqHash) throw new ApiError(409, "IDEMPOTENCY_KEY_REUSED", "Chave reutilizada.");
  if (receipt && authenticatedKey !== receipt.oldKey && authenticatedKey !== receipt.newKey) {
    throw new ApiError(409, "IDENTITY_CHANGED", "Recibo de geração anterior.");
  }
  await claimIdempotency(env, request, "rotate", id, await sha256Hex(authenticatedKey), rawBody);
  if (receiptKey && !receipt) await stateStub(env).rotationPut(receiptKey, { reqHash, oldKey: authenticatedKey, newKey });
  const result = await mutateRegistry(env, async reg => {
    const target = await assertCurrentKey(env, reg, id, authenticatedKey);
    if (target.public_key === newKey) return { noop: true, value: { id, rotated: true, already_rotated: true } };
    const idHash = await tombstoneIdHash(env, id);
    target.key_lineage = await buildRotatedLineage(env, idHash, target, newKey);
    target.public_key = newKey;
    target.key_rotated_at = nowIso();
    return { value: { id, rotated: true, already_rotated: false } };
  }, "chore(qr-game): rotacionar chave");
  return ok({ ...result, server_time: nowSec() });
}

function hasReferences(reg, id) {
  return reg.users.some(u => u && (String(u.id) === id || u.referred_by === id)) ||
    reg.referrals.some(r => r && (r.referrer_id === id || r.referee_id === id));
}

async function handleUsersDelete(env, request, rawBody) {
  const body = parseJsonBody(rawBody);
  const h = authHeaders(request);
  const ts = assertAuthHeadersPresent(h);
  if (!h.id) throw new ApiError(401, "AUTH_ID_MISSING", "X-QR-Id obrigatório.");
  const id = assertId(h.id, "X-QR-Id");
  if (body.id != null && assertId(body.id, "id") !== id) throw new ApiError(403, "IDENTITY_MISMATCH", "Exclusão de terceiros proibida.");
  const snapshot = (await ghReadRegistry(env)).data;
  const { idHash, record } = await revocation(env, snapshot, id);
  const user = findUser(snapshot, id);
  if (record && !body.public_key && !user?.public_key) {
    throw new ApiError(401, "ACCOUNT_DELETED", "Envie a chave pública para comprovar titularidade.");
  }
  const publicKey = record ? assertPublicKey(body.public_key ?? user?.public_key) : user?.public_key;
  if (!publicKey) throw new ApiError(401, "USER_NOT_FOUND", "Titularidade não comprovada.");
  const keyHash = await sha256Hex(publicKey);
  if (record && record.key_hash !== keyHash) throw new ApiError(403, "IDENTITY_MISMATCH", "Titularidade não comprovada.");
  if (body.public_key != null && assertPublicKey(body.public_key) !== publicKey) {
    throw new ApiError(403, "IDENTITY_MISMATCH", "Titularidade não comprovada.");
  }
  const message = canonicalString("POST", "/v1/users/delete", ts, h.nonce, await sha256Hex(rawBody));
  if (!(await verifySignature(publicKey, message, h.signature))) throw new ApiError(401, "INVALID_SIGNATURE", "Assinatura inválida.");
  await consumeNonce(env, keyHash, h.nonce);
  await claimIdempotency(env, request, "delete", id, keyHash, rawBody);

  // Só a chave mais recente revogada autentica a reconciliação. A prova
  // dos antecessores foi criada por rotação autorizada, nunca pelo cliente.
  const proof = record ? await verifiedRevokedLineage(env, idHash, record)
    : (user ? await buildRevokedLineage(env, idHash, user, keyHash) : undefined);
  await assertDeletionIdentity(env, idHash, user, publicKey, proof);
  const deletedAt = record?.deleted_at || nowIso();
  const tombstone = { id_hash: idHash, key_hash: keyHash, deleted_at: deletedAt,
    ...(proof ? { lineage: proof } : {}) };
  const matches = d => d && d.id_hash === idHash && d.key_hash === keyHash &&
    sameLineage(d.lineage, proof);
  const completed = record?.status === "complete" && !hasReferences(snapshot, id) && snapshot.deleted_users.some(matches);
  if (env.FISCAL_DB) {
    await env.FISCAL_DB.batch([
      env.FISCAL_DB.prepare("INSERT OR IGNORE INTO fiscal_closed_owners VALUES (?)").bind(idHash),
      env.FISCAL_DB.prepare("DELETE FROM fiscal_push WHERE claim_id IN (SELECT claim_id FROM fiscal_claims WHERE owner_hash=?)").bind(idHash),
      env.FISCAL_DB.prepare("DELETE FROM fiscal_claims WHERE owner_hash=? AND confirmed_cents IS NULL").bind(idHash),
      env.FISCAL_DB.prepare("UPDATE fiscal_claims SET owner_hash=NULL, access_key=NULL WHERE owner_hash=?").bind(idHash),
    ]);
  }
  if (completed) {
    return ok({ deleted: true, completed: true, already_deleted: true, id, deleted_at: deletedAt,
      referrals_anonymized: 0, registry_updated: false, commit: null, server_time: nowSec() });
  }

  // Pendente não confirma exclusão. Retomar após falha com prova de titularidade.
  await tombstonePut(env, idHash, { ...tombstone, status: "pending" });
  const result = await mutateRegistry(env, async reg => {
    const current = findUser(reg, id);
    await assertDeletionIdentity(env, idHash, current, publicKey, proof);
    if (reg.deleted_users.some(d => d && d.id_hash === idHash && !matches(d))) {
      throw new ApiError(409, "REVOCATION_CONFLICT", "Revogação requer reconciliação.");
    }
    const prior = reg.deleted_users.some(matches);
    if (!hasReferences(reg, id) && prior) return { noop: true, value: { changed: false, anonymized: 0 } };
    reg.users = reg.users.filter(u => !u || String(u.id) !== id);
    for (const u of reg.users) if (u?.referred_by === id) u.referred_by = null;
    let anonymized = 0;
    for (const event of reg.referrals) {
      if (!event) continue;
      let touched = false;
      if (event.referrer_id === id) { event.referrer_id = null; touched = true; }
      if (event.referee_id === id) { event.referee_id = null; touched = true; }
      if (touched) { event.anonymized = true; event.anonymized_at = deletedAt; anonymized++; }
    }
    if (!prior) reg.deleted_users.push(tombstone);
    return { value: { changed: true, anonymized } };
  }, "chore(qr-game): excluir conta");

  const verified = (await ghReadRegistry(env)).data;
  if (hasReferences(verified, id) || !verified.deleted_users.some(matches)) {
    throw new ApiError(503, "DELETE_PENDING", "Exclusão ainda não confirmada.");
  }
  await tombstonePut(env, idHash, { ...tombstone, status: "complete" });
  // Não purgar nonce consumido: a mesma assinatura não pode ser reutilizada.
  return ok({ deleted: true, completed: true, already_deleted: false, id, deleted_at: deletedAt,
    referrals_anonymized: result.anonymized || 0, registry_updated: !!result.changed,
    commit: result.commit || null, server_time: nowSec() });
}

function clientIp(request) {
  return request.headers.get("cf-connecting-ip") || "unknown";
}

async function executeMutation(env, request) {
  const raw = await readBoundedBody(request);
  parseJsonBody(raw);
  const url = new URL(request.url);
  const input = { url: url.origin + url.pathname, headers: [...request.headers.entries()].filter(([key]) =>
    ["content-type", "x-qr-id", "x-qr-timestamp", "x-qr-nonce", "x-qr-signature", "idempotency-key"].includes(key)), raw };
  let result;
  try { result = await stateStub(env).executeMutation(input); }
  catch { throw new ApiError(503, "STATE_UNAVAILABLE", "Escritor indisponível; retente com novo nonce."); }
  return new Response(result.body, { status: result.status,
    headers: { ...CORS, "Cache-Control": "no-store", "Content-Type": "application/json; charset=utf-8" } });
}

async function handle(request, env) {
  const requestId = crypto.randomUUID();
  const url = new URL(request.url);
  const path = url.pathname;

  if (request.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: CORS });
  }

  try {
    assertConfiguration(env);

    const ipHash = await hmacSha256Hex(env.TOMBSTONE_PEPPER, "rate-limit|v1|" + clientIp(request));
    await enforceRateLimit(env, "ip:" + ipHash, 300, 60);

    if (path === "/" && request.method === "GET") return await handleRoot(env);
    if (path === "/v1/health" && request.method === "GET") return await handleHealth(env);

    if (path === "/v1/users/check") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      await enforceRateLimit(env, "check:" + ipHash, 60, 60);
      return await handleUsersCheck(env, request);
    }

    if (path === "/v1/referrals/validate") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      await enforceRateLimit(env, "validate:" + ipHash, 60, 60);
      return await handleReferralsValidate(env, request);
    }

    if (path === "/v1/users/register") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      assertJsonContentType(request);
      await enforceRateLimit(env, "register:" + ipHash, 10, 60);
      return await executeMutation(env, request);
    }

    if (path === "/v1/users/delete") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      assertJsonContentType(request);
      await enforceRateLimit(env, "delete:" + ipHash, 5, 60);
      return await executeMutation(env, request);
    }

    if (path === "/v1/receipts/review") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      assertJsonContentType(request);
      await enforceRateLimit(env, "receipt:" + ipHash, 60, 60);
      if (!env.FISCAL_DB) throw new ApiError(503, "REVIEW_OFFLINE", "Revisão indisponível.");
      const raw = await readBoundedBody(request);
      const { user } = await authenticate(env, request, raw);
      const { claim_id, access_key, declared_cents, push_token } = parseJsonBody(raw);
      if (typeof claim_id !== "string" || !/^rcp-[a-f0-9-]{36}$/.test(claim_id) ||
          typeof access_key !== "string" || !/^\d{44}$/.test(access_key) ||
          !Number.isSafeInteger(declared_cents) || declared_cents < 1 || declared_cents > 10000000000) {
        throw new ApiError(422, "INVALID_CLAIM", "Solicitação inválida.");
      }
      const db = env.FISCAL_DB;
      const owner = await tombstoneIdHash(env, user.id);
      const hash = await sha256Hex(access_key);
      const [, own, awarded] = await db.batch([
        db.prepare(`INSERT OR IGNORE INTO fiscal_claims(claim_id,owner_hash,key_hash,access_key,declared_cents)
          SELECT ?,?,?,?,? WHERE NOT EXISTS (SELECT 1 FROM fiscal_closed_owners WHERE owner_hash=?)
          AND NOT EXISTS (SELECT 1 FROM fiscal_claims WHERE key_hash=? AND confirmed_cents IS NOT NULL)
          AND (SELECT count(*) FROM fiscal_claims WHERE owner_hash=? AND confirmed_cents IS NULL)<100`)
          .bind(claim_id, owner, hash, access_key, declared_cents, owner, hash, owner),
        db.prepare("SELECT claim_id,confirmed_cents FROM fiscal_claims WHERE owner_hash=? AND key_hash=? AND claim_id=?").bind(owner, hash, claim_id),
        db.prepare("SELECT claim_id FROM fiscal_claims WHERE key_hash=? AND confirmed_cents IS NOT NULL").bind(hash),
      ]);
      const row = own.results[0], award = awarded.results[0];
      if (award && (!row || award.claim_id !== claim_id))
        throw new ApiError(409, "ALREADY_CLAIMED", "Nota já apresentada.");
      if (!row) throw new ApiError(429, "CLAIM_UNAVAILABLE", "Solicitação indisponível.");
      if (row.confirmed_cents == null && typeof push_token === "string" && /^[a-zA-Z0-9_:-]{20,512}$/.test(push_token)) {
        await db.prepare(`INSERT INTO fiscal_push(claim_id,token) SELECT claim_id,? FROM fiscal_claims
          WHERE claim_id=? AND owner_hash=? AND confirmed_cents IS NULL
          ON CONFLICT(claim_id) DO UPDATE SET token=excluded.token`).bind(push_token, claim_id, owner).run();
      }
      return ok({ id: user.id, claim_id, key_hash: hash, confirmed_cents: row.confirmed_cents });
    }

    if (path === "/v1/referrals/sync") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      await enforceRateLimit(env, "sync:" + ipHash, 120, 60);
      const raw = await readBoundedBody(request);
      return await handleReferralsSync(env, request, raw);
    }

    if (path === "/v1/referrals/privacy") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      assertJsonContentType(request);
      await enforceRateLimit(env, "privacy:" + ipHash, 120, 60);
      return await handleReferralPrivacy(env, request, await readBoundedBody(request));
    }

    if (path === "/v1/auth/verify") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      await enforceRateLimit(env, "auth:" + ipHash, 120, 60);
      const raw = await readBoundedBody(request);
      return await handleAuthVerify(env, request, raw);
    }

    if (path === "/v1/auth/rotate-key") {
      if (request.method !== "POST") throw new ApiError(405, "METHOD_NOT_ALLOWED", "Use POST.");
      await enforceRateLimit(env, "rotate:" + ipHash, 10, 60);
      return await executeMutation(env, request);
    }

    throw new ApiError(404, "NOT_FOUND", "Endpoint não encontrado.");
  } catch (err) {
    return fail(err, requestId);
  }
}

// FCM data messages wake reconciliation; the authenticated receipt endpoint owns the result.
function base64url(value) {
  return btoa(String.fromCharCode(...new Uint8Array(value))).replaceAll("+", "-").replaceAll("/", "_").replace(/=+$/, "");
}

async function accessToken(service) {
  const utf8 = new TextEncoder();
  const encode = obj => base64url(utf8.encode(JSON.stringify(obj)));
  const now = Math.floor(Date.now() / 1000);
  const audience = "https://oauth2.googleapis.com/token";
  const unsigned = encode({alg: "RS256", typ: "JWT"}) + "." + encode({
    iss: service.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: audience, iat: now, exp: now + 3600,
  });
  const pem = service.private_key.replace(/-----[^-]+-----|\s/g, "");
  const key = await crypto.subtle.importKey("pkcs8", Uint8Array.from(atob(pem), c => c.charCodeAt(0)),
    {name: "RSASSA-PKCS1-v1_5", hash: "SHA-256"}, false, ["sign"]);
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, utf8.encode(unsigned));
  const response = await fetch(audience, {method: "POST", body: new URLSearchParams({
    grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: unsigned + "." + base64url(sig),
  })});
  if (!response.ok) throw Error("FCM authentication unavailable");
  return (await response.json()).access_token;
}

async function dispatchReceiptPush(env) {
  if (!env.FISCAL_DB || !env.FCM_SERVICE_ACCOUNT) return;
  const db = env.FISCAL_DB;
  const {results} = await db.prepare(`SELECT p.claim_id,p.token FROM fiscal_push p
    JOIN fiscal_claims c ON c.claim_id=p.claim_id
    WHERE EXISTS (SELECT 1 FROM fiscal_claims a WHERE a.key_hash=c.key_hash AND a.confirmed_cents IS NOT NULL)
    ORDER BY p.rowid LIMIT 20`).all();
  if (!results.length) return;
  const service = JSON.parse(env.FCM_SERVICE_ACCOUNT);
  const bearer = await accessToken(service);
  for (const {claim_id, token} of results) {
    const res = await fetch("https://fcm.googleapis.com/v1/projects/" + encodeURIComponent(service.project_id) + "/messages:send", {
      method: "POST", headers: {Authorization: "Bearer " + bearer, "Content-Type": "application/json"},
      body: JSON.stringify({message: {token, data: {claim_id}, android: {priority: "high"}}}),
    });
    const invalidToken = res.status === 404 && (await res.json()).error?.details?.some(e => e.errorCode === "UNREGISTERED");
    if (res.ok || invalidToken) await db.prepare("DELETE FROM fiscal_push WHERE claim_id=? AND token=?").bind(claim_id, token).run();
  }
}

export default {
  async scheduled(_event, env, ctx) { ctx.waitUntil(dispatchReceiptPush(env)); },
  async fetch(request, env) {
    return handle(request, env);
  },
};

