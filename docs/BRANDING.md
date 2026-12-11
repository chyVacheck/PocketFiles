# PocketFiles branding

PocketFiles is reusable file infrastructure, independent of an application's domain model. The product line is **File management, built for Java.** Use Java 21+, SHA-256 deduplication and file lifecycle when applicable. SQLite and the MongoDB metadata adapter exist in this checkout; check the release before advertising what is published. PostgreSQL is planned. MongoDB metadata does not imply storage of file bytes in MongoDB.

## Asset map

| Asset | Purpose |
| --- | --- |
| [Light mark](assets/branding/logomark-light.svg) · [Dark mark](assets/branding/logomark-dark.svg) | Approved standalone outline folder. The former `logo-*.svg` files were renamed without altering their bytes. |
| [Light logo](assets/branding/logo-light.svg) · [Dark logo](assets/branding/logo-dark.svg) | Horizontal folder plus PocketFiles wordmark, with a transparent background and vector outlines. |
| [Original mascot](assets/pocketfiles-mascot.png) | Original illustration; retain it unchanged. |
| [Transparent mascot](assets/branding/mascot-transparent.webp) | Lossless export of the approved dark banner's alpha artwork, including its original shadow. |
| [Light banner](assets/banner-light.png) · [Dark banner](assets/banner-dark.webp) | The approved 2:1 documentation banners. The existing light PNG can serve as the `picture` fallback without another copy. |
| [Banner source](pocketfiles-banner.html) | Self-contained HTML for both themes; authoritative for spacing, illustration placement and colors. |
| [Social preview](assets/pocketfiles-social-preview.png) · [Social source](pocketfiles-social-preview.html) | Separate 1280 × 640 GitHub preview with simplified composition. The PNG is the separate repository-settings asset, not the README fallback. |

The old cover was formerly referenced at the social-preview path. Its bytes remain in Git history; there is no second active copy.

## Palette and type

| Token | Light | Dark |
| --- | --- | --- |
| Surface | `#F8FAFC` | `#0B1220` |
| Foreground / Pocket | `#0F172A` | `#F1F5F9` |
| Brand / Files | `#2563EB` | `#60A5FA` |
| Secondary | `#52647E` | `#A4B4C9` |
| Muted | `#64748B` | `#91A3BC` |
| Art glow | `#EFF6FF` | `#25466D` |
| Art edge | `#DBEAFE` | `#142B47` |
| Line | `#DBE4F0` | `#33475E` |

The banners use [Geist](https://github.com/vercel/geist-font) (embedded Latin variable subset; [SIL OFL 1.1](assets/branding/Geist-OFL.txt)). Use weight 600 for the wordmark, 450 for the headline, 400 for body copy and 550 for feature headings. The banner's wordmark is 5.9cqi, with −0.20cqi tracking; the headline is 3.1cqi with 1.16 line height. Refer to the HTML for the exact layout. The outlined logos do not load a font at display time.

## Usage

- Match the logo to the surrounding surface. Leave clear space and keep the original proportions. The folder and the second half of the name use the theme's blue.
- Use the standalone folder at very small sizes. Keep it separate from the mascot; do not combine it with a pocket. Do not recolor the mascot, edit its silhouette, replace the folder, or add decoration without approval.
- Keep the two banner layouts identical. Both have a soft right-side gradient and a blue dot grid: radius about 0.09cqi, pitch 1.35cqi, 28% maximum alpha. The horizontal mask fades into the left text area, and a separate cutout keeps dots off the mascot.
- The light banner uses the approved artwork with its existing multiply blend. The dark banner uses the approved transparent derivative without multiply. Keep light documents, highlights and the natural shadow intact.
- Use the dedicated social composition for link cards. Do not add a technology logo for an adapter that is not implemented. Replacing the repository file does not change GitHub's uploaded Social Preview.

## Export and verify

1. Open `docs/pocketfiles-banner.html` in a browser, using `?theme=light` or `?theme=dark` on its file URL. The default is light. Set the responsive viewport to 1280 × 640 CSS px at device pixel ratio 1. Wait for the embedded Geist font and mascot to load.
2. In developer tools, capture the `#banner` element rather than the whole browser. Use PNG for the light fallback. For dark, turn the captured 1280 × 640 PNG into lossless WebP: `cwebp -lossless -z 9 -exact -metadata icc capture.png -o docs/assets/banner-dark.webp`. Check both at 1280 × 640, 960 × 480 and 640 × 320; check the dark mascot edges at 200%.
3. To regenerate Social Preview independently, open `docs/pocketfiles-social-preview.html` and capture the 1280 × 640 composition as PNG. Check it at 320 × 160 for legibility. Upload to GitHub settings only if a Social Preview update is wanted.
4. To regenerate the SVG wordmarks, install the following maintenance tools in a temporary Python environment and run the exporter from the repository root. They are not dependencies of PocketFiles or its build.

   ```sh
   python3 -m venv /tmp/pocketfiles-branding
   /tmp/pocketfiles-branding/bin/pip install 'fonttools[woff]' uharfbuzz
   /tmp/pocketfiles-branding/bin/python docs/tools/export-logos.py
   ```

For README previews use relative paths and [GitHub's documented `picture` pattern](https://docs.github.com/en/get-started/writing-on-github/getting-started-with-writing-and-formatting-on-github/quickstart-for-writing-on-github), with the light banner as the fallback.
