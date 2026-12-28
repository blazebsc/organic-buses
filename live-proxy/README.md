# Organic Buses live proxy (optional)

Cloudflare Worker that holds agency API keys and serves normalised vehicle positions for the
Organic Buses app. The app works without it; live vehicle dots for Auckland, Wellington and
Christchurch are only enabled when you deploy this Worker and turn on the proxy in the app.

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

Endpoints: `GET /` health and configured flags, `GET /vehicles?region=auckland|wellington|canterbury`, `GET /static/canterbury.zip` (keyed Metro static feed proxied for the app).

Test: `node test.mjs`
