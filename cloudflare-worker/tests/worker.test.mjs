import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { createHash, createHmac, randomUUID, webcrypto } from "node:crypto";

const source = readFileSync(new URL("../worker.js", import.meta.url), "utf8");
const bytes = Buffer.from(source);
const blob = createHash("sha1").update("blob " + bytes.length + "\0").update(bytes).digest("hex");
console.log("Worker Git blob:", blob, "| SHA256:", createHash("sha256").update(bytes).digest("hex"), "| Node:", process.version);
const importLine = 'import { DurableObject } from "cloudflare:workers";';
assert.equal(source.split(importLine).length, 2);
const module = await import("data:text/javascript;base64," + Buffer.from(source.replace(importLine,
  "class DurableObject { constructor(ctx, env) { this.ctx = ctx; this.env = env; } }")).toString("base64"));
const { RegistryState, default: worker } = module;
const clone = structuredClone;
const fixedTime = "2026-01-01T00:00:00.000Z";
const mockRepo = "synthetic/isolated";
const mockPath = "test/registry.json";
const endpoint = "https://api.github.com/repos/" + mockRepo + "/contents/" + mockPath;
const digest = value => createHash("sha256").update(value).digest("hex");
const pepper = "SYNTHETIC-PEPPER-ONLY-NOT-A-REAL-SECRET-0123456789";
const hashId = id => createHmac("sha256", pepper).update("tombstone|v1|" + id).digest("hex");

class Storage {
  constructor() { this.rows = new Map(); this.tail = Promise.resolve(); this.alarm = null; }
  async get(key) { return clone(this.rows.get(key)); }
  async put(key, value) { this.rows.set(key, clone(value)); }
  async delete(key) {
    if (Array.isArray(key)) { let n = 0; for (const k of key) n += Number(this.rows.delete(k)); return n; }
    return this.rows.delete(key);
  }
  async list({prefix="", limit=1000, startAfter}={}) {
    return new Map([...this.rows.entries()].filter(([k]) => k.startsWith(prefix) && (!startAfter || k > startAfter))
      .sort(([a],[b]) => a < b ? -1 : a > b ? 1 : 0).slice(0, limit).map(([k,v]) => [k, clone(v)]));
  }
  async getAlarm() { return this.alarm; }
  async setAlarm(value) { this.alarm = value; }
  async transaction(fn) {
    const run = async () => {
      const before = clone(this.rows);
      try { return await fn(this); } catch (err) { this.rows = before; throw err; }
    };
    const p = this.tail.then(run, run);
    this.tail = p.then(() => {}, () => {});
    return p;
  }
}

async function keys() {
  const key = await webcrypto.subtle.generateKey({name:"ECDSA",namedCurve:"P-256"},true,["sign","verify"]);
  return {privateKey:key.privateKey,publicKey:Buffer.from(await webcrypto.subtle.exportKey("raw",key.publicKey)).toString("base64url")};
}

const ids = ["9001","9002","9003","9004","9005"];
const pairs = Object.fromEntries(await Promise.all(ids.map(async id => [id, await keys()])));
const extra = await keys();
const baseRegistry = {
  version:2,
  users:ids.map(id => ({id,public_key:pairs[id].publicKey,created_at:fixedTime,
    referred_by: id==="9001" ? "9005" : ["9002","9003"].includes(id) ? "9001" : null})),
  referrals:[
    {event_id:"e-01",referrer_id:"9005",referee_id:"9001",created_at:fixedTime},
    {event_id:"e-02",referrer_id:"9001",referee_id:"9002",created_at:fixedTime},
    {event_id:"e-03",referrer_id:"9001",referee_id:"9003",created_at:fixedTime}
  ], deleted_users:[]
};

function fixture(t) {
  const storage=new Storage(), objects=new Map();
  const env={GITHUB_TOKEN:"SYNTHETIC-NOT-A-TOKEN",TOMBSTONE_PEPPER:pepper,REGISTRY_MODE:"staging",
    REGISTRY_REPO:mockRepo,REGISTRY_BRANCH:"sandbox",REGISTRY_PATH:mockPath};
  env.RG_STATE={idFromName:n=>n,get:n=>{
    if(!objects.has(n)) objects.set(n,new RegistryState({storage},env));
    return objects.get(n);
  }};
  const f={env,storage,registry:clone(baseRegistry),exists:true,sha:"synthetic-0",writes:0,attempts:0,
    failWrite:0,loseWriteResponse:0,conflicts:0,failRead:0,commitMessages:[],addresses:[], responses:[]};
  const previous=globalThis.fetch;
  globalThis.fetch=async (url, options={})=>{
    const u=String(url);
    f.addresses.push(u);
    // Hard fail any actual network destination, including production.
    assert.ok(u===endpoint || u===endpoint+"?ref=sandbox", "unexpected outbound URL");
    if((options.method||"GET")==="GET"){
      if(f.failRead>0){f.failRead--;return new Response("",{status:502});}
      if(!f.exists) return new Response("",{status:404});
      return Response.json({sha:f.sha,encoding:"base64",content:Buffer.from(JSON.stringify(f.registry)).toString("base64")});
    }
    assert.equal(options.method,"PUT");
    f.attempts++;
    const body=JSON.parse(options.body);
    assert.equal(body.branch,"sandbox");
    if(f.failWrite>0){f.failWrite--;return new Response("",{status:502});}
    if(f.conflicts>0){f.conflicts--;return new Response("",{status:409});}
    if(f.beforeWrite){const hook=f.beforeWrite;f.beforeWrite=null;await hook(f,body);}
    if(body.sha!==f.sha) return new Response("",{status:409});
    f.registry=JSON.parse(Buffer.from(body.content,"base64").toString("utf8"));
    f.writes++;f.sha="synthetic-"+f.writes;f.commitMessages.push(body.message);
    if(f.loseWriteResponse>0){f.loseWriteResponse--;throw new Error("synthetic connection lost after write");}
    return Response.json({commit:{sha:f.sha}});
  };
  t.after(()=>{
    globalThis.fetch=previous;
    t.diagnostic(JSON.stringify({mock_writes:f.writes,write_attempts:f.attempts,registry_sha256:digest(JSON.stringify(f.registry)),
      counts:{users:f.registry?.users?.length,referrals:f.registry?.referrals?.length,deleted:f.registry?.deleted_users?.length},
      replies:f.responses.map(r=>({status:r.status,code:r.body?.error?.code,request_id:r.body?.request_id,
        deleted:r.body?.data?.deleted,completed:r.body?.data?.completed,commit:r.body?.data?.commit}))}));
  });
  f.call=async(path, options={})=>{
    const method=options.method||"POST";
    const id=options.id||"9001", pair=options.pair||pairs[id]||extra;
    const raw=options.raw!==undefined?options.raw:JSON.stringify(options.body??{});
    const nonce=options.nonce||randomUUID().replaceAll("-","");
    const timestamp=options.timestamp??Math.floor(Date.now()/1000);
    const headers={"content-type":options.contentType??"application/json","cf-connecting-ip":options.ip||randomUUID()};
    if(method==="POST"&&!options.unsigned){
      const canonical=["QRGAME-V1",method,path,String(timestamp),nonce,digest(raw)].join("\n");
      const sig=await webcrypto.subtle.sign({name:"ECDSA",hash:"SHA-256"},pair.privateKey,Buffer.from(canonical));
      Object.assign(headers,{"x-qr-id":id,"x-qr-timestamp":String(timestamp),"x-qr-nonce":nonce,"x-qr-signature":Buffer.from(sig).toString("base64url")});
    }
    if(options.idem)headers["idempotency-key"]=options.idem;
    const request=new Request("https://unit.invalid"+path,{method,headers,...(method==="POST"?{body:raw}:{})});
    const response=await worker.fetch(request,env);
    const answer={status:response.status,body:await response.json()};
    f.responses.push(answer);return answer;
  };
  f.del=(opts={})=>f.call("/v1/users/delete",{body:{id:"9001",public_key:pairs["9001"].publicKey},...opts});
  f.verify=(opts={})=>f.call("/v1/auth/verify",opts);
  f.register=(opts={})=>f.call("/v1/users/register",{id:"9006",pair:extra,body:{id:"9006",public_key:extra.publicKey,referred_by:"9005"},...opts});
  f.rotate=(opts={})=>f.call("/v1/auth/rotate-key",{body:{new_public_key:extra.publicKey},...opts});
  f.state=()=>env.RG_STATE.get(env.RG_STATE.idFromName("staging:"+mockRepo+":sandbox:"+mockPath));
  return f;
}
const code=(res,status,error)=>{assert.equal(res.status,status,JSON.stringify(res.body));if(error)assert.equal(res.body.error?.code,error);};
const success=(res,id="9001")=>{code(res,200);assert.equal(res.body.ok,true);assert.equal(res.body.data.deleted,true);assert.equal(res.body.data.completed,true);assert.equal(res.body.data.id,id);};
const gone=(f,id="9001")=>{
  assert.ok(!f.registry.users.some(u=>u.id===id||u.referred_by===id));
  assert.ok(!f.registry.referrals.some(e=>e.referrer_id===id||e.referee_id===id));
  assert.equal(f.registry.deleted_users.filter(d=>d.id_hash===hashId(id)).length,1);
};
test("T01 exclusão autenticada",async t=>{const f=fixture(t);success(await f.del());gone(f);assert.equal(f.writes,1);});
test("T02 assinatura inválida",async t=>{const f=fixture(t);code(await f.del({pair:pairs["9002"]}),401,"INVALID_SIGNATURE");assert.equal(f.writes,0);});
test("T03 terceiros",async t=>{const f=fixture(t);code(await f.del({body:{id:"9002"}}),403,"IDENTITY_MISMATCH");assert.equal(f.writes,0);});
test("T04 três indicações preservadas com lado nulo",async t=>{const f=fixture(t);const r=await f.del();success(r);assert.equal(r.body.data.referrals_anonymized,3);assert.deepEqual(f.registry.referrals.map(e=>e.event_id),baseRegistry.referrals.map(e=>e.event_id));assert.equal(f.registry.referrals[0].referee_id,null);assert.equal(f.registry.referrals[1].referrer_id,null);assert.equal(f.registry.referrals[2].referrer_id,null);assert.ok(f.registry.referrals.every(e=>e.anonymized));});
test("T05 preservar terceiros e limpar somente referred_by órfão",async t=>{const f=fixture(t);success(await f.del());const expected=baseRegistry.users.filter(u=>u.id!=="9001").map(u=>({...u,referred_by:u.referred_by==="9001"?null:u.referred_by}));assert.deepEqual(f.registry.users,expected);});
test("T06 repetição autenticada sem novo commit",async t=>{const f=fixture(t);const a=await f.del({idem:"repeat-0001"});success(a);const b=await f.del({idem:"repeat-0001"});success(b);assert.equal(b.body.data.already_deleted,true);assert.equal(a.body.data.deleted_at,b.body.data.deleted_at);assert.equal(f.writes,1);});
test("T07 falha escrita e retentativa pendente",async t=>{const f=fixture(t);f.failWrite=1;code(await f.del({idem:"retry-0001"}),502,"GITHUB_WRITE_FAILED");assert.equal((await f.storage.get("d:"+hashId("9001"))).status,"pending");code(await f.verify(),401,"ACCOUNT_DELETED");success(await f.del({idem:"retry-0001"}));gone(f);assert.equal((await f.storage.get("d:"+hashId("9001"))).status,"complete");});
test("T08 exclusões concorrentes",async t=>{const f=fixture(t);const results=await Promise.all([f.del(),f.del()]);results.forEach(r=>success(r));assert.equal(results.filter(r=>r.body.data.already_deleted).length,1);assert.equal(f.writes,1);gone(f);});
test("T09 autenticação após exclusão",async t=>{const f=fixture(t);success(await f.del());code(await f.verify(),401,"ACCOUNT_DELETED");});
test("T10 backup anterior com DO preservado",async t=>{const f=fixture(t);success(await f.del());f.registry=clone(baseRegistry);f.sha="restored";code(await f.verify(),401,"ACCOUNT_DELETED");success(await f.del());gone(f);});
test("T11 integridade e tombstone pseudonimizado",async t=>{const f=fixture(t);success(await f.del());gone(f);assert.equal(f.registry.version,2);assert.deepEqual(Object.keys(f.registry.deleted_users[0]).sort(),["deleted_at","id_hash","key_hash"]);assert.match(f.registry.deleted_users[0].key_hash,/^[0-9a-f]{64}$/);assert.ok(!JSON.stringify(f.registry.deleted_users).includes(pairs["9001"].publicKey));assert.ok(f.commitMessages.every(m=>!m.includes("9001")));});
test("T12 replay nonce inclusive exclusão",async t=>{const f=fixture(t);const nonce="fixed-nonce-000001";success(await f.del({nonce,idem:"repeat-0002"}));code(await f.del({nonce,idem:"repeat-0002"}),401,"REPLAY_DETECTED");});
test("T13 timestamp fora da janela",async t=>{const f=fixture(t);code(await f.del({timestamp:Math.floor(Date.now()/1000)-600}),401,"TIMESTAMP_OUT_OF_WINDOW");});
test("T14 recadastro chave antiga",async t=>{const f=fixture(t);success(await f.del());code(await f.register({id:"9001",pair:pairs["9001"],body:{id:"9001",public_key:pairs["9001"].publicKey}}),409,"ID_TOMBSTONED");});
test("T15 recadastro nova chave definitivamente proibido",async t=>{const f=fixture(t);success(await f.del());code(await f.register({id:"9001",pair:extra,body:{id:"9001",public_key:extra.publicKey}}),409,"ID_TOMBSTONED");assert.equal(f.writes,1);gone(f);});
test("T16 idempotência com corpo distinto",async t=>{const f=fixture(t);success(await f.del({idem:"same-key-0001"}));code(await f.del({idem:"same-key-0001",body:{id:"9001",public_key:pairs["9001"].publicKey,extra:true}}),409,"IDEMPOTENCY_KEY_REUSED");});
test("T17 Content-Type incorreto",async t=>{const f=fixture(t);code(await f.del({contentType:"text/plain"}),415,"UNSUPPORTED_MEDIA_TYPE");});
test("T18 GET em delete",async t=>{const f=fixture(t);code(await f.call("/v1/users/delete",{method:"GET"}),405,"METHOD_NOT_ALLOWED");});
test("T19 limite cinco por minuto",async t=>{const f=fixture(t);const old=Date.now;const n=old();Date.now=()=>n;try{for(let i=0;i<5;i++)success(await f.del({ip:"192.0.2.1"}));code(await f.del({ip:"192.0.2.1"}),429,"RATE_LIMITED");}finally{Date.now=old;}});
test("T20 registro sem campos monetários",async t=>{const f=fixture(t);code(await f.register(),201);success(await f.del());for(const u of f.registry.users)assert.ok(Object.keys(u).every(k=>["id","public_key","created_at","referred_by","key_rotated_at"].includes(k)));});
test("X01 cache não autentica pedido sem prova",async t=>{const f=fixture(t);success(await f.del({idem:"cache-000001"}));code(await f.del({idem:"cache-000001",unsigned:true}),401,"AUTH_HEADERS_MISSING");code(await f.del({idem:"cache-000001",pair:pairs["9002"]}),401,"INVALID_SIGNATURE");assert.equal(f.writes,1);});
test("X02 registro repetido e escopo separado por operação",async t=>{const f=fixture(t);const a=await f.register({idem:"scope-000001"});code(a,201);const b=await f.register({idem:"scope-000001"});code(b,201);assert.equal(a.body.data.referral.event_id,b.body.data.referral.event_id);success(await f.del({idem:"scope-000001"}));assert.equal(f.writes,2);});
test("X03 falha após persistir registro, antes da resposta",async t=>{const f=fixture(t);f.loseWriteResponse=1;code(await f.del(),500,"INTERNAL_ERROR");assert.equal((await f.storage.get("d:"+hashId("9001"))).status,"pending");gone(f);success(await f.del());assert.equal(f.writes,1);});
test("X04 conflito CAS revalida chave de titular",async t=>{const f=fixture(t);f.beforeWrite=async f=>{f.registry.users.find(u=>u.id==="9001").public_key=extra.publicKey;f.sha="changed-by-other-writer";};code(await f.del(),409,"IDENTITY_CHANGED");assert.equal(f.registry.users.find(u=>u.id==="9001").public_key,extra.publicKey);assert.equal(f.writes,0);});
test("X05 ID indisponível após perda DO com tombstone persistido",async t=>{const f=fixture(t);success(await f.del());f.storage.rows.clear();const check=await f.call("/v1/users/check",{body:{id:"9001"}});code(check,200);assert.equal(check.body.data.available,false);assert.equal(check.body.data.reason,"ID_TOMBSTONED");code(await f.register({id:"9001",body:{id:"9001",public_key:extra.publicKey}}),409,"ID_TOMBSTONED");assert.equal(f.writes,1);});
test("X06 registro ausente não é criado",async t=>{const f=fixture(t);f.exists=false;code(await f.register(),503,"REGISTRY_NOT_FOUND");code(await f.call("/v1/health",{method:"GET"}),503);assert.equal(f.writes,0);});
test("X07 registro corrompido não é sobrescrito",async t=>{const f=fixture(t);f.registry={version:99,users:[],referrals:[]};code(await f.del(),502,"REGISTRY_CORRUPT");assert.equal(f.writes,0);});
test("X08 perda DO com tombstone no registro",async t=>{const f=fixture(t);success(await f.del());f.storage.rows.clear();code(await f.verify(),401,"ACCOUNT_DELETED");success(await f.del());assert.equal(f.writes,1);});
test("X09 rotação e repetição por chave antiga",async t=>{const f=fixture(t);const first=await f.rotate({idem:"rotate-00001"});code(first,200);assert.equal(first.body.data.rotated,true);const repeated=await f.rotate({idem:"rotate-00001"});code(repeated,200);assert.equal(repeated.body.data.already_rotated,true);code(await f.verify(),401,"INVALID_SIGNATURE");code(await f.verify({pair:extra}),200);assert.equal(f.writes,1);});
test("X10 rotação concorrente com exclusão",async t=>{const f=fixture(t);const results=await Promise.all([f.rotate({idem:"rotate-00002"}),f.del()]);assert.equal(results.filter(r=>r.status===200).length,1);assert.equal(f.writes,1);});
test("X11 cursor composto com timestamps iguais",async t=>{const f=fixture(t);let cursor=fixedTime;const events=[];for(let i=0;i<3;i++){const r=await f.call("/v1/referrals/sync",{body:{since:cursor,limit:1}});code(r,200);events.push(...r.body.data.events.map(e=>e.event_id));cursor=r.body.data.cursor;if(i<2)assert.equal(r.body.data.has_more,true);else assert.equal(r.body.data.has_more,false);}assert.deepEqual(events,["e-01","e-02","e-03"]);});
test("X12 corpo UTF-8 multibyte excede bytes",async t=>{const f=fixture(t);code(await f.del({raw:JSON.stringify({padding:"é".repeat(5000)})}),413,"PAYLOAD_TOO_LARGE");assert.equal(f.writes,0);});
test("X13 sem pepper, sem DO, staging caminho real",async t=>{const f=fixture(t);delete f.env.TOMBSTONE_PEPPER;code(await f.del(),503,"REVOCATION_NOT_CONFIGURED");f.env.TOMBSTONE_PEPPER=pepper;const binding=f.env.RG_STATE;delete f.env.RG_STATE;code(await f.del(),503,"STATE_UNAVAILABLE");f.env.RG_STATE=binding;f.env.REGISTRY_REPO="dietasmilenares/json";f.env.REGISTRY_PATH="qr-game/registry.json";code(await f.del(),503,"UNSAFE_STAGING");assert.equal(f.addresses.length,0);});
test("X14 health raiz e envelope compatíveis",async t=>{const f=fixture(t);const r=await f.call("/v1/health",{method:"GET"});code(r,200);assert.equal(r.body.status,"ok");assert.equal(r.body.api_version,"1.3.3");assert.equal(r.body.schema_version,2);assert.equal(r.body.github.reachable,true);assert.equal(r.body.storage.durable_object,true);assert.equal(r.body.registry.path,mockPath);assert.equal(r.body.data.status,r.body.status);assert.ok(!("user_fields" in r.body.registry));});
test("X15 sync de terceiro mantém evento anonimizado",async t=>{const f=fixture(t);success(await f.del());const r=await f.call("/v1/referrals/sync",{id:"9002"});code(r,200);assert.equal(r.body.data.events[0].event_id,"e-02");assert.equal(r.body.data.events[0].referrer_id,null);assert.equal(r.body.data.events[0].referee_id,"9002");assert.equal(r.body.data.events[0].role,"referee");assert.equal(r.body.data.events[0].anonymized,true);});
test("X16 TTL de nonce e idempotência na leitura",async t=>{const f=fixture(t);const now=Math.floor(Date.now()/1000);const state=f.state();await f.storage.put("n:key:nonce",now-1);assert.equal(await state.consumeNonce("key","nonce",900),true);assert.equal(await state.consumeNonce("key","nonce",900),false);await f.storage.put("i:test",{reqHash:"a",expiresAt:now-1});assert.equal(await state.idemClaim("test","b"),"new");assert.equal(await state.idemClaim("test","c"),"conflict");});
test("X17 limpeza programada simulada",async t=>{const f=fixture(t);const now=Math.floor(Date.now()/1000);await f.storage.put("n:old",now-1);await f.storage.put("i:old",{expiresAt:now-1});await f.storage.put("rot:old",{expiresAt:now-1});await f.storage.put("rl:old",{expiresAt:now-1});await f.storage.put("n:live",now+1000);await f.state().alarm();for(const k of ["n:old","i:old","rot:old","rl:old"])assert.equal(await f.storage.get(k),undefined);assert.ok(await f.storage.get("n:live"));});
test("X18 DO inacessível limita antes de rede",async t=>{const f=fixture(t);f.env.RG_STATE.get=()=>{throw Error("synthetic unavailable");};code(await f.del(),503,"STATE_UNAVAILABLE");assert.equal(f.addresses.length,0);});
test("X19 USER_NOT_FOUND nunca confirma exclusão",async t=>{const f=fixture(t);f.registry.users=f.registry.users.filter(u=>u.id!=="9001");const r=await f.del();code(r,401,"USER_NOT_FOUND");assert.notEqual(r.body.data?.deleted,true);assert.equal(f.writes,0);});
test("X20 restaurar backup com chave anterior à rotação e revogação",async t=>{const f=fixture(t);code(await f.rotate(),200);success(await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}}));f.registry=clone(baseRegistry);f.sha="restored";code(await f.verify(),401,"ACCOUNT_DELETED");const r=await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}});success(r);gone(f);});
test("X21 ausência de confirmação após leitura inconsistente",async t=>{const f=fixture(t);f.beforeWrite=async()=>{f.failRead=1;};code(await f.del(),502,"GITHUB_READ_FAILED");assert.equal((await f.storage.get("d:"+hashId("9001"))).status,"pending");success(await f.del());gone(f);});
test("X22 múltiplas rotações e reconciliação do backup mais antigo",async t=>{const f=fixture(t);const third=await keys();code(await f.rotate(),200);code(await f.rotate({pair:extra,body:{new_public_key:third.publicKey}}),200);const proof=f.registry.users.find(u=>u.id==="9001").key_lineage;assert.equal(proof.tags.length,2);assert.ok(!JSON.stringify(proof).includes(pairs["9001"].publicKey));success(await f.del({pair:third,body:{id:"9001",public_key:third.publicKey}}));assert.equal(f.registry.deleted_users[0].lineage.tags.length,2);f.registry=clone(baseRegistry);f.sha="restored";success(await f.del({pair:third,body:{id:"9001",public_key:third.publicKey}}));gone(f);});
test("X23 chave desconhecida restaurada após exclusão não é removida",async t=>{const f=fixture(t);code(await f.rotate(),200);success(await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}}));f.registry=clone(baseRegistry);const unknown=await keys();f.registry.users.find(u=>u.id==="9001").public_key=unknown.publicKey;f.sha="unrecognized";const r=await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}});code(r,409,"IDENTITY_CHANGED");assert.notEqual(r.body.data?.deleted,true);assert.equal(f.registry.users.find(u=>u.id==="9001").public_key,unknown.publicKey);assert.equal(f.writes,2);});
test("X24 reconciliação com prova no registro após perda DO",async t=>{const f=fixture(t);code(await f.rotate(),200);success(await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}}));const tomb=clone(f.registry.deleted_users);f.registry=clone(baseRegistry);f.registry.deleted_users=tomb;f.sha="restored-with-tombstone";f.storage.rows.clear();code(await f.verify(),401,"ACCOUNT_DELETED");success(await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}}));gone(f);assert.equal(f.registry.deleted_users[0].lineage.seal,tomb[0].lineage.seal);});
test("X25 histórico ativo adulterado falha fechado",async t=>{const f=fixture(t);code(await f.rotate(),200);f.registry.users.find(u=>u.id==="9001").key_lineage.tags[0]="0".repeat(64);const r=await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}});code(r,409,"LINEAGE_CONFLICT");assert.equal(f.writes,1);assert.equal(await f.storage.get("d:"+hashId("9001")),undefined);});
test("X26 tombstone adulterado não autoriza reconciliação sem DO",async t=>{const f=fixture(t);code(await f.rotate(),200);success(await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}}));const tomb=clone(f.registry.deleted_users);tomb[0].lineage.tags[0]="0".repeat(64);f.registry=clone(baseRegistry);f.registry.deleted_users=tomb;f.sha="tampered";f.storage.rows.clear();const r=await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}});code(r,409,"LINEAGE_CONFLICT");assert.equal(f.writes,2);});
test("X27 chave predecessora não autentica nova exclusão",async t=>{const f=fixture(t);code(await f.rotate(),200);success(await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}}));f.registry=clone(baseRegistry);f.sha="restored";code(await f.del(),403,"IDENTITY_MISMATCH");assert.equal(f.writes,2);assert.equal(f.registry.users.length,5);});
test("X28 mesma chave ancestral com criação divergente não é removida",async t=>{const f=fixture(t);code(await f.rotate(),200);success(await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}}));f.registry=clone(baseRegistry);f.registry.users.find(u=>u.id==="9001").created_at="2026-02-01T00:00:00.000Z";f.sha="other-incarnation";code(await f.del({pair:extra,body:{id:"9001",public_key:extra.publicKey}}),409,"IDENTITY_CHANGED");assert.equal(f.writes,2);});
test("X29 rotação não persistida não cria prova de sucessão",async t=>{const f=fixture(t);f.failWrite=1;code(await f.rotate(),502,"GITHUB_WRITE_FAILED");assert.equal(f.registry.users.find(u=>u.id==="9001").key_lineage,undefined);assert.equal(f.registry.users.find(u=>u.id==="9001").public_key,pairs["9001"].publicKey);success(await f.del());gone(f);assert.equal(f.registry.deleted_users[0].lineage,undefined);});

test("P01 privacy redaction reachable behind an advanced reward cursor",async t=>{
 const f=fixture(t);
 const before=await f.call("/v1/referrals/sync",{id:"9002"});code(before,200);
 const cursor=before.body.data.cursor;success(await f.del());
 const ordinary=await f.call("/v1/referrals/sync",{id:"9002",body:{since:cursor}});code(ordinary,200);assert.equal(ordinary.body.data.events.length,0);
 const privacy=await f.call("/v1/referrals/privacy",{id:"9002",body:{event_ids:["e-01","e-02","e-03","missing"]}});code(privacy,200);
 assert.equal(privacy.body.data.privacy_version,1);assert.deepEqual(privacy.body.data.events.map(e=>e.event_id),["e-02"]);
 assert.equal(privacy.body.data.events[0].referrer_id,null);assert.equal(privacy.body.data.events[0].referee_id,"9002");assert.equal(f.writes,1);
 const repeat=await f.call("/v1/referrals/privacy",{id:"9002",body:{event_ids:["e-02"]}});code(repeat,200);assert.deepEqual(repeat.body.data.events,privacy.body.data.events);
});
test("P02 privacy authenticated and no disclosure of unrelated events",async t=>{
 const f=fixture(t);success(await f.del());
 code(await f.call("/v1/referrals/privacy",{unsigned:true,body:{event_ids:["e-02"]}}),401,"AUTH_HEADERS_MISSING");
 code(await f.call("/v1/referrals/privacy",{id:"9002",pair:extra,body:{event_ids:["e-02"]}}),401,"INVALID_SIGNATURE");
 const r=await f.call("/v1/referrals/privacy",{id:"9004",body:{event_ids:["e-01","e-02","e-03"]}});code(r,200);assert.deepEqual(r.body.data.events,[]);
 for(const ids of [[],["e-02","e-02"],Array.from({length:51},(_,i)=>"e-"+i),[123]]){
  code(await f.call("/v1/referrals/privacy",{id:"9002",body:{event_ids:ids}}),400,"INVALID_EVENT_IDS");
 }
 assert.equal(f.writes,1);
});
