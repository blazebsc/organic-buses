import assert from "node:assert";
import worker, { joinRideGuideVehicles, normalizeGtfsRt, parseJsonGtfsRtVehicles, parseRideGuideFeed, parseServiceAlerts, parseVehiclePositions } from "./src/index.js";

function varint(n) {
  const out = [];
  while (n > 127) {
    out.push((n & 0x7f) | 0x80);
    n = Math.floor(n / 128);
  }
  out.push(n);
  return out;
}
function tag(field, wire) {
  return varint(field * 8 + wire);
}
function bytesField(field, bytes) {
  return [...tag(field, 2), ...varint(bytes.length), ...bytes];
}
function strField(field, s) {
  return bytesField(field, [...new TextEncoder().encode(s)]);
}
function varintField(field, n) {
  return [...tag(field, 0), ...varint(n)];
}
function floatField(field, f) {
  const b = new ArrayBuffer(4);
  new DataView(b).setFloat32(0, f, true);
  return [...tag(field, 5), ...new Uint8Array(b)];
}

const trip = [...strField(1, "trip-42"), ...strField(5, "route-7")];
const pos = [...floatField(1, -40.35), ...floatField(2, 175.61), ...floatField(3, 90), ...floatField(5, 8.5)];
const vehicle = [...bytesField(1, trip), ...bytesField(2, pos), ...strField(7, "stop-9"), ...bytesField(8, strField(1, "bus-1")), ...varintField(5, 1798435000)];
const entity = [...strField(1, "e1"), ...bytesField(4, vehicle)];
const feed = Uint8Array.from(bytesField(2, entity));

const parsed = parseVehiclePositions(feed);
assert.strictEqual(parsed.length, 1);
assert.strictEqual(parsed[0].id, "bus-1");
assert.strictEqual(parsed[0].routeId, "route-7");
assert.strictEqual(parsed[0].tripId, "trip-42");
assert.strictEqual(parsed[0].nextStopId, "stop-9");
assert.ok(Math.abs(parsed[0].location.lat + 40.35) < 1e-4);
assert.ok(Math.abs(parsed[0].location.lon - 175.61) < 1e-4);
assert.strictEqual(parsed[0].speed, 8.5);
assert.strictEqual(parsed[0].time, 1798435000);

const jsonVehicles = parseJsonGtfsRtVehicles({
  header: { timestamp: 1798438511 },
  entity: [{
    id: "e1",
    vehicle: {
      trip: { trip_id: "t1", route_id: "r1" },
      position: { latitude: -37.7, longitude: 176.1, bearing: 22.5, speed: 12.5 },
      timestamp: 1798438511,
      stop_id: "s1",
      vehicle: { id: "v1" },
    },
  }],
});
assert.strictEqual(jsonVehicles.length, 1);
assert.strictEqual(jsonVehicles[0].id, "v1");
assert.strictEqual(jsonVehicles[0].routeId, "r1");
assert.strictEqual(jsonVehicles[0].tripId, "t1");
assert.strictEqual(jsonVehicles[0].time, 1798438511);
assert.ok(Math.abs(jsonVehicles[0].location.lat + 37.7) < 1e-4);

// Ride Guide sends vehicle positions and trip updates as separate protobuf frames.
const rgVp = [...bytesField(2, pos), ...bytesField(8, strField(1, "v1")), ...varintField(5, 1798438520)];
const rgTuTrip = [...strField(1, "t9"), ...strField(2, "00:00:00"), ...strField(5, "r9")];
const rgTu = [...bytesField(1, rgTuTrip), ...bytesField(3, strField(1, "v1"))];
const rgFeed = Uint8Array.from([
  ...bytesField(2, [...strField(1, "e-vp"), ...bytesField(4, rgVp)]),
  ...bytesField(2, [...strField(1, "e-tu"), ...bytesField(3, rgTu)]),
]);
const rg = parseRideGuideFeed(rgFeed);
assert.strictEqual(rg.vps.length, 1);
assert.strictEqual(rg.tus.length, 1);
const rgJoined = joinRideGuideVehicles(rg.vps, rg.tus, 43200);
assert.strictEqual(rgJoined.length, 1);
assert.strictEqual(rgJoined[0].routeId, "r9");
assert.strictEqual(rgJoined[0].tripId, "t9");
assert.strictEqual(rgJoined[0].time, 1798438520);

const gvp = [...bytesField(2, pos), ...bytesField(8, strField(1, "gv1")), ...varintField(5, 1798439000)];
const gtuTrip = [...strField(1, "gt9"), ...strField(2, "00:00:00"), ...strField(5, "gr9")];
const gtu = [...bytesField(1, gtuTrip), ...bytesField(3, strField(1, "gv1"))];
const gFeedVp = Uint8Array.from(bytesField(2, [...strField(1, "v1"), ...bytesField(4, gvp)]));
const gFeedTu = Uint8Array.from(bytesField(2, [...strField(1, "u1"), ...bytesField(3, gtu)]));
const gNorm = normalizeGtfsRt(gFeedVp, gFeedTu, "UTC");
assert.strictEqual(gNorm.length, 1);
assert.strictEqual(gNorm[0].routeId, "gr9");
assert.strictEqual(gNorm[0].tripId, "gt9");
assert.strictEqual(gNorm[0].time, 1798439000);

const alertTime = [...bytesField(1, varintField(2, 1798430000)), ...bytesField(2, strField(2, "route-9"))];
const alertMsg = [
  ...bytesField(1, alertTime),
  ...bytesField(5, strField(2, "route-9")),
  ...bytesField(10, bytesField(1, [...strField(1, "Detour on Route 9"), ...strField(2, "en")])),
  ...bytesField(11, bytesField(1, [...strField(1, "Use stop 12 instead"), ...strField(2, "en")])),
];
const alertFeed = Uint8Array.from(bytesField(2, [...strField(1, "a1"), ...bytesField(5, alertMsg)]));
const alerts = parseServiceAlerts(alertFeed);
assert.strictEqual(alerts.length, 1);
assert.strictEqual(alerts[0].id, "a1");
assert.strictEqual(alerts[0].header, "Detour on Route 9");
assert.strictEqual(alerts[0].description, "Use stop 12 instead");
assert.deepStrictEqual(alerts[0].routeIds, ["route-9"]);

const options = await worker.fetch(new Request("https://x/gtfsrt", { method: "OPTIONS" }), {}, {});
assert.strictEqual(options.status, 204);
assert.strictEqual(options.headers.get("Access-Control-Allow-Headers"), "*");

const blocked = await worker.fetch(new Request("https://x/feed?url=" + encodeURIComponent("https://example.com/gtfs.zip")), {}, {});
assert.strictEqual(blocked.status, 403);

// Keyed feed pass-through: upstream key is sent as header or query parameter and never echoed.
const origFetch = globalThis.fetch;
let seenUrl = "";
let seenHeaders = {};
globalThis.fetch = async (target, init = {}) => {
  seenUrl = String(target);
  seenHeaders = init.headers || {};
  return new Response(gFeedVp, { status: 200, headers: { "Content-Type": "application/x-protobuf" } });
};
try {
  const qs = new URLSearchParams({ url: "https://rt.example/vp", tz: "UTC", keyParam: "Authorization", keyIn: "header" });
  const headerResp = await worker.fetch(
    new Request("https://x/gtfsrt?" + qs, { headers: { "X-Upstream-Key": "secret-key" } }),
    {},
    {},
  );
  assert.strictEqual(headerResp.status, 200);
  assert.strictEqual(seenHeaders.Authorization, "secret-key");
  assert.ok(!seenUrl.includes("secret-key"));
  const qs2 = new URLSearchParams({ url: "https://rt.example/vp", tz: "UTC", keyParam: "api_key", keyIn: "query" });
  await worker.fetch(new Request("https://x/gtfsrt?" + qs2, { headers: { "X-Upstream-Key": "q-secret" } }), {}, {});
  assert.ok(seenUrl.includes("api_key=q-secret"));
} finally {
  globalThis.fetch = origFetch;
}

// Crowdsourced crowding: POST a report into a fake KV, then read it back aggregated.
const kvStore = new Map();
const fakeKv = {
  async get(key) { return kvStore.get(key) ?? null; },
  async put(key, value) { kvStore.set(key, value); },
};
const reportResp = await worker.fetch(new Request("https://x/crowding/report", {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ routeId: "route-42", level: 3 }),
}), { CROWD_KV: fakeKv }, {});
assert.strictEqual(reportResp.status, 200);
assert.strictEqual((await reportResp.json()).ok, true);
const badReport = await worker.fetch(new Request("https://x/crowding/report", {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ routeId: "route-42", level: 9 }),
}), { CROWD_KV: fakeKv }, {});
assert.strictEqual(badReport.status, 400);
const crowdResp = await worker.fetch(new Request("https://x/crowding?routes=route-42"), { CROWD_KV: fakeKv }, {});
assert.strictEqual(crowdResp.status, 200);
const crowdData = await crowdResp.json();
assert.strictEqual(crowdData.routes["route-42"].level, 3);
assert.strictEqual(crowdData.routes["route-42"].label, "Packed");
assert.strictEqual(crowdData.routes["route-42"].reports, 1);

// Repeated votes from the same client update their vote instead of inflating the count.
const repeatResp = await worker.fetch(new Request("https://x/crowding/report", {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ routeId: "route-42", level: 1 }),
}), { CROWD_KV: fakeKv }, {});
assert.strictEqual(repeatResp.status, 200);
const repeatData = await (await worker.fetch(new Request("https://x/crowding?routes=route-42"), { CROWD_KV: fakeKv }, {})).json();
assert.strictEqual(repeatData.routes["route-42"].reports, 1);
assert.strictEqual(repeatData.routes["route-42"].level, 1);
assert.strictEqual(repeatData.routes["route-42"].label, "Seats available");
const otherResp = await worker.fetch(new Request("https://x/crowding/report", {
  method: "POST",
  headers: { "Content-Type": "application/json", "CF-Connecting-IP": "203.0.113.9" },
  body: JSON.stringify({ routeId: "route-42", level: 3 }),
}), { CROWD_KV: fakeKv }, {});
assert.strictEqual(otherResp.status, 200);
const otherData = await (await worker.fetch(new Request("https://x/crowding?routes=route-42"), { CROWD_KV: fakeKv }, {})).json();
assert.strictEqual(otherData.routes["route-42"].reports, 2);
assert.strictEqual(otherData.routes["route-42"].level, 2);

const health = await worker.fetch(new Request("https://x/"), {}, {});
assert.strictEqual(health.status, 200);
const h = await health.json();
assert.strictEqual(h.regions.auckland, false);
const missing = await worker.fetch(new Request("https://x/vehicles?region=wellington"), {}, {});
assert.strictEqual(missing.status, 503);
const badRt = await worker.fetch(new Request("https://x/gtfsrt?url=ftp://bad"), {}, {});
assert.strictEqual(badRt.status, 400);
const unknown = await worker.fetch(new Request("https://x/vehicles?region=nowhere"), {}, {});
assert.strictEqual(unknown.status, 404);
const staticMissing = await worker.fetch(new Request("https://x/static/canterbury.zip"), {}, {});
assert.strictEqual(staticMissing.status, 503);
console.log("live-proxy tests OK");
