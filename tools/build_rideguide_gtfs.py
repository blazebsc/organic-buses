#!/usr/bin/env python3
"""Build a GTFS zip from the public Ride Guide schedule API.

Used for networks that do not publish a GTFS zip (Gisborne GizzyBus, Marlborough
Blenheim Bus). Weekend-only trips are collected by sampling a Saturday as well.

Usage: python3 tools/build_rideguide_gtfs.py <dataset> <organisationId> <out.zip> <service-date[,service-date...]>
"""
import concurrent.futures
import csv
import datetime
import io
import json
import sys
import time
import urllib.error
import urllib.request
import zipfile

API = "https://api.app.ride.guide"
UA = "OrganicBuses/1.0 GTFS builder"

# NZ public holidays (including Mondayisation) covered by the generated calendar.
HOLIDAYS = {
    "20260101", "20260102", "20260206", "20260403", "20260406", "20260427",
    "20260601", "20260710", "20261026", "20261225", "20261226", "20261228",
    "20270101", "20270104", "20270208", "20270326", "20270329", "20270426",
    "20270607", "20270625", "20271025", "20271227", "20271228",
}


def get_json(key, path, retries=3):
    last = None
    for attempt in range(retries):
        req = urllib.request.Request(API + path, headers={"User-Agent": UA, "x-api-key": key})
        try:
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.loads(r.read())
        except Exception as e:
            last = e
            time.sleep(0.8 * (attempt + 1))
    raise last


def api_key(dataset):
    req = urllib.request.Request(
        f"{API}/v1/api-keys?clientName=rideguide&datasetName={dataset}",
        headers={"User-Agent": UA},
    )
    with urllib.request.urlopen(req, timeout=20) as r:
        rows = json.loads(r.read())
    if not rows:
        raise SystemExit(f"No Ride Guide dataset named {dataset}")
    return rows[0]["apiKeyValue"]


def main():
    dataset, org, out_path, dates_arg = sys.argv[1], int(sys.argv[2]), sys.argv[3], sys.argv[4]
    dates = [d.strip() for d in dates_arg.split(",") if d.strip()]
    key = api_key(dataset)

    routes = get_json(key, "/v1/schedule/routes")
    agencies = get_json(key, "/v1/schedule/agencies")
    stops_geo = get_json(key, "/v1/map/stops")["features"]
    shapes_geo = get_json(key, "/v1/map/route-shapes?page=0")
    shapes_features = list(shapes_geo.get("features", []))
    for page in range(1, int(shapes_geo.get("totalPages", 1))):
        shapes_features += get_json(key, f"/v1/map/route-shapes?page={page}").get("features", [])

    stops = {}
    for f in stops_geo:
        p = f["properties"]
        lon, lat = f["geometry"]["coordinates"][:2]
        stops[p["stopId"]] = {
            "id": p["stopId"], "code": p.get("code") or "", "name": p.get("name") or "",
            "lat": lat, "lon": lon,
        }

    def departures_for(stop_id, date):
        try:
            return get_json(
                key,
                f"/v1/schedule/stops/departures?organisationId={org}&stopId={stop_id}&date={date}",
            )
        except Exception:
            return []

    trip_ids = set()
    with concurrent.futures.ThreadPoolExecutor(4) as ex:
        for date in dates:
            jobs = [(sid, date) for sid in stops]
            for arr in ex.map(lambda j: departures_for(*j), jobs):
                for d in arr:
                    if d.get("tripId"):
                        trip_ids.add((d["tripId"], d.get("routeId") or "", d.get("shapeId") or ""))

    # Fetch full trip + summary for each trip.
    def trip_details(tid):
        try:
            return get_json(key, f"/v1/schedule/trips?tripId={tid}&organisationId={org}")
        except Exception:
            return None

    def trip_summaries(ids):
        q = "&".join("tripIds[]=" + urllib.request.quote(i) for i in ids)
        return get_json(key, f"/v1/schedule/trip-summaries?organisationId={org}&{q}")

    ids = sorted({t[0] for t in trip_ids})
    summaries = {}
    with concurrent.futures.ThreadPoolExecutor(3) as ex:
        for chunk_start in range(0, len(ids), 100):
            chunk = ids[chunk_start:chunk_start + 100]
            for s in trip_summaries(chunk):
                summaries[s["tripId"]] = s
        details = list(ex.map(trip_details, ids))

    trips = []
    stop_times = []
    for tr in details:
        if not tr or not tr.get("stopTimes"):
            continue
        sid = tr["id"]
        trips.append({
            "trip_id": sid,
            "route_id": tr["routeId"],
            "service_id": "",
            "trip_headsign": tr.get("headsign") or summaries.get(sid, {}).get("headsign") or "",
            "direction_id": tr.get("directionId", 0),
            "shape_id": tr.get("shapeId") or "",
        })
        for st in tr["stopTimes"]:
            t = st.get("time") or ""
            stop_times.append({
                "trip_id": sid,
                "arrival_time": t,
                "departure_time": t,
                "stop_id": st["id"],
                "stop_sequence": st.get("sequence", 0),
                "timepoint": 1 if st.get("timepoint") else 0,
            })

    # Calendar services grouped by weekday mask from trip summaries.
    day_names = ["monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"]
    service_by_mask = {}
    for tr in trips:
        days = summaries.get(tr["trip_id"], {}).get("calendarDays")
        if not days:
            days = [0, 1, 2, 3, 4]
        mask = tuple(sorted(set(int(d) for d in days)))
        if mask not in service_by_mask:
            active = "_".join(day_names[d][:3] for d in mask)
            service_by_mask[mask] = f"{dataset}_{active}"
        tr["service_id"] = service_by_mask[mask]

    # Shape features grouped by shapeId.
    shapes = {}
    for f in shapes_features:
        props = f.get("properties") or {}
        sid = props.get("shapeId")
        coords = (f.get("geometry") or {}).get("coordinates") or []
        if not sid or not coords:
            continue
        shapes.setdefault(sid, []).extend(coords)

    def csv_text(header, rows):
        buf = io.StringIO()
        w = csv.DictWriter(buf, fieldnames=header, lineterminator="\n")
        w.writeheader()
        for row in rows:
            w.writerow(row)
        return buf.getvalue().encode("utf-8")

    route_rows = []
    for r in routes:
        color = (r.get("routeColor") or "1E88E5").lstrip("#").upper()
        text = (r.get("routeTextColor") or "FFFFFF").lstrip("#").upper()
        route_rows.append({
            "route_id": r["routeId"],
            "agency_id": r.get("agencyId") or "",
            "route_short_name": r.get("routeShortName") or r["routeId"],
            "route_long_name": r.get("routeLongName") or "",
            "route_desc": r.get("routeDesc") or "",
            "route_type": 3,
            "route_color": color,
            "route_text_color": text,
            "route_sort_order": r.get("routeSortOrder") or "",
        })

    agency_rows = [{
        "agency_id": a.get("agencyId") or "",
        "agency_name": a.get("agencyName") or "",
        "agency_url": a.get("agencyUrl") or "",
        "agency_timezone": "Pacific/Auckland",
        "agency_phone": a.get("agencyPhone") or "",
        "agency_lang": "en",
    } for a in agencies]

    stop_rows = [{
        "stop_id": s["id"], "stop_code": s["code"], "stop_name": s["name"],
        "stop_lat": s["lat"], "stop_lon": s["lon"],
    } for s in sorted(stops.values(), key=lambda x: x["id"])]

    calendar_rows = []
    for mask, sid in service_by_mask.items():
        row = {"service_id": sid, "start_date": "20260101", "end_date": "20271231"}
        for i, d in enumerate(day_names):
            row[d] = 1 if i in mask else 0
        calendar_rows.append(row)

    caldate_rows = []
    for sid in service_by_mask.values():
        for d in sorted(HOLIDAYS):
            caldate_rows.append({"service_id": sid, "date": d, "exception_type": 2})

    shape_rows = []
    for sid, coords in shapes.items():
        for i, c in enumerate(coords, 1):
            shape_rows.append({
                "shape_id": sid, "shape_pt_lat": c[1], "shape_pt_lon": c[0],
                "shape_pt_sequence": i,
            })

    feed_info = [{
        "feed_publisher_name": "Organic Buses",
        "feed_publisher_url": "https://github.com/blazebsc/organic-buses",
        "feed_lang": "en",
        "feed_start_date": "20260101",
        "feed_end_date": "20271231",
        "feed_version": f"RideGuide {dataset} build {datetime.date.today().isoformat()}",
        "feed_contact_email": "organic-buses@blake7.eu.org",
    }]

    files = {
        "agency.txt": csv_text(["agency_id", "agency_name", "agency_url", "agency_timezone", "agency_phone", "agency_lang"], agency_rows),
        "routes.txt": csv_text(["route_id", "agency_id", "route_short_name", "route_long_name", "route_desc", "route_type", "route_color", "route_text_color", "route_sort_order"], route_rows),
        "stops.txt": csv_text(["stop_id", "stop_code", "stop_name", "stop_lat", "stop_lon"], stop_rows),
        "trips.txt": csv_text(["route_id", "service_id", "trip_id", "trip_headsign", "direction_id", "shape_id"], trips),
        "stop_times.txt": csv_text(["trip_id", "arrival_time", "departure_time", "stop_id", "stop_sequence", "timepoint"], stop_times),
        "calendar.txt": csv_text(["service_id", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "start_date", "end_date"], calendar_rows),
        "calendar_dates.txt": csv_text(["service_id", "date", "exception_type"], caldate_rows),
        "shapes.txt": csv_text(["shape_id", "shape_pt_lat", "shape_pt_lon", "shape_pt_sequence"], shape_rows),
        "feed_info.txt": csv_text(["feed_publisher_name", "feed_publisher_url", "feed_lang", "feed_start_date", "feed_end_date", "feed_version", "feed_contact_email"], feed_info),
    }
    with zipfile.ZipFile(out_path, "w", zipfile.ZIP_DEFLATED) as z:
        for name, data in files.items():
            z.writestr(name, data)
    print(f"{out_path}: {len(route_rows)} routes, {len(trips)} trips, {len(stop_times)} stop times, {len(stop_rows)} stops, {len(shapes)} shapes")


if __name__ == "__main__":
    main()
