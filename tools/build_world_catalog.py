#!/usr/bin/env python3
"""Build the worldwide region catalog from Mobility Database catalogs.

Reads active static GTFS feeds and active keyless GTFS-RT feeds. Keyed static feeds
use the public Mobility Database latest snapshot URL so the app can still load them
without agency credentials. Realtime URLs are included only when the feed is keyless.
"""
import argparse
import datetime
from pathlib import Path
import glob
import json
import os
import shutil
import tempfile
import urllib.request
import zipfile
from collections import Counter, defaultdict

from babel import Locale

MDB_ZIP = "https://github.com/MobilityData/mobility-database-catalogs/archive/refs/heads/main.zip"
TERRITORIES = Locale.parse("en").territories


def active(d):
    return d.get("status") in (None, "active")


def is_keyless(urls):
    return urls.get("authentication_type", "missing") in (None, 0, "missing")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--mdb-dir", help="Path to a mobility-database-catalogs checkout")
    ap.add_argument("--out", default="feeds/world-regions.json")
    args = ap.parse_args()

    tmp = None
    mdb = args.mdb_dir
    if not mdb:
        tmp = tempfile.mkdtemp(prefix="mdb-")
        zpath = os.path.join(tmp, "mdb.zip")
        urllib.request.urlretrieve(MDB_ZIP, zpath)
        with zipfile.ZipFile(zpath) as z:
            z.extractall(tmp)
        dirs = [d for d in os.listdir(tmp) if d.startswith("mobility-database-catalogs-")]
        mdb = os.path.join(tmp, dirs[0])

    schedules = {}
    for path in glob.glob(os.path.join(mdb, "catalogs/sources/gtfs/schedule/*.json")):
        d = json.load(open(path))
        if active(d):
            schedules[str(d["mdb_source_id"])] = d

    # Keyless realtime feeds keyed by the static schedule they reference.
    rt = defaultdict(lambda: {"vp": [], "tu": [], "sa": []})
    rt_keyed = defaultdict(lambda: {"vp": [], "tu": [], "sa": [], "param": "", "in": "", "info": ""})
    for path in glob.glob(os.path.join(mdb, "catalogs/sources/gtfs/realtime/*.json")):
        d = json.load(open(path))
        urls = d.get("urls") or {}
        if not active(d):
            continue
        link = urls.get("direct_download")
        if not link or not link.startswith("https://"):
            continue
        auth_type = urls.get("authentication_type", "missing")
        keyless = auth_type in (None, 0, "missing")
        if not keyless and auth_type not in (1, 2):
            continue
        for ref in d.get("static_reference") or []:
            sid = str(ref)
            if sid not in schedules:
                continue
            for entity in d.get("entity_type") or []:
                if entity not in ("vp", "tu", "sa"):
                    continue
                if keyless:
                    rt[sid][entity].append(link)
                elif not rt[sid]["vp"]:
                    rt_keyed[sid][entity].append(link)
                    if not rt_keyed[sid]["param"]:
                        rt_keyed[sid]["param"] = urls.get("api_key_parameter_name") or ""
                        rt_keyed[sid]["in"] = "query" if auth_type == 1 else "header"
                        rt_keyed[sid]["info"] = urls.get("authentication_info") or ""

    # Choose display names, disambiguating duplicate places with the provider name.
    raw = []
    place_counts = Counter()
    for sid, d in schedules.items():
        loc = d.get("location") or {}
        cc = (loc.get("country_code") or "").upper()
        if cc == "NZ":
            continue  # New Zealand has hand-tuned built-in regions
        bbox = loc.get("bounding_box") or {}
        try:
            min_lat = float(bbox["minimum_latitude"])
            max_lat = float(bbox["maximum_latitude"])
            min_lon = float(bbox["minimum_longitude"])
            max_lon = float(bbox["maximum_longitude"])
            lat = round((min_lat + max_lat) / 2, 5)
            lon = round((min_lon + max_lon) / 2, 5)
        except (KeyError, TypeError, ValueError):
            lat = None
            lon = None
        urls = d.get("urls") or {}
        direct = urls.get("direct_download")
        latest = urls.get("latest")
        if direct and direct.startswith("https://") and is_keyless(urls):
            source = direct
        elif latest and latest.startswith("https://"):
            source = latest
        elif direct and direct.startswith("https://"):
            source = direct
        else:
            continue
        municipality = (loc.get("municipality") or "").strip()
        subdivision = (loc.get("subdivision_name") or "").strip()
        provider = (d.get("provider") or "").strip()
        place = municipality or subdivision or provider or f"Feed {sid}"
        country = TERRITORIES.get(cc, cc or "Unknown")
        place_counts[(cc, place.lower())] += 1
        raw.append({
            "sid": sid, "cc": cc, "country": country, "place": place,
            "provider": provider, "source": source,
            "lat": lat,
            "lon": lon,
            "vp": rt[sid]["vp"][0] if rt[sid]["vp"] else None,
            "tu": rt[sid]["tu"][0] if rt[sid]["tu"] else None,
            "sa": rt[sid]["sa"][0] if rt[sid]["sa"] else None,
            "keyVp": None if rt[sid]["vp"] else (rt_keyed[sid]["vp"][0] if rt_keyed[sid]["vp"] else None),
            "keyTu": None if rt[sid]["vp"] else (rt_keyed[sid]["tu"][0] if rt_keyed[sid]["tu"] else None),
            "keyParam": None if rt[sid]["vp"] else rt_keyed[sid]["param"],
            "keyIn": None if rt[sid]["vp"] else rt_keyed[sid]["in"],
            "keyInfo": None if rt[sid]["vp"] else rt_keyed[sid]["info"],
        })

    regions = []
    for r in raw:
        base = f"{r['place']}, {r['country']}"
        if place_counts[(r["cc"], r["place"].lower())] > 1 and r["provider"] and r["provider"].lower() != r["place"].lower():
            name = f"{base} · {r['provider']}"
        else:
            name = base
        item = {
            "id": f"mdb-{r['sid']}",
            "name": name,
            "shortName": r["place"],
            "provider": r["provider"],
            "country": r["country"],
            "cc": r["cc"],
            "source": r["source"],
        }
        if r["lat"] is not None:
            item["lat"] = r["lat"]
            item["lon"] = r["lon"]
        if r["vp"]:
            item["vp"] = r["vp"]
        if r["tu"]:
            item["tu"] = r["tu"]
        if r["sa"]:
            item["sa"] = r["sa"]
        if r["keyVp"]:
            item["keyVp"] = r["keyVp"]
            if r["keyTu"]:
                item["keyTu"] = r["keyTu"]
            if r["keyParam"]:
                item["keyParam"] = r["keyParam"]
            if r["keyIn"]:
                item["keyIn"] = r["keyIn"]
            if r["keyInfo"]:
                item["keyInfo"] = r["keyInfo"]
        regions.append(item)

    # Merge extra static regions from Organic Maps gtfs-osm-matcher (e.g. many Japanese cities).
    used_sources = {r["source"] for r in regions}
    for d in schedules.values():
        urls = d.get("urls") or {}
        for k in ("direct_download", "latest"):
            if urls.get(k):
                used_sources.add(urls[k])
    prefix_map = {
        "japan": ("JP", "Japan"), "espania": ("ES", "Spain"), "spain": ("ES", "Spain"),
        "canada": ("CA", "Canada"), "us": ("US", "United States"), "australia": ("AU", "Australia"),
        "france": ("FR", "France"), "italy": ("IT", "Italy"), "malaysia": ("MY", "Malaysia"),
        "quebec": ("CA", "Canada"), "lithuania": ("LT", "Lithuania"), "belgium": ("BE", "Belgium"),
        "czech": ("CZ", "Czechia"), "germany": ("DE", "Germany"), "turkey": ("TR", "Turkey"),
        "krakow": ("PL", "Poland"), "montreal": ("CA", "Canada"), "portugal": ("PT", "Portugal"),
        "finland": ("FI", "Finland"), "greece": ("GR", "Greece"), "poland": ("PL", "Poland"),
        "romania": ("RO", "Romania"), "russia": ("RU", "Russia"), "toronto": ("CA", "Canada"),
        "ukraine": ("UA", "Ukraine"), "austria": ("AT", "Austria"), "brasil": ("BR", "Brazil"),
        "bulgaria": ("BG", "Bulgaria"), "burgos": ("ES", "Spain"), "calgary": ("CA", "Canada"),
        "catalonia": ("ES", "Spain"), "chile": ("CL", "Chile"), "denmark": ("DK", "Denmark"),
        "edmonton": ("CA", "Canada"), "egypt": ("EG", "Egypt"), "england": ("GB", "United Kingdom"),
        "estonia": ("EE", "Estonia"), "fredricton": ("CA", "Canada"), "grande": ("BR", "Brazil"),
    }
    try:
        report = json.load(urllib.request.urlopen(urllib.request.Request(
            "https://pt.organicmaps.app/data/match-report.json", headers={"User-Agent": "OrganicBuses-catalog"})))
        added = 0
        for r in report.get("matchedRegions") or []:
            rid = r.get("region") or ""
            source = r.get("source") or ""
            if not rid or not source.startswith("https://") or rid.startswith("newzealand-") or source in used_sources:
                continue
            prefix, _, rest = rid.partition("-")
            cc, country = prefix_map.get(prefix, ("", prefix.replace("espania", "spain").title()))
            place = rest.replace("-", " ").strip().title() if rest else rid.title()
            name = f"{place}, {country}" if country else place
            regions.append({
                "id": f"om-{rid}",
                "name": name,
                "shortName": place,
                "provider": r.get("credit") or "Organic Maps matcher",
                "country": country,
                "cc": cc,
                "source": source,
            })
            used_sources.add(source)
            added += 1
        print("Organic Maps extra regions:", added)
    except Exception as e:
        print("Organic Maps merge skipped:", e)

    # Allowlist for the Worker /feed static fetch proxy used by the web app.
    from urllib.parse import urlparse
    feed_hosts = {
        "horizons.dynamis.live", "pt.organicmaps.app", "api.transitous.org",
        # NZ built-in static feeds and lookup endpoints (excluded from the world catalog).
        "www.goconnect.org.nz", "gtfs.at.govt.nz", "static.opendata.metlink.org.nz",
        "au-gtfs.remix.com", "wrcscheduledata.blob.core.windows.net", "data.trilliumtransit.com",
        "www.orc.govt.nz", "api.at.govt.nz", "api.opendata.metlink.org.nz",
        "apis.metroinfo.co.nz", "www.baybus.co.nz", "www.tepahi.govt.nz",
    }
    for r in regions:
        if r.get("source", "").startswith("https://"):
            host = urlparse(r["source"]).hostname
            if host:
                feed_hosts.add(host.lower())
    hosts_out = Path(__file__).resolve().parent.parent / "live-proxy" / "src" / "feed-hosts.js"
    hosts_out.write_text(
        "// Generated by tools/build_world_catalog.py from feeds/world-regions.json\n"
        "export const FEED_HOSTS = new Set([\n"
        + "".join(f"  {json.dumps(h)},\n" for h in sorted(feed_hosts))
        + "]);\n"
    )

    regions.sort(key=lambda x: (x["country"].lower(), x["name"].lower(), x["id"]))
    catalog = {
        "version": 1,
        "generated": datetime.date.today().isoformat(),
        "source": "Mobility Database catalogs (CC0 catalog metadata; feed licenses vary by agency)",
        "regions": regions,
    }
    os.makedirs(os.path.dirname(args.out) or ".", exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as f:
        json.dump(catalog, f, ensure_ascii=False, separators=(",", ":"))

    live = [r for r in regions if r.get("vp")]
    countries = len({r["cc"] for r in regions if r["cc"]})
    keyed = [r for r in regions if r.get("keyVp")]
    print(f"{args.out}: {len(regions)} regions, {len(live)} keyless live, {len(keyed)} keyed live, {countries} countries, {os.path.getsize(args.out) // 1024} KiB")
    print("top countries:", Counter(r["cc"] for r in regions).most_common(10))
    print("live countries:", Counter(r["cc"] for r in live).most_common(15))
    print("sample live:", [(r["name"], r.get("vp")) for r in live[:5]])

    if tmp:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    main()
