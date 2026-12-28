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

Worldwide GTFS-RT: `GET /gtfsrt?url=<vehicle positions feed>&trips=<optional trip updates feed>&tz=<IANA timezone>` decodes standard protobuf or JSON feeds and returns normalised vehicles.

Endpoints: `GET /` health and configured flags, `GET /vehicles?region=...` with regions `auckland`, `wellington`, `canterbury`, `bayofplenty`, `taranaki`, `waikato`, `nelson`, `hawkesbay`, `otago`, `northland`, `gisborne`, `southland`, and `GET /static/canterbury.zip` (keyed Metro static feed proxied for the app).

Test: `node test.mjs`
