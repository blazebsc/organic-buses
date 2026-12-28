import assert from "node:assert";
import worker, { parseVehiclePositions } from "./src/index.js";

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

const health = await worker.fetch(new Request("https://x/"), {}, {});
assert.strictEqual(health.status, 200);
const h = await health.json();
assert.strictEqual(h.regions.auckland, false);
const missing = await worker.fetch(new Request("https://x/vehicles?region=wellington"), {}, {});
assert.strictEqual(missing.status, 503);
const unknown = await worker.fetch(new Request("https://x/vehicles?region=nowhere"), {}, {});
assert.strictEqual(unknown.status, 404);
const staticMissing = await worker.fetch(new Request("https://x/static/canterbury.zip"), {}, {});
assert.strictEqual(staticMissing.status, 503);
console.log("live-proxy tests OK");
