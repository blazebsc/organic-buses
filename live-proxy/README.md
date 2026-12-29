# Organic Buses live proxy (optional)

Cloudflare Worker that serves normalised vehicle positions for the Organic Buses app.

- Keyless public feeds: Bay of Plenty, Taranaki, Waikato, Nelson, Hawke's Bay, Otago (Dunedin + Queenstown), Northland, Gisborne and Southland (Invercargill). These work out of the box with the hosted Worker at `https://organicbuses.blake7.eu.org`.
- Keyed feeds: Auckland, Wellington and Christchurch use free agency API keys held as Worker secrets. The app enables these with the optional "Live vehicle proxy" toggle.

## Deploy

1. Get free API keys:
   - Auckland Transport: https://dev-portal.at.govt.nz/
   - Metlink: https://opendata.metlink.org.nz/
   - Metro Christchurch: https://apidevelopers.metroinfo.co.nz/
2. `cd live-proxy && npx wrangler deploy`
3. Set the secrets:
   ```
   npx wrangler secret put AT_KEY
   npx wrangler secret put METLINK_KEY
   npx wrangler secret put METRO_KEY
   ```
4. Open the app, tap the region pill, turn on "Live vehicle proxy" and paste the
   `https://organicbuses.blake7.eu.org` URL.

Worldwide GTFS-RT: `GET /gtfsrt?url=<vehicle positions feed>&trips=<optional trip updates feed>&tz=<IANA timezone>` decodes standard protobuf or JSON feeds and returns normalised vehicles. Optional keyed feeds send the user's key in the `X-Upstream-Key` request header with `keyParam=<param name>` and `keyIn=header|query`; keys are never stored by the Worker.

Service alerts: `GET /alerts?url=<alerts feed>` parses GTFS-RT ServiceAlerts (protobuf or JSON) into JSON and cleans HTML entities.

UnifiedPush alerts: `POST /push/register` with JSON `{"endpoint","pubKey","auth","alertsUrl","routeIds","stopIds"}` stores a device subscription in `CROWD_KV`; `POST /push/unregister` with `{"endpoint"}` removes it. A 15-minute cron trigger (`*/15 * * * *`) polls registered alerts feeds and sends matching alerts as encrypted RFC 8291 WebPush notifications with VAPID auth (ephemeral per-isolate VAPID key; `VAPID_SUBJECT` overrides the mailto contact).

Crowdsourced crowding: `POST /crowding/report` with JSON `{"routeId":"...","level":1|2|3}` stores a report in the `CROWD_KV` KV namespace (45-minute window); `GET /crowding?routes=id1,id2` returns aggregated `{level,label,reports,recent,updated}` summaries.

Static/JSON feed proxy: `GET /feed?url=<encoded https url>` streams an upstream feed with CORS headers. Only hosts allowlisted in `src/feed-hosts.js` (generated from the world catalog plus Horizons, Organic Maps and Transitous) are allowed. Used by the web app to bypass missing CORS headers on GTFS hosts.

Endpoints: `GET /` health and configured flags, `GET /vehicles?region=...` with regions `auckland`, `wellington`, `canterbury`, `bayofplenty`, `taranaki`, `waikato`, `nelson`, `hawkesbay`, `otago`, `northland`, `gisborne`, `southland`, `GET /static/canterbury.zip` (keyed Metro static feed proxied for the app), `GET /gtfsrt`, `GET /alerts`, `GET /feed`, `POST /push/register`, `POST /push/unregister`, and `POST /push/dispatch`. CORS preflight (`OPTIONS`) is supported for keyed requests.

Test: `node test.mjs`
