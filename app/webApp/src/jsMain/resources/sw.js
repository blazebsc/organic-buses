// Organic Buses web app shell service worker. Network-first for app code and navigation,
// cache-first for immutable runtime assets; works offline using the last successful load.
const CACHE = "organic-buses-shell-v3";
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
        .filter((k) => k.startsWith("organic-buses-shell-") && k !== CACHE)
        .map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

const PROXY_ORIGIN = "https://organicbuses.blake7.eu.org";

function networkFirst(req, event) {
  return fetch(req)
    .then((resp) => {
      if (resp && resp.ok && (resp.type === "cors" || resp.type === "basic")) {
        const copy = resp.clone();
        caches.open(CACHE).then((cache) => cache.put(req, copy));
      }
      return resp;
    })
    .catch(() => caches.match(req).then((cached) => cached || Response.error()));
}

self.addEventListener("fetch", (event) => {
  const req = event.request;
  if (req.method !== "GET") return;
  const url = new URL(req.url);

  // Cache keyless static data and GTFS zips fetched via the Worker feed proxy for offline timetables.
  const isWorldCatalog = url.hostname === "raw.githubusercontent.com" && url.pathname.endsWith("/world-regions.json");
  const isProxyFeed = url.origin === PROXY_ORIGIN && (url.pathname === "/feed" || url.pathname === "/alerts");
  const isBikeShare = url.hostname === "api.citybik.es";
  if (isWorldCatalog || isProxyFeed || isBikeShare) {
    event.respondWith(networkFirst(req, event));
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
