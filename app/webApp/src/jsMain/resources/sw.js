// Organic Buses web app shell service worker. Network-first for app code and navigation,
// cache-first for immutable runtime assets; caches transit feeds and map tiles for offline use.
const CACHE = "organic-buses-shell-v4";
const MAP_CACHE = "organic-buses-map-v1";
const MAP_MAX_ENTRIES = 800;
const CORE = [
  "./",
  "./index.html",
  "./styles.css",
  "./webApp.js",
  "./658820f72b4617efb380.wasm",
  "./manifest.webmanifest",
  "./icons/icon-192.png",
  "./icons/icon-512.png",
  "./icons/maskable-512.png",
];

const PROXY_ORIGIN = "https://organicbuses.blake7.eu.org";
const MAP_HOSTS = new Set([
  "basemaps.cartocdn.com",
  "tiles.basemaps.cartocdn.com",
  "tiles.openfreemap.org",
]);

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE)
      .then((cache) => cache.addAll(CORE.map((u) => new Request(u, { cache: "reload" }))))
      .catch(() => undefined)
      .then(() => self.skipWaiting()),
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys
        .filter((k) => k.startsWith("organic-buses-") && k !== CACHE && k !== MAP_CACHE)
        .map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

function networkFirst(req, event) {
  return fetch(req)
    .then((resp) => {
      if (resp && resp.status === 200 && (resp.type === "cors" || resp.type === "basic")) {
        const copy = resp.clone();
        caches.open(CACHE).then((cache) => cache.put(req, copy));
      }
      return resp;
    })
    .catch(() => caches.match(req).then((cached) => cached || Response.error()));
}

async function trimMapCache(cache) {
  try {
    const keys = await cache.keys();
    if (keys.length > MAP_MAX_ENTRIES) {
      const drop = keys.slice(0, keys.length - MAP_MAX_ENTRIES);
      await Promise.all(drop.map((key) => cache.delete(key)));
    }
  } catch (e) {}
}

function mapCacheFirst(req) {
  return caches.open(MAP_CACHE).then((cache) =>
    cache.match(req).then((cached) => {
      if (cached) return cached;
      return fetch(req).then((resp) => {
        if (resp && resp.status === 200) {
          cache.put(req, resp.clone()).then(() => trimMapCache(cache)).catch(() => {});
        }
        return resp;
      });
    }),
  );
}

function mapNetworkFirst(req) {
  return caches.open(MAP_CACHE).then((cache) =>
    fetch(req).then((resp) => {
      if (resp && resp.status === 200) {
        cache.put(req, resp.clone()).then(() => trimMapCache(cache)).catch(() => {});
      }
      return resp;
    }).catch(() => cache.match(req).then((cached) => cached || Response.error())),
  );
}

self.addEventListener("fetch", (event) => {
  const req = event.request;
  if (req.method !== "GET") return;
  const url = new URL(req.url);

  // Cache keyless static data, GTFS zips, alerts and bike-share responses for offline use.
  const isWorldCatalog = url.hostname === "raw.githubusercontent.com" && url.pathname.endsWith("/world-regions.json");
  const isProxyFeed = url.origin === PROXY_ORIGIN && (url.pathname === "/feed" || url.pathname === "/alerts");
  const isBikeShare = url.hostname === "api.citybik.es";
  if (isWorldCatalog || isProxyFeed || isBikeShare) {
    event.respondWith(networkFirst(req, event));
    return;
  }

  // Cache basemap styles, sprites, glyphs and vector/raster tiles so the last viewed map renders offline.
  if (MAP_HOSTS.has(url.hostname)) {
    const path = url.pathname.toLowerCase();
    const isStyle = url.hostname === "basemaps.cartocdn.com" || path.startsWith("/styles/");
    if (isStyle) {
      event.respondWith(mapNetworkFirst(req));
    } else {
      event.respondWith(mapCacheFirst(req));
    }
    return;
  }
  if (url.origin !== self.location.origin) return;

  const cacheFirst =
    url.pathname.endsWith(".wasm") ||
    url.pathname.includes("/composeResources/") ||
    url.pathname.startsWith("/icons/") ||
    url.pathname.endsWith("manifest.webmanifest");

  if (cacheFirst) {
    event.respondWith(
      caches.match(req).then((cached) => cached || fetch(req).then((resp) => {
        if (resp && resp.ok) {
          const copy = resp.clone();
          caches.open(CACHE).then((cache) => cache.put(req, copy));
        }
        return resp;
      })),
    );
    return;
  }

  event.respondWith(
    fetch(req)
      .then((resp) => {
        if (resp && resp.ok) {
          const copy = resp.clone();
          caches.open(CACHE).then((cache) => cache.put(req, copy));
        }
        return resp;
      })
      .catch(() => caches.match(req).then((cached) => {
        if (cached) return cached;
        if (req.mode === "navigate") return caches.match("./index.html");
        return Response.error();
      })),
  );
});
