// Optional feed proxy for Organic Buses. Holds the agency API keys as Worker secrets
// and exposes normalised vehicle positions as JSON. Nothing here is required by the app.

const UPSTREAMS = {
  auckland: {
    url: "https://api.at.govt.nz/realtime/legacy/",
    keyEnv: "AT_KEY",
    headers: (env) => ({
      Accept: "application/x-protobuf",
      "Ocp-Apim-Subscription-Key": env.AT_KEY,
    }),
  },
  wellington: {
    url: "https://api.opendata.metlink.org.nz/v1/gtfs-rt/vehiclepositions",
    keyEnv: "METLINK_KEY",
    headers: (env) => ({
      Accept: "application/x-protobuf",
      "x-api-key": env.METLINK_KEY,
    }),
  },
  canterbury: {
    url: "https://apis.metroinfo.co.nz/rti/gtfsrt/v1/vehicle-positions.pb",
    keyEnv: "METRO_KEY",
    headers: (env) => ({
      Accept: "application/x-protobuf",
      "Ocp-Apim-Subscription-Key": env.METRO_KEY,
    }),
  },
};

// Public keyless JSON feeds (Bay of Plenty Baybus, Taranaki Te Pahi).
const JSON_UPSTREAMS = {
  bayofplenty: "https://www.baybus.co.nz/api/v1/gtfs-rt/vehiclepositions",
  taranaki: "https://www.tepahi.govt.nz/api/v1/gtfs-rt/vehiclepositions",
};

// Ride Guide (Radiola) realtime WebSocket organisations: Waikato/BUSIT, Nelson eBus, Hawke's Bay goBay.
const RIDEGUIDE_ORGS = { northland: 104, waikato: 103, nelson: 105, hawkesbay: 111, gisborne: 432, southland: 728 };
const MATTERSOFT_OTAGO_WS = "https://orc.mattersoft.fi/timetable/websocket/all?map";

function readVarint(bytes, pos) {
  let value = 0;
  let mul = 1;
  let b;
  do {
    if (pos >= bytes.length) throw new Error("truncated varint");
    b = bytes[pos++];
    value += (b & 0x7f) * mul;
    mul *= 128;
  } while (b & 0x80);
  return [value, pos];
}

function fields(bytes) {
  const out = [];
  let pos = 0;
  while (pos < bytes.length) {
    let key;
    [key, pos] = readVarint(bytes, pos);
    const field = Math.floor(key / 8);
    const wire = key & 7;
    if (wire === 0) {
      let v;
      [v, pos] = readVarint(bytes, pos);
      out.push({ field, wire, v });
    } else if (wire === 1) {
      out.push({ field, wire, v: bytes.subarray(pos, pos + 8) });
      pos += 8;
    } else if (wire === 2) {
      let len;
      [len, pos] = readVarint(bytes, pos);
      out.push({ field, wire, v: bytes.subarray(pos, pos + len) });
      pos += len;
    } else if (wire === 5) {
      out.push({ field, wire, v: bytes.subarray(pos, pos + 4) });
      pos += 4;
    } else {
      throw new Error("unsupported wire type " + wire);
    }
  }
  return out;
}

function first(msg, field) {
  for (const f of msg) if (f.field === field) return f;
  return null;
}

function all(msg, field) {
  const out = [];
  for (const f of msg) if (f.field === field) out.push(f);
  return out;
}

const decoder = new TextDecoder();

function text(b) {
  return decoder.decode(b);
}

function float(b) {
  return new DataView(b.buffer, b.byteOffset, 4).getFloat32(0, true);
}

/** Minimal GTFS-RT FeedMessage decoder, vehicle positions only. */
function hmsToSeconds(s) {
  const m = /^(\d+):(\d+):(\d+)/.exec(s || "");
  return m ? Number(m[1]) * 3600 + Number(m[2]) * 60 + Number(m[3]) : -1;
}

function aucklandSecondsNow() {
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Pacific/Auckland", hour: "2-digit", minute: "2-digit", second: "2-digit", hour12: false,
  }).formatToParts(new Date());
  const get = (t) => Number((parts.find((p) => p.type === t) || {}).value || 0);
  return (get("hour") % 24) * 3600 + get("minute") * 60 + get("second");
}

function bestTripUpdate(list, nowSecs) {
  let best = null;
  let bestStart = -1;
  for (const t of list) {
    const secs = hmsToSeconds(t.startTime);
    if (secs >= 0 && secs <= nowSecs && secs > bestStart) { best = t; bestStart = secs; }
  }
  if (!best) {
    let earliest = Infinity;
    for (const t of list) {
      const secs = hmsToSeconds(t.startTime);
      if (best === null || (secs >= 0 && secs < earliest)) { best = t; earliest = secs; }
    }
  }
  return best;
}

export function parseVehiclePositions(buffer) {
  const bytes = buffer instanceof Uint8Array ? buffer : new Uint8Array(buffer);
  const feed = fields(bytes);
  const entities = all(feed, 2).filter((e) => e.wire === 2);

  const tripUpdatesByVehicle = new Map();
  for (const ent of entities) {
    const entFields = fields(ent.v);
    const tuField = first(entFields, 3);
    if (!tuField) continue;
    const tf = fields(tuField.v);
    const tripField = first(tf, 1);
    const vehField = first(tf, 3);
    if (!tripField || !vehField) continue;
    const tripFields = fields(tripField.v);
    const t = first(tripFields, 1);
    const st = first(tripFields, 2);
    const r = first(tripFields, 5);
    const vehFields = fields(vehField.v);
    const vidField = first(vehFields, 1);
    if (!vidField) continue;
    const vehicleId = text(vidField.v);
    const entry = {
      tripId: t ? text(t.v) : "",
      routeId: r ? text(r.v) : "",
      startTime: st ? text(st.v) : "",
    };
    if (!tripUpdatesByVehicle.has(vehicleId)) tripUpdatesByVehicle.set(vehicleId, []);
    tripUpdatesByVehicle.get(vehicleId).push(entry);
  }

  const nowSecs = aucklandSecondsNow();
  const vehicles = [];
  for (const ent of entities) {
    const entFields = fields(ent.v);
    const entityId = first(entFields, 1);
    const vpField = first(entFields, 4);
    if (!vpField) continue;
    const vp = fields(vpField.v);
    const tripField = first(vp, 1);
    let tripId = "";
    let routeId = "";
    if (tripField) {
      const tf = fields(tripField.v);
      const t = first(tf, 1);
      if (t) tripId = text(t.v);
      const r = first(tf, 5);
      if (r) routeId = text(r.v);
    }
    const posField = first(vp, 2);
    if (!posField) continue;
    const pf = fields(posField.v);
    const latF = first(pf, 1);
    const lonF = first(pf, 2);
    if (!latF || !lonF) continue;
    const bearingF = first(pf, 3);
    const speedF = first(pf, 5);
    const stopF = first(vp, 7);
    const timeF = first(vp, 5);
    const vehField = first(vp, 8);
    let vehicleId = "";
    if (vehField) {
      const vf = fields(vehField.v);
      const vid = first(vf, 1);
      if (vid) vehicleId = text(vid.v);
    }
    if (!vehicleId && entityId) vehicleId = text(entityId.v);
    if ((!tripId || !routeId) && vehicleId) {
      const updates = tripUpdatesByVehicle.get(vehicleId);
      if (updates && updates.length) {
        const chosen = bestTripUpdate(updates, nowSecs);
        if (chosen) {
          if (!tripId) tripId = chosen.tripId;
          if (!routeId) routeId = chosen.routeId;
        }
      }
    }
    vehicles.push({
      id: vehicleId,
      routeId,
      tripId,
      headsign: "",
      location: { lat: float(latF.v), lon: float(lonF.v) },
      speed: speedF ? float(speedF.v) : 0,
      heading: bearingF ? float(bearingF.v) : 0,
      nextStopId: stopF ? text(stopF.v) : "",
      scheduleAdherance: 0,
      time: timeF ? timeF.v : 0,
    });
  }
  return vehicles;
}

export function parseJsonGtfsRtVehicles(obj) {
  const entities = (obj && Array.isArray(obj.entity)) ? obj.entity : [];
  const out = [];
  for (const ent of entities) {
    const v = ent && ent.vehicle;
    if (!v) continue;
    const trip = v.trip || {};
    const pos = v.position || {};
    const lat = Number(pos.latitude);
    const lon = Number(pos.longitude);
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;
    const veh = v.vehicle || {};
    const id = veh.id != null ? String(veh.id) : (ent.id != null ? String(ent.id) : "");
    const rawTime = v.timestamp != null ? Number(v.timestamp) : Number((obj.header || {}).timestamp || 0);
    out.push({
      id,
      routeId: trip.route_id != null ? String(trip.route_id) : "",
      tripId: trip.trip_id != null ? String(trip.trip_id) : "",
      headsign: "",
      location: { lat, lon },
      speed: Number(pos.speed) || 0,
      heading: Number(pos.bearing) || 0,
      nextStopId: v.stop_id != null ? String(v.stop_id) : "",
      scheduleAdherance: 0,
      time: Number.isFinite(rawTime) ? Math.floor(rawTime) : 0,
    });
  }
  return out;
}

export function parseRideGuideFeed(buffer) {
  const bytes = buffer instanceof Uint8Array ? buffer : new Uint8Array(buffer);
  const feed = fields(bytes);
  const vps = [];
  const tus = [];
  for (const ent of all(feed, 2)) {
    if (ent.wire !== 2) continue;
    const ef = fields(ent.v);
    const vpF = first(ef, 4);
    if (vpF) {
      const vp = fields(vpF.v);
      const posF = first(vp, 2);
      if (posF) {
        const pf = fields(posF.v);
        const latF = first(pf, 1);
        const lonF = first(pf, 2);
        if (latF && lonF) {
          const vehF = first(vp, 8);
          let id = "";
          if (vehF) {
            const vf = fields(vehF.v);
            const idF = first(vf, 1);
            if (idF) id = text(idF.v);
          }
          if (!id) {
            const idF = first(ef, 1);
            if (idF) id = text(idF.v);
          }
          const timeF = first(vp, 5);
          const bearingF = first(pf, 3);
          const speedF = first(pf, 5);
          if (id) {
            vps.push({
              id,
              lat: float(latF.v),
              lon: float(lonF.v),
              heading: bearingF ? float(bearingF.v) : 0,
              speed: speedF ? float(speedF.v) : 0,
              time: timeF ? timeF.v : 0,
            });
          }
        }
      }
    }
    const tuF = first(ef, 3);
    if (tuF) {
      const tu = fields(tuF.v);
      const tripF = first(tu, 1);
      const vehF = first(tu, 3);
      if (!tripF || !vehF) continue;
      const vf = fields(vehF.v);
      const vidF = first(vf, 1);
      if (!vidF) continue;
      const tf = fields(tripF.v);
      const t = first(tf, 1);
      const st = first(tf, 2);
      const r = first(tf, 5);
      tus.push({
        vehicleId: text(vidF.v),
        tripId: t ? text(t.v) : "",
        routeId: r ? text(r.v) : "",
        startTime: st ? text(st.v) : "",
      });
    }
  }
  return { vps, tus };
}

export function joinRideGuideVehicles(vps, tus, nowSecs = aucklandSecondsNow()) {
  const byVeh = new Map();
  for (const t of tus) {
    if (!t.vehicleId) continue;
    if (!byVeh.has(t.vehicleId)) byVeh.set(t.vehicleId, []);
    byVeh.get(t.vehicleId).push(t);
  }
  return vps.map((v) => {
    const updates = byVeh.get(v.id) || [];
    const chosen = updates.length ? bestTripUpdate(updates, nowSecs) : null;
    return {
      id: v.id,
      routeId: chosen ? chosen.routeId : "",
      tripId: chosen ? chosen.tripId : "",
      headsign: "",
      location: { lat: v.lat, lon: v.lon },
      speed: v.speed || 0,
      heading: v.heading || 0,
      nextStopId: "",
      scheduleAdherance: 0,
      time: v.time || 0,
    };
  });
}

async function inflateRaw(bytes) {
  const stream = new Blob([bytes]).stream().pipeThrough(new DecompressionStream("deflate-raw"));
  return new Uint8Array(await new Response(stream).arrayBuffer());
}

function binaryBytes(raw) {
  if (raw instanceof ArrayBuffer) return new Uint8Array(raw);
  if (ArrayBuffer.isView(raw)) return new Uint8Array(raw.buffer, raw.byteOffset, raw.byteLength);
  return null;
}

async function openWebSocket(url, extraHeaders = {}) {
  const resp = await fetch(url, { headers: { "User-Agent": "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Safari/537.36", ...extraHeaders, Upgrade: "websocket" } });
  const ws = resp.webSocket;
  if (!ws) throw new Error("websocket upgrade failed (" + resp.status + ") " + (await resp.text()).slice(0, 120));
  ws.accept();
  return ws;
}

async function fetchRideGuide(orgId) {
  const ws = await openWebSocket("https://rti.ride.guide/", { Origin: "https://app.ride.guide", Referer: "https://app.ride.guide/" });
  return await new Promise((resolve, reject) => {
    let vps = null;
    let tus = null;
    let frames = 0;
    let done = false;
    let idleTimer = null;
    const finish = (err) => {
      if (done) return;
      done = true;
      clearTimeout(timer);
      clearTimeout(idleTimer);
      try { ws.close(); } catch {}
      if (err && frames === 0) reject(err);
      else resolve(joinRideGuideVehicles(vps || [], tus || []));
    };
    const timer = setTimeout(() => finish(), 6000);
    const armIdle = () => {
      clearTimeout(idleTimer);
      idleTimer = setTimeout(() => finish(), 700);
    };
    ws.addEventListener("message", async (event) => {
      if (done) return;
      try {
        const raw = event.data;
        let bytes;
        if (typeof raw === "string") bytes = new TextEncoder().encode(raw);
        else if (binaryBytes(raw)) bytes = binaryBytes(raw);
        else if (raw && typeof raw.arrayBuffer === "function") bytes = new Uint8Array(await raw.arrayBuffer());
        if (!bytes) return;
        frames++;
        const parsed = parseRideGuideFeed(await inflateRaw(bytes));
        if (parsed.vps.length) vps = parsed.vps;
        if (parsed.tus.length) tus = parsed.tus;
        if (vps && tus) finish();
        else armIdle();
      } catch (e) {
        // ignore malformed frame
      }
    });
    ws.addEventListener("error", () => finish(new Error("ride guide websocket error")));
    ws.addEventListener("close", () => { if (!done && frames > 0) finish(); });
    ws.send(JSON.stringify({ organisationId: orgId, feedTypes: ["VEHICLE_POSITIONS", "TRIP_UPDATES"], encoding: "deflate-raw" }));
  });
}

async function fetchMattersoftOtago() {
  const ws = await openWebSocket(MATTERSOFT_OTAGO_WS);
  return await new Promise((resolve, reject) => {
    const byId = new Map();
    let done = false;
    const finish = (err) => {
      if (done) return;
      done = true;
      clearTimeout(timer);
      try { ws.close(); } catch {}
      if (err && byId.size === 0) reject(err);
      else resolve([...byId.values()]);
    };
    const timer = setTimeout(() => finish(), 1800);
    ws.addEventListener("message", (event) => {
      try {
        const raw = event.data;
        let str;
        if (typeof raw === "string") str = raw;
        else if (raw instanceof ArrayBuffer) str = new TextDecoder().decode(raw);
        else if (ArrayBuffer.isView(raw)) str = new TextDecoder().decode(new Uint8Array(raw.buffer, raw.byteOffset, raw.byteLength));
        else str = String(raw);
        for (const part of str.split("|")) {
          if (!part.startsWith("V_")) continue;
          const obj = JSON.parse(part.slice(2));
          if (!obj || !obj.vehicleId || !obj.vehicleLocation) continue;
          const loc = obj.vehicleLocation.location || {};
          const lat = Number(loc.latitude);
          const lon = Number(loc.longitude);
          if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;
          const fullTrip = obj.tripId != null ? String(obj.tripId) : "";
          byId.set(String(obj.vehicleId), {
            id: String(obj.vehicleId),
            routeId: obj.lineNumber != null ? String(obj.lineNumber) : "",
            tripId: fullTrip.includes("_") ? fullTrip.split("_")[0] : fullTrip,
            headsign: "",
            location: { lat, lon },
            speed: 0,
            heading: Number(obj.vehicleLocation.heading || 0),
            nextStopId: "",
            scheduleAdherance: 0,
            time: Math.floor(Date.now() / 1000),
          });
        }
      } catch (e) {
        // ignore malformed frame
      }
    });
    ws.addEventListener("error", () => finish(new Error("mattersoft websocket error")));
    ws.send("V_ALL");
  });
}

async function fetchJsonUpstream(url) {
  const upstream = await fetch(url, { headers: { Accept: "application/json", "User-Agent": "organic-buses-live-proxy" } });
  if (!upstream.ok) throw new Error("upstream returned " + upstream.status);
  return parseJsonGtfsRtVehicles(await upstream.json());
}

const HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Content-Type": "application/json; charset=utf-8",
};

function json(body, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: HEADERS });
}

export default {
  async fetch(request, env = {}) {
    const url = new URL(request.url);
    if (url.pathname === "/" || url.pathname === "/health") {
      return json({
        service: "organic-buses-live-proxy",
        regions: {
          auckland: Boolean(env.AT_KEY),
          wellington: Boolean(env.METLINK_KEY),
          canterbury: Boolean(env.METRO_KEY),
        },
      });
    }
    if (url.pathname === "/static/canterbury.zip") {
      if (!env.METRO_KEY) return json({ error: "METRO_KEY is not configured" }, 503);
      try {
        const upstream = await fetch("https://apis.metroinfo.co.nz/rti/gtfs/v1/gtfs.zip", {
          headers: { "Ocp-Apim-Subscription-Key": env.METRO_KEY },
        });
        if (!upstream.ok) return json({ error: "upstream returned " + upstream.status }, 502);
        return new Response(upstream.body, {
          status: 200,
          headers: {
            "Content-Type": "application/zip",
            "Cache-Control": "public, max-age=21600",
            "Access-Control-Allow-Origin": "*",
          },
        });
      } catch (e) {
        return json({ error: "upstream fetch failed", detail: String(e) }, 502);
      }
    }
    if (url.pathname === "/vehicles") {
      const regionId = (url.searchParams.get("region") || "").toLowerCase();
      try {
        if (JSON_UPSTREAMS[regionId]) return json(await fetchJsonUpstream(JSON_UPSTREAMS[regionId]));
        if (RIDEGUIDE_ORGS[regionId]) return json(await fetchRideGuide(RIDEGUIDE_ORGS[regionId]));
        if (regionId === "otago") return json(await fetchMattersoftOtago());
      } catch (e) {
        return json({ error: "upstream fetch failed", detail: String(e) }, 502);
      }
      const up = UPSTREAMS[regionId];
      if (!up) return json({ error: "unknown region" }, 404);
      if (!env[up.keyEnv]) return json({ error: up.keyEnv + " is not configured" }, 503);
      let upstream;
      try {
        upstream = await fetch(up.url, { headers: up.headers(env) });
      } catch (e) {
        return json({ error: "upstream fetch failed", detail: String(e) }, 502);
      }
      if (!upstream.ok) return json({ error: "upstream returned " + upstream.status }, 502);
      try {
        const buf = await upstream.arrayBuffer();
        return json(parseVehiclePositions(buf));
      } catch (e) {
        return json({ error: "could not parse GTFS-RT", detail: String(e) }, 502);
      }
    }
    return json({ error: "not found" }, 404);
  },
};
