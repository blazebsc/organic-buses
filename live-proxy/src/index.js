import { FEED_HOSTS } from "./feed-hosts.js";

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
  let value = 0n;
  let mul = 1n;
  let b;
  let count = 0;
  do {
    if (pos >= bytes.length) throw new Error("truncated varint");
    b = bytes[pos++];
    value += BigInt(b & 0x7f) * mul;
    mul <<= 7n;
    count++;
  } while (b & 0x80);
  // Negative int32 values (such as GTFS-RT delays) are encoded as 10-byte two's complement varints.
  const out = count >= 6 && value > 0x7fffffffn ? Number(BigInt.asIntN(32, value)) : Number(value);
  return [out, pos];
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

const ALERT_EFFECTS = {
  1: "NO_SERVICE", 2: "REDUCED_SERVICE", 3: "SIGNIFICANT_DELAYS", 4: "DETOUR",
  5: "ADDITIONAL_SERVICE", 6: "MODIFIED_SERVICE", 7: "OTHER_EFFECT", 8: "UNKNOWN_EFFECT",
  9: "STOP_MOVED", 10: "NO_EFFECT", 11: "ACCESSIBILITY_ISSUE",
};
const ALERT_CAUSES = {
  1: "UNKNOWN_CAUSE", 2: "OTHER_CAUSE", 3: "TECHNICAL_PROBLEM", 4: "STRIKE", 5: "DEMONSTRATION",
  6: "ACCIDENT", 7: "HOLIDAY", 8: "WEATHER", 9: "MAINTENANCE", 10: "CONSTRUCTION",
  11: "POLICE_ACTIVITY", 12: "MEDICAL_EMERGENCY",
};

function cleanAlertText(value) {
  return String(value || "")
    .replace(/&#13;|&#x0*d;/gi, "")
    .replace(/&#10;|&#x0*a;/gi, "\n")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&#x27;/g, "'")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&amp;/g, "&")
    .replace(/<[^>]+>/g, "")
    .replace(/[ \t]+\n/g, "\n")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

function translatedText(field) {
  if (!field) return "";
  let fallback = "";
  for (const tr of all(fields(field.v), 1)) {
    const tf = fields(tr.v);
    const txt = first(tf, 1);
    if (!txt) continue;
    const value = cleanAlertText(text(txt.v));
    const lang = first(tf, 2);
    if (lang && text(lang.v).toLowerCase().startsWith("en")) return value;
    if (!fallback) fallback = value;
  }
  return fallback;
}

function parseAlertEntity(entFields) {
  const idF = first(entFields, 1);
  const alertF = first(entFields, 5);
  if (!alertF) return null;
  const alert = fields(alertF.v);
  let start = 0;
  let end = 0;
  for (const period of all(alert, 1)) {
    const pf = fields(period.v);
    const st = first(pf, 1);
    const en = first(pf, 2);
    if (st && typeof st.v === "number") start = st.v;
    if (en && typeof en.v === "number") end = en.v;
    if (start || end) break;
  }
  const routeIds = [];
  const stopIds = [];
  for (const ie of all(alert, 5)) {
    const ef = fields(ie.v);
    const r = first(ef, 2);
    const st = first(ef, 5);
    if (r) routeIds.push(text(r.v));
    if (st) stopIds.push(text(st.v));
  }
  const causeF = first(alert, 6);
  const effectF = first(alert, 7);
  const header = translatedText(first(alert, 10));
  const description = translatedText(first(alert, 11));
  if (!header && !description) return null;
  return {
    id: idF ? text(idF.v) : "",
    header,
    description,
    effect: effectF ? (ALERT_EFFECTS[effectF.v] || String(effectF.v)) : "",
    cause: causeF ? (ALERT_CAUSES[causeF.v] || String(causeF.v)) : "",
    routeIds,
    stopIds,
    start: start || 0,
    end: end || 0,
  };
}

export function parseServiceAlerts(buffer) {
  const bytes = buffer instanceof Uint8Array ? buffer : new Uint8Array(buffer);
  const feed = fields(bytes);
  const out = [];
  for (const ent of all(feed, 2)) {
    if (ent.wire !== 2) continue;
    const a = parseAlertEntity(fields(ent.v));
    if (a) out.push(a);
  }
  return out;
}

export function parseJsonGtfsRtAlerts(obj) {
  const entities = (obj && Array.isArray(obj.entity)) ? obj.entity : [];
  const out = [];
  for (const ent of entities) {
    const a = ent && ent.alert;
    if (!a) continue;
    const pickText = (v) => {
      if (!v) return "";
      if (typeof v === "string") return v;
      if (Array.isArray(v.translation)) {
        const en = v.translation.find((t) => String(t.language || "").toLowerCase().startsWith("en"));
        const t = en || v.translation[0];
        return t && t.text ? cleanAlertText(String(t.text)) : "";
      }
      return "";
    };
    const header = pickText(a.header_text || a.headerText);
    const description = pickText(a.description_text || a.descriptionText);
    if (!header && !description) continue;
    const period = (a.active_period || a.activePeriod || [])[0] || {};
    const routes = [];
    const stops = [];
    for (const ie of (a.informed_entity || a.informedEntity || [])) {
      if (ie.route_id || ie.routeId) routes.push(String(ie.route_id || ie.routeId));
      if (ie.stop_id || ie.stopId) stops.push(String(ie.stop_id || ie.stopId));
    }
    out.push({
      id: ent.id != null ? String(ent.id) : "",
      header,
      description,
      effect: String(a.effect || ""),
      cause: String(a.cause || ""),
      routeIds: routes,
      stopIds: stops,
      start: Number(period.start || 0),
      end: Number(period.end || 0),
    });
  }
  return out;
}

async function fetchAlerts(url) {
  const resp = await fetch(url, {
    headers: { Accept: "*/*", "Accept-Encoding": "identity", "User-Agent": "OrganicBuses/1.0 Alerts" },
  });
  if (!resp.ok) throw new Error("alerts upstream returned " + resp.status);
  const bytes = await readBodyBytes(resp);
  if (looksLikeJson(bytes)) return parseJsonGtfsRtAlerts(JSON.parse(new TextDecoder().decode(bytes)));
  return parseServiceAlerts(bytes);
}

function secondsNowInZone(tz) {
  try {
    const parts = new Intl.DateTimeFormat("en-GB", {
      timeZone: tz || "UTC", hour: "2-digit", minute: "2-digit", second: "2-digit", hour12: false,
    }).formatToParts(new Date());
    const get = (t) => Number((parts.find((p) => p.type === t) || {}).value || 0);
    return (get("hour") % 24) * 3600 + get("minute") * 60 + get("second");
  } catch (e) {
    return Math.floor((Date.now() % 86400000) / 1000);
  }
}

function tripUpdateDelay(tuFields) {
  for (const stuF of all(tuFields, 2)) {
    if (stuF.wire !== 2) continue;
    const stu = fields(stuF.v);
    for (const fnum of [2, 3]) {
      const ev = first(stu, fnum);
      if (!ev) continue;
      const ef = fields(ev.v);
      const d = first(ef, 1);
      if (d && typeof d.v === "number") return d.v;
    }
  }
  return 0;
}

/** Normalise standard GTFS-RT VehiclePositions + optional TripUpdates protobuf feeds. */
export function normalizeGtfsRt(vpBytes, tuBytes, tz = "UTC") {
  const vps = [];
  const vpFeed = fields(vpBytes instanceof Uint8Array ? vpBytes : new Uint8Array(vpBytes));
  for (const ent of all(vpFeed, 2)) {
    if (ent.wire !== 2) continue;
    const ef = fields(ent.v);
    const entityId = first(ef, 1);
    const vpF = first(ef, 4);
    if (!vpF) continue;
    const vp = fields(vpF.v);
    const tripF = first(vp, 1);
    let tripId = "";
    let routeId = "";
    if (tripF) {
      const tf = fields(tripF.v);
      const t = first(tf, 1);
      const r = first(tf, 5);
      if (t) tripId = text(t.v);
      if (r) routeId = text(r.v);
    }
    const posF = first(vp, 2);
    if (!posF) continue;
    const pf = fields(posF.v);
    const latF = first(pf, 1);
    const lonF = first(pf, 2);
    if (!latF || !lonF) continue;
    const bearingF = first(pf, 3);
    const speedF = first(pf, 5);
    const timeF = first(vp, 5);
    const stopF = first(vp, 7);
    const vehF = first(vp, 8);
    let vehicleId = "";
    if (vehF) {
      const vf = fields(vehF.v);
      const idF = first(vf, 1);
      if (idF) vehicleId = text(idF.v);
    }
    if (!vehicleId && entityId) vehicleId = text(entityId.v);
    vps.push({
      id: vehicleId,
      routeId,
      tripId,
      lat: float(latF.v),
      lon: float(lonF.v),
      speed: speedF ? float(speedF.v) : 0,
      heading: bearingF ? float(bearingF.v) : 0,
      nextStopId: stopF && stopF.wire === 2 ? text(stopF.v) : "",
      time: timeF && typeof timeF.v === "number" ? timeF.v : 0,
    });
  }

  const tripsByVehicle = new Map();
  if (tuBytes) {
    const tuFeed = fields(tuBytes instanceof Uint8Array ? tuBytes : new Uint8Array(tuBytes));
    for (const ent of all(tuFeed, 2)) {
      if (ent.wire !== 2) continue;
      const ef = fields(ent.v);
      const tuF = first(ef, 3);
      if (!tuF) continue;
      const tu = fields(tuF.v);
      const tripF = first(tu, 1);
      const vehF = first(tu, 3);
      let vehicleId = "";
      if (vehF) {
        const vf = fields(vehF.v);
        const idF = first(vf, 1);
        if (idF) vehicleId = text(idF.v);
      }
      if (!vehicleId || !tripF) continue;
      const tf = fields(tripF.v);
      const t = first(tf, 1);
      const st = first(tf, 2);
      const r = first(tf, 5);
      const entry = {
        tripId: t ? text(t.v) : "",
        routeId: r ? text(r.v) : "",
        startTime: st ? text(st.v) : "",
        delay: tripUpdateDelay(tu),
      };
      if (!tripsByVehicle.has(vehicleId)) tripsByVehicle.set(vehicleId, []);
      tripsByVehicle.get(vehicleId).push(entry);
    }
  }
  const nowSecs = secondsNowInZone(tz);
  return vps.map((v) => {
    const list = tripsByVehicle.get(v.id) || [];
    const chosen = list.length ? bestTripUpdate(list, nowSecs) : null;
    return {
      id: v.id,
      routeId: v.routeId || (chosen ? chosen.routeId : ""),
      tripId: v.tripId || (chosen ? chosen.tripId : ""),
      headsign: "",
      location: { lat: v.lat, lon: v.lon },
      speed: v.speed,
      heading: v.heading,
      nextStopId: v.nextStopId,
      scheduleAdherance: chosen ? (chosen.delay || 0) : 0,
      time: v.time,
    };
  });
}

function validFeedUrl(raw) {
  if (!raw) return null;
  let u;
  try { u = new URL(raw); } catch (e) { return null; }
  if (u.protocol !== "https:" && u.protocol !== "http:") return null;
  if (u.username || u.password) return null;
  const h = u.hostname.toLowerCase();
  if (!h || h === "localhost" || h === "0.0.0.0" || h.endsWith(".local") || h.endsWith(".localhost")) return null;
  if (h.includes(":") || h.startsWith("[")) return null;
  if (/^\d{1,3}(\.\d{1,3}){3}$/.test(h)) {
    const p = h.split(".").map(Number);
    if (p.some((x) => x > 255)) return null;
    if (p[0] === 0 || p[0] === 10 || p[0] === 127 || (p[0] === 169 && p[1] === 254) ||
        (p[0] === 172 && p[1] >= 16 && p[1] <= 31) || (p[0] === 192 && p[1] === 168)) return null;
  }
  return u;
}

function looksLikeJson(bytes) {
  for (const b of bytes) {
    if (b === 32 || b === 9 || b === 10 || b === 13) continue;
    return b === 123 || b === 91;
  }
  return false;
}

async function readBodyBytes(resp) {
  let bytes = new Uint8Array(await resp.arrayBuffer());
  const enc = (resp.headers.get("content-encoding") || "").toLowerCase();
  const isGzip = enc.includes("gzip") || (bytes.length >= 2 && bytes[0] === 0x1f && bytes[1] === 0x8b);
  if (isGzip && bytes.length >= 2 && bytes[0] === 0x1f && bytes[1] === 0x8b) {
    const stream = new Blob([bytes]).stream().pipeThrough(new DecompressionStream("gzip"));
    bytes = new Uint8Array(await new Response(stream).arrayBuffer());
  }
  return bytes;
}

function upstreamKeyedUrl(u, key, keyParam, keyIn) {
  if (!key) return { url: u, headers: {} };
  const param = keyParam || (keyIn === "header" ? "Authorization" : "key");
  if (keyIn === "header") return { url: u, headers: { [param]: key } };
  try {
    const parsed = new URL(u);
    parsed.searchParams.set(param, key);
    return { url: parsed.toString(), headers: {} };
  } catch (e) {
    return { url: u, headers: {} };
  }
}

async function fetchGtfsRt(vpUrl, tuUrl, tz, key = "", keyParam = "", keyIn = "") {
  const fetchOne = (rawUrl) => {
    const { url: targetUrl, headers } = upstreamKeyedUrl(rawUrl, key, keyParam, keyIn);
    return fetch(targetUrl, {
      headers: { Accept: "*/*", "Accept-Encoding": "identity", "User-Agent": "OrganicBuses/1.0 GTFS-RT", ...headers },
    });
  };
  const [vpRes, tuRes] = await Promise.all([
    fetchOne(vpUrl),
    tuUrl ? fetchOne(tuUrl).catch(() => null) : Promise.resolve(null),
  ]);
  if (!vpRes.ok) throw new Error("vehicle positions upstream returned " + vpRes.status);
  const vpBytes = await readBodyBytes(vpRes);
  if (looksLikeJson(vpBytes)) {
    return parseJsonGtfsRtVehicles(JSON.parse(new TextDecoder().decode(vpBytes)));
  }
  let tuBytes = null;
  if (tuRes && tuRes.ok) {
    const raw = await readBodyBytes(tuRes);
    if (!looksLikeJson(raw)) tuBytes = raw;
  }
  return normalizeGtfsRt(vpBytes, tuBytes, tz);
}

const HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Content-Type": "application/json; charset=utf-8",
};

function json(body, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: HEADERS });
}

const CROWD_WINDOW_SEC = 45 * 60;

async function crowdVoterId(request, routeId) {
  const ip = request.headers.get("CF-Connecting-IP")
    || request.headers.get("X-Forwarded-For")
    || "unknown";
  const data = new TextEncoder().encode(ip + ":" + routeId);
  try {
    const digest = await crypto.subtle.digest("SHA-256", data);
    return [...new Uint8Array(digest)]
      .slice(0, 12)
      .map((b) => b.toString(16).padStart(2, "0"))
      .join("");
  } catch (e) {
    let h = 2166136261;
    for (const b of data) {
      h ^= b;
      h = Math.imul(h, 16777619);
    }
    return (h >>> 0).toString(16);
  }
}

function summarizeCrowding(raw, nowSec) {
  let list = [];
  if (Array.isArray(raw)) list = raw;
  else if (typeof raw === "string") {
    try { const parsed = JSON.parse(raw); if (Array.isArray(parsed)) list = parsed; } catch (e) {}
  }
  const recent = list.filter((e) => e && nowSec - Number(e.at || 0) <= CROWD_WINDOW_SEC &&
    Number(e.level) >= 1 && Number(e.level) <= 3);
  if (!recent.length) {
    return { level: 0, label: "No reports", reports: 0, recent: false, updated: 0 };
  }
  const avg = recent.reduce((sum, e) => sum + Number(e.level), 0) / recent.length;
  const level = avg <= 1.5 ? 1 : avg <= 2.4 ? 2 : 3;
  const label = level === 1 ? "Seats available" : level === 2 ? "Standing room" : "Packed";
  const updated = Math.max(...recent.map((e) => Number(e.at) || 0));
  return { level, label, reports: recent.length, recent: true, updated };
}

function crowdRouteId(raw) {
  return String(raw || "").trim().slice(0, 120);
}

const PUSH_SUB_PREFIX = "push:sub:";

function bytesToB64Url(bytes) {
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function b64UrlToBytes(str) {
  const raw = String(str || "").replace(/-/g, "+").replace(/_/g, "/");
  const bin = atob(raw + "=".repeat((4 - (raw.length % 4)) % 4));
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

function concatBytes(...parts) {
  const len = parts.reduce((n, p) => n + p.length, 0);
  const out = new Uint8Array(len);
  let off = 0;
  for (const p of parts) {
    out.set(p, off);
    off += p.length;
  }
  return out;
}

async function hkdf(ikm, salt, info, bits) {
  const key = await crypto.subtle.importKey("raw", ikm, "HKDF", false, ["deriveBits"]);
  const out = await crypto.subtle.deriveBits({ name: "HKDF", hash: "SHA-256", salt, info }, key, bits);
  return new Uint8Array(out);
}

const textEncoder = new TextEncoder();
const PUSH_INFO_PREFIX = textEncoder.encode("WebPush: info\x00");
const PUSH_CEK_INFO = textEncoder.encode("Content-Encoding: aes128gcm\x00");
const PUSH_NONCE_INFO = textEncoder.encode("Content-Encoding: nonce\x00");

/** RFC 8291 / RFC 8188 aes128gcm encryption for a single-record push message. */
export async function encryptWebPush(pubKeyB64, authB64, payloadBytes) {
  const uaPub = b64UrlToBytes(pubKeyB64);
  const auth = b64UrlToBytes(authB64);
  if (uaPub.length !== 65 || uaPub[0] !== 4 || auth.length !== 16) throw new Error("invalid webpush keys");
  if (payloadBytes.length + 17 > 4096) throw new Error("push payload too large");
  const eph = await crypto.subtle.generateKey({ name: "ECDH", namedCurve: "P-256" }, true, ["deriveBits"]);
  const asPub = new Uint8Array(await crypto.subtle.exportKey("raw", eph.publicKey));
  const uaKey = await crypto.subtle.importKey("raw", uaPub, { name: "ECDH", namedCurve: "P-256" }, false, []);
  const shared = new Uint8Array(
    await crypto.subtle.deriveBits({ name: "ECDH", public: uaKey }, eph.privateKey, 256),
  );
  const ikm = await hkdf(shared, auth, concatBytes(PUSH_INFO_PREFIX, uaPub, asPub), 256);
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const cek = await hkdf(ikm, salt, PUSH_CEK_INFO, 128);
  const nonce = await hkdf(ikm, salt, PUSH_NONCE_INFO, 96);
  const aesKey = await crypto.subtle.importKey("raw", cek, { name: "AES-GCM" }, false, ["encrypt"]);
  const record = concatBytes(payloadBytes, new Uint8Array([2]));
  const cipher = new Uint8Array(
    await crypto.subtle.encrypt({ name: "AES-GCM", iv: nonce, tagLength: 128 }, aesKey, record),
  );
  const header = new Uint8Array(21 + asPub.length);
  header.set(salt, 0);
  new DataView(header.buffer).setUint32(16, 4096, false);
  header[20] = asPub.length;
  header.set(asPub, 21);
  return concatBytes(header, cipher);
}

// ponytail: ephemeral VAPID key per isolate; swap to a secret key if a push service
// ever rejects key rotation.
let cachedVapidKey = null;
async function vapidAuthHeader(endpoint, env = {}) {
  if (!cachedVapidKey) {
    cachedVapidKey = await crypto.subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, ["sign"]);
  }
  const pub = new Uint8Array(await crypto.subtle.exportKey("raw", cachedVapidKey.publicKey));
  const hdr = bytesToB64Url(textEncoder.encode(JSON.stringify({ typ: "JWT", alg: "ES256" })));
  const now = Math.floor(Date.now() / 1000);
  const claims = {
    aud: new URL(endpoint).origin,
    exp: now + 12 * 3600,
    sub: env.VAPID_SUBJECT || "mailto:alerts@organicbuses.blake7.eu.org",
  };
  const pl = bytesToB64Url(textEncoder.encode(JSON.stringify(claims)));
  const sig = await crypto.subtle.sign(
    { name: "ECDSA", hash: "SHA-256" },
    cachedVapidKey.privateKey,
    textEncoder.encode(hdr + "." + pl),
  );
  return `vapid t=${hdr}.${pl}.${bytesToB64Url(new Uint8Array(sig))}, k=${bytesToB64Url(pub)}`;
}

export async function sendWebPush(sub, payloadBytes, env = {}) {
  if (!sub || !sub.endpoint || !sub.pubKey || !sub.auth) return { ok: false, status: 400 };
  const body = await encryptWebPush(sub.pubKey, sub.auth, payloadBytes);
  const authorization = await vapidAuthHeader(sub.endpoint, env);
  const resp = await fetch(sub.endpoint, {
    method: "POST",
    headers: {
      TTL: "3600",
      "Content-Encoding": "aes128gcm",
      "Content-Type": "application/octet-stream",
      Urgency: "high",
      Authorization: authorization,
    },
    body,
  });
  return { ok: resp.ok, status: resp.status };
}

function validPushEndpoint(raw) {
  try {
    const u = new URL(raw);
    if (u.protocol !== "https:" || u.username || u.password || raw.length > 2048) return null;
    return u;
  } catch (e) {
    return null;
  }
}

function cleanIdList(value, max = 100) {
  if (!Array.isArray(value)) return [];
  return [...new Set(value.map((v) => String(v == null ? "" : v).trim()).filter(Boolean))].slice(0, max);
}

async function pushSubId(endpoint) {
  const digest = await crypto.subtle.digest("SHA-256", textEncoder.encode(endpoint));
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function listPushSubscriptions(kv) {
  const names = [];
  let cursor;
  do {
    const opts = { prefix: PUSH_SUB_PREFIX };
    if (cursor) opts.cursor = cursor;
    const page = await kv.list(opts);
    for (const k of page.keys || []) names.push(k.name);
    cursor = page.list_complete ? null : page.cursor;
  } while (cursor);
  return names;
}

function alertIdentity(alert) {
  if (alert.id) return alert.id;
  return [
    alert.header || "",
    alert.description || "",
    alert.start || 0,
    alert.end || 0,
    (alert.routeIds || []).join(","),
    (alert.stopIds || []).join(","),
  ].join("|");
}

/** Poll registered alerts feeds and deliver matching alerts as encrypted WebPush messages. */
export async function dispatchPushAlerts(env = {}, options = {}) {
  const kv = env.CROWD_KV;
  if (!kv) return { subscriptions: 0, sent: 0, removed: 0 };
  const nowSec = Number(options.nowSec) || Math.floor(Date.now() / 1000);
  const fetchImpl = options.fetch || fetch;
  const sendImpl = options.sendWebPush || sendWebPush;
  const alertCache = new Map();
  let subscriptions = 0;
  let sent = 0;
  let removed = 0;
  for (const key of await listPushSubscriptions(kv)) {
    const raw = await kv.get(key);
    if (!raw) continue;
    let sub;
    try { sub = JSON.parse(raw); } catch (e) { continue; }
    subscriptions++;
    if (!sub || !validPushEndpoint(sub.endpoint) || !validFeedUrl(sub.alertsUrl)) continue;
    const routes = new Set(sub.routeIds || []);
    const stops = new Set(sub.stopIds || []);
    if (!routes.size && !stops.size) continue;
    let alerts = alertCache.get(sub.alertsUrl);
    if (alerts === undefined) {
      try {
        const resp = await fetchImpl(sub.alertsUrl, {
          headers: { Accept: "*/*", "Accept-Encoding": "identity", "User-Agent": "OrganicBuses/1.0 Alerts" },
        });
        if (!resp.ok) throw new Error("alerts upstream " + resp.status);
        const bytes = new Uint8Array(await resp.arrayBuffer());
        alerts = looksLikeJson(bytes)
          ? parseJsonGtfsRtAlerts(JSON.parse(new TextDecoder().decode(bytes)))
          : parseServiceAlerts(bytes);
      } catch (e) {
        alerts = null;
      }
      alertCache.set(sub.alertsUrl, alerts);
    }
    if (!alerts) continue;
    const seen = new Set(sub.seen || []);
    let gone = false;
    for (const alert of alerts) {
      const routeMatch = (alert.routeIds || []).some((r) => routes.has(r));
      const stopMatch = (alert.stopIds || []).some((s) => stops.has(s));
      if (!routeMatch && !stopMatch) continue;
      if (alert.start && nowSec < alert.start) continue;
      if (alert.end && nowSec > alert.end) continue;
      const id = alertIdentity(alert);
      if (seen.has(id)) continue;
      const payload = textEncoder.encode(JSON.stringify({
        title: (alert.header || "Service alert").slice(0, 200),
        message: (alert.description || alert.header || "A service alert affects your favourite route or stop.").slice(0, 2000),
      }));
      let result;
      try {
        result = await sendImpl({ ...sub }, payload, env);
      } catch (e) {
        continue;
      }
      if (result && (result.status === 404 || result.status === 410)) {
        gone = true;
        break;
      }
      if (result && result.ok) {
        seen.add(id);
        sent++;
      }
    }
    if (gone) {
      await kv.delete(key);
      removed++;
      continue;
    }
    sub.seen = [...seen].slice(-100);
    sub.lastCheckedAt = nowSec;
    await kv.put(key, JSON.stringify(sub));
  }
  return { subscriptions, sent, removed };
}

export default {
  async fetch(request, env = {}) {
    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: {
          "Access-Control-Allow-Origin": "*",
          "Access-Control-Allow-Headers": "*",
          "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
          "Access-Control-Max-Age": "86400",
        },
      });
    }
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
    if (url.pathname === "/feed") {
      const target = validFeedUrl(url.searchParams.get("url"));
      if (!target) return json({ error: "valid http(s) url required" }, 400);
      if (target.protocol !== "https:" || !FEED_HOSTS.has(target.hostname.toLowerCase())) {
        return json({ error: "feed host not allowed" }, 403);
      }
      try {
        const upstream = await fetch(target.toString(), {
          headers: { Accept: "*/*", "Accept-Encoding": "identity", "User-Agent": "OrganicBuses/1.0 Feed" },
        });
        if (!upstream.ok) return json({ error: "upstream returned " + upstream.status }, 502);
        const headers = new Headers({ "Access-Control-Allow-Origin": "*", "Cache-Control": "public, max-age=1800" });
        const ct = upstream.headers.get("Content-Type");
        if (ct) headers.set("Content-Type", ct);
        return new Response(upstream.body, { status: 200, headers });
      } catch (e) {
        return json({ error: "feed fetch failed", detail: String(e) }, 502);
      }
    }
    if (url.pathname === "/crowding/report") {
      if (request.method !== "POST") return json({ error: "POST required" }, 405);
      if (!env.CROWD_KV) return json({ error: "crowding storage not configured" }, 503);
      let body = null;
      try { body = await request.json(); } catch (e) { return json({ error: "invalid json" }, 400); }
      const routeId = crowdRouteId(body && body.routeId);
      const level = Number(body && body.level);
      if (!routeId || !Number.isInteger(level) || level < 1 || level > 3) {
        return json({ error: "routeId and level 1..3 required" }, 400);
      }
      const nowSec = Math.floor(Date.now() / 1000);
      const voter = await crowdVoterId(request, routeId);
      const key = "route:" + routeId;
      let list = [];
      try {
        const raw = await env.CROWD_KV.get(key);
        if (raw) { const parsed = JSON.parse(raw); if (Array.isArray(parsed)) list = parsed; }
      } catch (e) {}
      list = list.filter((e) => e &&
        nowSec - Number(e.at || 0) <= CROWD_WINDOW_SEC &&
        !(e.voter && e.voter === voter));
      list.push({ level, at: nowSec, voter });
      list = list.slice(-20);
      try {
        await env.CROWD_KV.put(key, JSON.stringify(list), { expirationTtl: 7200 });
      } catch (e) {
        return json({ error: "could not store report", detail: String(e) }, 502);
      }
      return json({ ok: true, routeId, level });
    }
    if (url.pathname === "/crowding") {
      const rawRoutes = url.searchParams.get("routes") || url.searchParams.get("route") || "";
      const routeIds = [...new Set(rawRoutes.split(",").map(crowdRouteId).filter(Boolean))].slice(0, 40);
      const nowSec = Math.floor(Date.now() / 1000);
      const routes = {};
      for (const routeId of routeIds) {
        let raw = null;
        if (env.CROWD_KV) {
          try { raw = await env.CROWD_KV.get("route:" + routeId); } catch (e) {}
        }
        routes[routeId] = summarizeCrowding(raw, nowSec);
      }
      return json({ routes });
    }
    if (url.pathname === "/push/dispatch") {
      if (request.method !== "POST") return json({ error: "POST required" }, 405);
      if (!env.PUSH_ADMIN_TOKEN || request.headers.get("X-Push-Token") !== env.PUSH_ADMIN_TOKEN) {
        return json({ error: "not found" }, 404);
      }
      try {
        return json(await dispatchPushAlerts(env));
      } catch (e) {
        return json({ error: String(e) }, 500);
      }
    }
    if (url.pathname === "/push/register") {
      if (request.method !== "POST") return json({ error: "POST required" }, 405);
      if (!env.CROWD_KV) return json({ error: "push storage not configured" }, 503);
      let body = null;
      try { body = await request.json(); } catch (e) { return json({ error: "invalid json" }, 400); }
      const endpoint = body && typeof body.endpoint === "string" ? body.endpoint.trim() : "";
      if (!validPushEndpoint(endpoint)) return json({ error: "valid https push endpoint required" }, 400);
      const pubKey = body && typeof body.pubKey === "string" ? body.pubKey.trim() : "";
      const auth = body && typeof body.auth === "string" ? body.auth.trim() : "";
      let uaPub = null;
      let uaAuth = null;
      try {
        uaPub = b64UrlToBytes(pubKey);
        uaAuth = b64UrlToBytes(auth);
      } catch (e) {
        return json({ error: "invalid webpush keys" }, 400);
      }
      if (uaPub.length !== 65 || uaPub[0] !== 4 || uaAuth.length !== 16) {
        return json({ error: "invalid webpush keys" }, 400);
      }
      const alertsUrl = body && typeof body.alertsUrl === "string" ? body.alertsUrl.trim() : "";
      if (alertsUrl && !validFeedUrl(alertsUrl)) return json({ error: "valid alerts url required" }, 400);
      const sub = {
        endpoint,
        pubKey,
        auth,
        alertsUrl,
        routeIds: cleanIdList(body && body.routeIds),
        stopIds: cleanIdList(body && body.stopIds),
        seen: [],
        updatedAt: Math.floor(Date.now() / 1000),
      };
      await env.CROWD_KV.put(PUSH_SUB_PREFIX + await pushSubId(endpoint), JSON.stringify(sub));
      return json({ ok: true });
    }
    if (url.pathname === "/push/unregister") {
      if (request.method !== "POST") return json({ error: "POST required" }, 405);
      if (!env.CROWD_KV) return json({ error: "push storage not configured" }, 503);
      let body = null;
      try { body = await request.json(); } catch (e) { return json({ error: "invalid json" }, 400); }
      const endpoint = body && typeof body.endpoint === "string" ? body.endpoint.trim() : "";
      if (!validPushEndpoint(endpoint)) return json({ error: "valid https push endpoint required" }, 400);
      await env.CROWD_KV.delete(PUSH_SUB_PREFIX + await pushSubId(endpoint));
      return json({ ok: true });
    }
    if (url.pathname === "/alerts") {
      const alertUrl = validFeedUrl(url.searchParams.get("url"));
      if (!alertUrl) return json({ error: "valid http(s) alerts url required" }, 400);
      try {
        return json(await fetchAlerts(alertUrl.toString()));
      } catch (e) {
        return json({ error: "alerts fetch failed", detail: String(e) }, 502);
      }
    }
    if (url.pathname === "/gtfsrt") {
      const vpUrl = validFeedUrl(url.searchParams.get("url"));
      const tripsRaw = url.searchParams.get("trips");
      const tuUrl = tripsRaw ? validFeedUrl(tripsRaw) : null;
      if (!vpUrl) return json({ error: "valid http(s) feed url required" }, 400);
      if (tripsRaw && !tuUrl) return json({ error: "invalid trips url" }, 400);
      try {
        return json(await fetchGtfsRt(
          vpUrl.toString(),
          tuUrl ? tuUrl.toString() : null,
          url.searchParams.get("tz") || "UTC",
          request.headers.get("X-Upstream-Key") || "",
          url.searchParams.get("keyParam") || "",
          url.searchParams.get("keyIn") || "",
        ));
      } catch (e) {
        return json({ error: "gtfs-rt fetch failed", detail: String(e) }, 502);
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
  async scheduled(event, env, ctx) {
    ctx.waitUntil(
      dispatchPushAlerts(env)
        .then((result) => console.log("push dispatch", JSON.stringify(result)))
        .catch((err) => console.error("push dispatch failed", err)),
    );
  },
};
