# PinMover website

The website at https://pinmover.rzr2.com is a static HTML/CSS site in `site/`. There is no build step. It runs as the Cloudflare Worker `pinmover` using Workers static assets.

## Preview

From the repository root:

```bash
python3 -m http.server 8000 --directory site
```

Open http://localhost:8000/ and http://localhost:8000/privacy.html. Cloudflare serves clean URLs such as `/privacy`.

## Deploy

```bash
npx wrangler@4 login
npx wrangler@4 deploy --config site/wrangler.jsonc
```

`site/wrangler.jsonc` attaches the custom domain `pinmover.rzr2.com` in the `rzr2.com` zone. `.assetsignore` excludes deployment configuration from the published files. `_headers` sets security and caching headers on Cloudflare.

After deploying, check that `/`, `/privacy`, and `/terms` return 200 and an unknown path returns 404. `/demo` is a noindex Play review page and is not linked from the site navigation or sitemap. Merging to GitHub does not automatically deploy the website.

When editing the privacy policy, update both `site/privacy.html` and `docs/privacy/index.html`. The older GitHub Pages copy links to the canonical policy at https://pinmover.rzr2.com/privacy.

## Range support

`site-worker/index.js` runs only for `/assets/fgs-demo.mp4` (see `run_worker_first` in `site/wrangler.jsonc`) and adds HTTP Range (206) responses so the demo video seeks in browsers. Every other path is served directly from Workers Assets.
