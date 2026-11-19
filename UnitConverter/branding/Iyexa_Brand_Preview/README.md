# Iyexa branding preview — Phase 2 (preview only)

This folder contains **proposed** branding assets generated from `branding/Iyexa.jpg`.
Nothing here has been copied into `app/src/main/res`, and the manifest has not been changed.

Open `previews/preview.html` in a browser for the full visual review. The main contact
sheet is `previews/preview_contact_sheet.png`.

## Contents

- `BrandGen.java` — preview-only generator; reads the original JPEG and writes only
  into this folder.
- `BrandCheck.java` — programmatic validation of generated assets.
- `GENERATION_LOG.txt` — output from the generator (extraction measurements, contrast).
- `CHECKS.txt` — validation results; all checks passed.
- `assets/` — proposed Android resources organised by density bucket:
  - `drawable-*/ic_launcher_foreground.png`, `drawable-*/ic_launcher_monochrome.png`
  - `mipmap-*/ic_launcher.png`, `mipmap-*/ic_launcher_round.png`
  - `drawable-*/brand_mark.png`, `drawable-night-*/brand_mark.png`
  - `drawable-*/brand_wordmark.png`, `drawable-night-*/brand_wordmark.png`
  - `drawable-*/splash_mark.png`, `drawable-*/splash_wordmark.png`
- `previews/` — visual previews and transparent source crops.

## Regenerate / re-check

```bash
cd branding/Iyexa_Brand_Preview
javac BrandGen.java BrandCheck.java
java -Djava.awt.headless=true BrandGen > GENERATION_LOG.txt 2>&1
java -Djava.awt.headless=true BrandCheck | tee CHECKS.txt
```

The original JPEG is read-only. Its SHA-256 remains:
`ff2829b8690787864c1852a5dc174093cf02801b785a9c35f02eeb5d5eebdf5f`.
