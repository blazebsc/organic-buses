# Organic Buses web host

Static-assets Cloudflare Worker serving the installable PWA built by
`./gradlew :app:webApp:jsBrowserDistribution`.

```sh
cd web-proxy
CLOUDFLARE_ACCOUNT_ID=111fae26de397eec0496ddb71435f049 npx --yes wrangler@latest deploy
```

Public URL: https://buses.blake7.eu.org

The service worker caches the app shell plus previously loaded GTFS static feeds, world catalog
and feed-proxy responses so timetables keep working offline after the first successful load.
