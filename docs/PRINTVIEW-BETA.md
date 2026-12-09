# PrintView Studio 0.20 Beta

Based on 0.11 (successful Android APK #10). This beta adds a local workshop dashboard, linked-file library (provider thumbnails when available), USD quote and order tracking, spool inventory and manual confirmed consumption, paid-order reports, print history, JSON backup and CSV export. No account or API is required for these local features.

Not yet implemented or verified: full Vietnamese translation of all slicer resources, custom 3MF thumbnail extraction/geometry metadata, improved multicolor importer, new mesh tools, automatic per-spool print reconciliation, concurrent multi-printer dashboard, paid entitlement/billing, performance benchmarks. Existing upstream slicer/model/device features are retained rather than rewritten.

Data is local; uninstall clears app-private workshop data. Export backup before uninstall. JSON export contains customer data and file URI references, not the original files or login credentials. Restore requires confirmation. Re-link inaccessible files. No automatic stock deductions occur; paid-order profit is an estimate.

## Test before distribution
- Install over 0.11 with same signer and package.
- Open a 3MF and STL; check colors, edit, slice and export. Confirm quote gets grams and hours from preview.
- Add and reopen library files after restart; favorite, rename display alias, filter, remove link.
- Create a spool, deduct actual use, reject excess, verify after restart.
- Create quote/order, mark paid, verify cost and revenue; export CSV and JSON; restore after confirmation.
- Confirm external open, printer setup, save project, session restore, existing device status and history.
- Verify both locales and narrow screens. Run CI Kotlin compile, unit tests, APK build.

## Currency (0.20.2-beta)
New workshop data uses USD and two-decimal display. Old schema-1 VND records are detected; back up and enter a user-selected VND-per-USD rate before converting once. Backup and CSV preserve the actual currency until conversion. Existing slicer preset prices are not automatically converted; their preview cost is labeled as preset currency. New backups use schema 2 and are not readable by older builds.

## App language (0.20.3-beta)
English is the initial app language on Android 10+ even with a Vietnamese device locale. More > App language allows English, Vietnamese and German. On Android 13+ existing explicit platform app language choices are respected. Vietnamese and German translations remain partial where upstream resources are untranslated. Verify first start, update, locale change, rotation and project state on API 29–32 and API 33+.

## First Play release profile (0.20.4-beta)
OpenSCAD-backed CAD controls are disabled using OPENSCAD_ENABLED in FeatureLevel.kt. The source remains for future builds. Add Shape, Add Text, CAD builder/sketch/customizer, focus room and CAD MCP tools are hidden or blocked; SCAD source imports display a notice, while mesh files in mixed ZIPs remain importable. Keep SVG, native mesh tools and OrcaSlicer. Build with allow_no_openscad. Test all menus, coach import, file intents and existing projects before publication. Re-enabling requires a compatible OpenSCAD native core and review of manifest file associations.

## 0.20.5-beta: empty filament vector overrides
Do not import absent filament-vector entries as per-slot overrides. During selection merge, keep the preset value if a legacy override parses to an empty vector; log the key and slot. Preserve valid nonempty overrides including real empty string entries. Include context for preset merge and print-apply exceptions. Regression check: open a multi-plate Bambu/Orca 3MF with empty filament options, slice each occupied plate, compare selected material/nozzle/temperature settings to the intended presets, and check that an existing saved session also works. Original failing project has not been supplied; upstream full_config/print processing can have other empty-vector sources. Do not export/print until the intended presets are verified.

## 0.20.6-beta: responsive Home layout
Primary buttons stack at phone widths and large system font scales, with equal-width rows only when space permits. Home and workshop action cards adapt similarly. Preserve existing labels, actions and new-project confirmation; no forced small fonts or clipped one-line labels. Move padding into the scrolling list content. Check portrait, landscape, English/Vietnamese and Android font scales 1.0, 1.3 and 2.0 on a device.

## 0.20.7-beta: offline-first account profile
Disable Bambu Account and Orca Cloud UI, preset synchronization, and Bambu cloud fallback/printing using CLOUD_ACCOUNTS_ENABLED. Keep LAN host choices including signed LAN (credentials still required), local presets and model browsing. Enforce block_cloud and lan_only on existing OBN configs; guard account entry points and prevent exporting/restoring known cloud session files. Existing credentials on upgraded devices are not deleted. Third-party websites remain separate and can require their own accounts. Test fresh install, upgrade from cloud-enabled settings, backup restore, LAN printer connections, offline slice, and review instructions before Play submission.

## 0.20.8-beta: offline slicer without printer connection
Disable physical-printer navigation, connection setup, discovery, upload/start-print, AMS sync and monitoring via PRINTER_CONNECTIONS_ENABLED. Block host creation and service startup; disable print widget/service in manifest and remove connected-device FGS permission. Preserve printer/process/filament presets, slicing, preview, local G-code/3MF export and manual workshop history. Legacy connection settings remain stored but are not loaded into active device state. Model websites and AI/MCP remain separate optional features; no claim of all review access until verified. Test clean install/upgrade, model import and slice, export, five-tab navigation, no LAN host attempts, and privacy URL before Play submission.

## 0.20.9-beta: local model files only
Disable the Models navigation destination, internal model-browser URL entry point, WebView initialization via screen/URL routing, and model-browser MCP actions using MODEL_BROWSER_ENABLED. Retain local file import, personal workshop model library, offline slicing and export. Main tabs: Home, Prepare, Preview, More. External support links and profile updates remain available; this is not a blanket assertion of no network use. Verify the four-tab UI, local import, slicing and export on a fresh install and upgrade before submitting Play declarations.

## 0.20.10-beta: compact workspace mode picker
Rename displayed modes Basic / Standard / Advanced without changing stored enum keys or feature levels. Short descriptions in English, Vietnamese and German; Standard marked recommended. Existing settings migration already selects Standard for clean installs; preserve existing users' selected levels. Exclude disabled printer send and model browser from the feature registry summaries. Add regression test for disabled features. No changes to slicing or enabled tools. Verify narrow screens, large text, first-run picker and More settings after build.

## 0.20.11-beta: disable AI/MCP
Hide AI tools and confirmation UI. Gate stored AI settings, startup and server start; old or restored preferences cannot re-enable MCP. Remove local-network and printer-discovery permissions and the runtime local-network permission request; disallow Android cleartext traffic. Preserve HTTPS profile updates, local files, mesh tools, slicing, exports and workshop data. Keep dormant implementation for future development. Verify clean install and upgrade (including previously enabled AI), no TCP 8765 or abstract MCP listener, profile downloads, slicing and export. This is not a complete Data Safety audit; review remaining online resources, backup and native dependencies separately.

## 0.20.12-beta: offline release
Disable automatic and manual online profile checks and downloads in the controller and ResourceStore. Hide update actions in More. Remove INTERNET and ACCESS_NETWORK_STATE from the merged manifest using tools:node=remove. Preserve bundled vendor archives, required filament library, local preset imports, model files, slicing and exports. External support links and Android document providers/system backup remain user- or system-managed. No new signing keys. Verify final AAB merged manifest lacks INTERNET, fresh install in airplane mode, bundled printer selection (including Bambu A1), filament selection, 3MF/STL slicing, export and workshop backup. Review Data Safety against actual runtime and user/system-mediated transfers before submission.
