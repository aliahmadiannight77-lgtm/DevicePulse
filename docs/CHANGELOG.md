# Changelog

## 1.4.3 — Navigation overlap fix

- Restore parent clipping, add an explicitly clipped scroll viewport and raise the transparent navigation strip above content.
- Preserve independent glass panels and correct the About version to 1.4.3.

## 1.4.2 — Water Glass Navigation

- Four individually floating water-glass tabs without a shared background; readable selected state and narrow-screen text sizing.
- Preserve the native layout and prevent content from scrolling into the tabs. Correct About version label.

## 1.4.1 — Teal Circuit

- Replace launcher icon with approved concept #9, including adaptive background and foreground.
- Increment version code to 6; preserve the 1.4.0 release signer. No changes to application logic.

## 1.4.0 — Glass Spectrum
- Frosted ice-blue chart surfaces with native gradients, crisp connected samples and distinct six-metric colors.
- Current reading header, position-clamped tooltip with recorded timestamp, high-contrast axes and separate minimum/average/maximum statistics.
- Preserved sample timing, gap handling, 1/5/15/30 minute ranges, local-only history and Android 9+.
- Dedicated release signer; installation over older versions requires exporting desired history and uninstalling the old app first. No private signing credentials committed.

## 1.3.0
- More attractive history charts with fixed time-range controls and optional percentage detail scaling, real time ticks, metric-specific scales, selected-point readouts and sample statistics.
- Added real battery voltage and signed current history; more precise RAM/storage calculations and backwards-compatible local history/CSV.
- Missing observations remain gaps; no fabricated data or new permissions.
- Build script refuses silent signing-key replacement.

## 1.2.0
- Refined blue pulse launcher icon, rounded native options sheet and four tabs.
- Real foreground history and charts with local persistence and CSV sharing, with gaps preserved.
- More precise battery temperature and calculated battery power, additional system/network details and quick status check.
- Live ambient light, proximity and magnetic-field sensors.
- 30 deterministic history/calculation checks in total; Android 9 signing compatibility retained.

## 1.1.0
- Fixed RTL mirroring on Persian/Arabic device locales for the English app.
- Fixed label/value collisions and long Android build-number wrapping.
- Balanced temperature and RAM tiles, simplified memory display, replaced refresh toast with inline status.
- New adaptive diagnostic launcher icon, Overview / Hardware / Sensors tabs.
- Added real battery, CPU, display, network, uptime, power saver and sensor panels.
- Added live motion sensor readings with lifecycle-aware listener registration.
- Added calculation regression tests and preserved Android 9 compatibility and installation signer.

## 1.0.0
First native offline Android preview.
