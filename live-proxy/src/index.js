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
