<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/m3-hero-dark.svg">
    <img src="assets/m3-hero-light.svg" alt="LainBox Virtual — clone, patch and spoof Android apps in a virtual space" width="100%">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/Itsbxi/lainbox/stargazers"><img src="https://img.shields.io/github/stars/Itsbxi/lainbox?style=flat-square&logo=github&color=7478F8&labelColor=E1E0FF" alt="Stars"></a>
  <a href="https://github.com/Itsbxi/lainbox/network/members"><img src="https://img.shields.io/github/forks/Itsbxi/lainbox?style=flat-square&logo=github&color=A3E635&labelColor=E1E0FF" alt="Forks"></a>
</p>

<p align="center">
  An Android virtual space for cloning apps, patching them at runtime, and controlling what they see —<br>
  <strong>no host root, no APK rebuilds.</strong>
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/m3-chips-dark.svg">
    <img src="assets/m3-chips-light.svg" alt="Android virtualization, LainPatch, Morphe, Virtual Root, open source" height="40">
  </picture>
</p>

<br>

<p align="center">
  <a href="https://github.com/Itsbxi/lainbox/releases">
    <img src="https://img.shields.io/github/v/release/Itsbxi/lainbox?style=for-the-badge&logo=github&label=Version&color=7478F8&labelColor=3F40C0" alt="Latest Version">
  </a>
  <a href="https://github.com/Itsbxi/lainbox/releases">
    <img src="https://img.shields.io/github/downloads/Itsbxi/lainbox/total?style=for-the-badge&logo=cloud&label=Downloads&color=A3E635&labelColor=456900" alt="Total Downloads">
  </a>
  <a href="https://github.com/Itsbxi">
    <img src="https://img.shields.io/badge/Developer-Itsbxi-EC4899?style=for-the-badge&logo=github&logoColor=white" alt="Developer">
  </a>
  <a href="https://www.instagram.com/it3sbxi">
    <img src="https://img.shields.io/badge/My%20Instagram-%40it3sbxi-E4405F?style=for-the-badge&logo=instagram&logoColor=white" alt="My Instagram @it3sbxi">
  </a>
</p>

<p align="center">
  <strong>Patch sources supported</strong><br>
  <img src="https://img.shields.io/badge/APK%20Editor-patch.txt-4F4BC4?style=for-the-badge" alt="APK Editor patch.txt">
  <img src="https://img.shields.io/badge/Morphe-.mpp%20bundles-7A247D?style=for-the-badge" alt="Morphe bundles">
  <img src="https://img.shields.io/badge/ReVanced-.rvp%20bundles-216036?style=for-the-badge" alt="ReVanced bundles">
  <img src="https://img.shields.io/badge/Registry-Discovery-0E5B71?style=for-the-badge" alt="Patch Bundle Registry Discovery">
</p>

---

## ✿ Overview

LainBox Virtual is an Android app-virtualization fork (formerly Blacks BlackBox, originally BlackBox) focused on modern Android compatibility and the apps its developer actually uses. Cloned apps run inside virtual users with their own data, while LainPatch layers runtime patches over them — GameGuardian-style, gated on Virtual Root, without rebuilding or re-signing the guest APK.

> Clone it. Patch it. Spoof what it sees. Launch it — all inside one virtual space.

At a glance:

- Multiple virtual users, each with its own cloned apps and data
- Runtime patching from APK Editor packs, Morphe/ReVanced bundles, and universal toggles
- Per-app Virtual Root, LSPosed modules, and built-in Toki for TikTok
- Device, SIM, location, and network-identity spoofing per profile
- A pastel Material 3 Expressive UI with palettes, sounds, and swappable app icons

---

## ✿ Screenshots

<p align="center">
  <img src="assets/screenshots/settings.svg" alt="LainBox Settings" width="24%">
  <img src="assets/screenshots/look-feel-crimson.svg" alt="Look and feel, Crimson palette" width="24%">
  <img src="assets/screenshots/look-feel-light.svg" alt="Look and feel, Light theme" width="24%">
  <img src="assets/screenshots/device-spoofing.svg" alt="Device spoofing" width="24%">
</p>

<p align="center">Settings · Look &amp; feel · Palettes · Device spoofing</p>

<p align="center">📸 <strong>My Instagram:</strong> <a href="https://www.instagram.com/it3sbxi">@it3sbxi</a> — tap to open Instagram</p>

## ✿ App icons

<p align="center">
  <img src="assets/icons/girl.png" alt="Lain Girl icon" width="13%">
  <img src="assets/icons/classic.png" alt="Classic Lain icon" width="13%">
  <img src="assets/icons/midnight.png" alt="Midnight icon" width="13%">
  <img src="assets/icons/sunset.png" alt="Sunset icon" width="13%">
  <img src="assets/icons/mint.png" alt="Mint icon" width="13%">
  <img src="assets/icons/box.png" alt="Box Girl icon" width="13%">
  <img src="assets/icons/purple.png" alt="Purple Head icon" width="13%">
</p>

<p align="center">Lain Girl · Classic Lain · Midnight · Sunset · Mint · Box Girl · Purple Head — pick yours in <strong>Look &amp; feel → App icon</strong>. PNG files live in <a href="assets/icons">assets/icons</a>.</p>

---

## ✿ What makes LainBox different

Most cloners stop at running a second copy. LainBox treats the clone as something you can *shape*: import a patch file and it works out what the patch needs, builds a cached overlay in the background with live progress, and only lets the app launch once the overlay is finished — blocked with an error sound before, a finished popup with a success sound after. Universal patches (Remove Ads, Hide Root, Allow Screenshots, and more) are one tap per app.

The patch engine itself is hot-updatable and editable inside the app, so small engine fixes don't mean downloading a whole new APK. And when something breaks, the Send logs collector bundles the evidence into one zip you choose to share — nothing is uploaded silently.

---

## ✿ Feature atlas

<table>
  <tr>
    <td width="50%" valign="top">
      <strong>🫧 Virtual users &amp; cloning</strong><br>
      Clone installed apps or import APKs into separate virtual users, each with isolated data. Swipe between users; imports land in the user you're looking at.<br><br>
      <code>Multi-user</code> <code>APK import</code> <code>Shortcuts</code>
    </td>
    <td width="50%" valign="top">
      <strong>🧩 LainPatch runtime patching</strong><br>
      APK Editor <code>patch.txt</code> packs and plain patch files applied as a cached overlay — match/replace, add/remove files, manifest and compiled-resource editing, swaps and start hooks. No APK rebuild, no re-sign.<br><br>
      <code>Overlay cache</code> <code>Needs preflight</code> <code>Launch gate</code>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>🪄 Morphe &amp; ReVanced bundles</strong><br>
      An embedded Morphe Patcher runs compiled <code>.mpp</code>/<code>.rvp</code> patches on the merged guest. Multi-app bundles only show patches for the app you're patching, plus universals. Discovery browses the Patch Bundle Registry with download progress.<br><br>
      <code>Per-app filtering</code> <code>Discovery</code> <code>Patches Manager</code>
    </td>
    <td width="50%" valign="top">
      <strong>🎛️ Universal patches</strong><br>
      One-tap toggles per cloned app: Remove Ads, Remove Tracking, Allow Screenshots, Block Vibration, Keep Screen On, Hide Root, license/signature-check removal, and more.<br><br>
      <code>Remove Ads</code> <code>Hide Root</code> <code>Per-app</code>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>👑 Virtual Root &amp; modules</strong><br>
      Per-app Virtual Root (<code>su</code>) inside the sandbox without host root, a Magisk-style Superuser screen, a modern LSPosed module manager with per-user/per-app scope, and built-in Toki features for TikTok.<br><br>
      <code>Virtual su</code> <code>LSPosed</code> <code>Toki</code>
    </td>
    <td width="50%" valign="top">
      <strong>🎭 Spoofing</strong><br>
      Per-profile device and SIM spoofing with country presets, fake location, and network-identity controls — fake local IP/gateway/DNS, proxy and optional Tor routing, timezone/locale spoofing.<br><br>
      <code>Device</code> <code>SIM</code> <code>Proxy / Tor</code>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>🌐 Real wires, with off switches</strong><br>
      A cloned VPN can create a real TUN (with a main-menu disable toggle), and GMS delegation can let clones reach host Google services. Both reach outside the sandbox, so both can be turned off — clones otherwise stay on virtual storage and share nothing.<br><br>
      <code>Cloned VPN</code> <code>GMS delegation</code> <code>Isolation first</code>
    </td>
    <td width="50%" valign="top">
      <strong>🎨 Lain theme</strong><br>
      Pastel bento UI in Light, Dusk, Dark, and OLED with switchable palettes, Space Grotesk, spring motion, pill switches everywhere, soft SoundPool effects per action, and multiple app-icon looks.<br><br>
      <code>Palettes</code> <code>Sounds</code> <code>Icon looks</code>
    </td>
  </tr>
</table>

### And a lot more

- **Patches Manager** — every downloaded or imported patch lives in one central library, ready to add to another app without downloading again
- **Hot-updatable patch engine** with an in-app Engine Editor and a small script layer
- **Built-in Gallery and File Manager** (host-only; clones stay on virtual storage unless you grant all-files access)
- **Forced update splash** — when a newer release exists, the app shows what's new and updates in place, keeping clones and data
- **Send logs** — one-tap log bundle for bug reports, shared only when you tap share
- **Android 14+/16 hardening**, work-profile support, and TikTok/Toki compatibility work

---

## ✿ Install

1. Download `app-debug.apk` from the [latest release](https://github.com/Itsbxi/lainbox/releases/latest).
2. Install it (allow installs from your browser/file manager when Android asks).
3. Open LainBox Virtual, clone an app, and launch it. Long-press a clone for Patch, Virtual Root, and more.

> **Package name:** LainBox Virtual now uses `com.lainbox.virtual`. Builds with the new package install as a fresh app next to older Blacks BlackBox builds — clones and settings do not carry over automatically. Later builds with the same package and signing key install over each other keeping data.

> **Phone Manager warning:** some OEM scanners (e.g. OPPO Phone Manager) flag virtualization/hooking apps as a "risk". That's a heuristic on what the app *can* do, not a detection of malware in it. Tap **Ignore** / **Add to allowlist** if you trust the build you downloaded from this repo's releases.

---

## ✿ How patching works

1. **Add a patch** to a cloned app — an APK Editor pack, a Morphe/ReVanced bundle from Discovery or your files, or a universal toggle. Virtual Root is enabled for patched apps.
2. **LainPatch checks what it needs** and skips impossible steps with a reason instead of freezing.
3. **The overlay builds in the background** with a live 0–100% progress bar. Trying to launch early shows a "can't open yet" popup with an error sound.
4. **When it finishes**, a popup offers **Launch now** with a success sound. The overlay is cached — it only rebuilds when the patch, engine, or app changes.

Full format and engine details live in [LAINPATCH.md](LAINPATCH.md).

---

## ✿ How the project is structured

| Module | What it is |
|---|---|
| `app/` | The LainBox Virtual UI — apps, settings, Look & feel, Patch, Discovery, Patches Manager |
| `Bcore/` | The virtualization core and the LainPatch engine (`top.niunaijun.blackbox`) |
| `black-reflection/` | Reflection helpers for hidden Android APIs |
| `compiler/` | Annotation processor generating reflection proxies |
| `blackbox-gallery-stub/` | The virtual gallery stub installed into virtual users |

Internal code names still say BlackBox in places; the app, package, and UI are LainBox Virtual.

---

## ✿ Building

You need JDK 17+ and the Android SDK. CI is the reference build:

```bash
./gradlew :app:assembleDebug
./gradlew :Bcore:buildPatchEngineDex   # hot-update engine dex
```

Releases are built by GitHub Actions on every push to `main` and published with the APK plus `lainpatch-engine-v<N>.dex` for the in-app engine updater. Debug builds use one fixed public debug key so they install over each other keeping data — it is a debug key, not a release identity.

---

## ✿ Privacy & safety notes

- Clones run on **virtual storage**; only the built-in File Manager (host side) can reach real phone storage, unless you grant a clone all-files access yourself.
- **GMS delegation is opt-in**: with it on, host Google services see LainBox's identity and per-guest Google data can merge under it; with it off, nothing is shared.
- **Cloned VPN** routing is real and phone-wide (one VPN at a time on Android); the menu toggle blocks it immediately.
- LainBox sends an **anonymous** ping at most once a day (on by default; turn it off in Settings → Privacy → "Share anonymous usage stats"): a random install id, app version, Android version and language, so the developer can count users and countries. No IP stored, no app names, no accounts. Turning it off deletes the id.
- Logs leave the phone **only** through the Send logs actions you tap. No silent upload.
- Virtual Root is a sandbox compatibility layer, not host privilege escalation: guests still share the host UID.

---

## ✿ Contributing

Issues and pull requests are welcome. If a cloned app misbehaves, attach a **Send logs** zip for that app plus your Android version and what you tapped — it makes diagnosis possible. Please keep changes scoped, and say plainly what is not wired yet rather than shipping a toggle that does nothing.

---

## ✿ Credits

- [Itsbxi](https://github.com/Itsbxi) — LainBox Virtual, LainPatch, and this fork's direction
- BlackBox / NewBlackbox upstream — the virtualization core this is built on
- [Morphe](https://github.com/MorpheApp) — the embedded patcher (GPL-3.0; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md))
- [Orion Store](https://github.com/RookieEnough/Orion-Store) — UI inspiration for the Lain theme and this README's layout

## ✿ License

See [LICENSE](LICENSE). Bundled third-party components keep their own licenses — distributing builds that embed Morphe Patcher makes the combined work GPL-3.0, as noted in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
