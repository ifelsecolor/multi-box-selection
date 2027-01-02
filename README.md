<h1 align="center">Multi Box Selection</h1>
<p align="center">An unofficial addon for <a href="https://modrinth.com/mod/axiom">Axiom</a></p>
<p align="center"><code>Minecraft 1.21–1.21.11 &amp; 26.1–26.4.1</code> · <code>Fabric</code> · <code>Client-side</code> · <code>v0.6.0-beta.1</code></p>

---

Multi Box Selection adds a new mode to Axiom's Box Select tool. I built it to export entire rows of trees, houses, or other builds without selecting and saving each one by hand.

## Features

- **Multi Box** — Adjust the size, spacing, and alignment of each box in a grid.
- **Batch export** — Save each box as a separate blueprint in one go.
- **Custom names** — Number files automatically or include coordinates in their names.
- **Tool Masks** — Use Axiom's masks to filter out blocks such as the ground.
- **Skip Empty Box** — Leave out boxes that contain only air.
- **Performance settings** — Adjust how Axiom displays and copies large selections.

---

## Installation

### Requirements

| Dependency | Version |
| :--- | :--- |
| Minecraft Java Edition | 1.21–1.21.11 or 26.1–26.4.1 (released versions only) |
| Fabric Loader | 0.20.1+ |
| [Fabric API](https://modrinth.com/mod/fabric-api) | Match your Minecraft version |
| [Axiom](https://modrinth.com/mod/axiom) | 6.2.1 only |
| Java | 21+ for 1.21.x, 25+ for 26.x |

Close Minecraft, remove any previous Multi Box Selection JAR and place `multi-box-0.6.0-beta.1.jar` in your profile's `mods` folder. Use the same addon JAR on every supported version. Axiom and Fabric API must match your Minecraft version.

This beta passed headless Fabric tests on all 19 releases listed in `resources/fabric.mod.json` using Java 25 and Loader 0.20.1. The tests check Mixin injection, selection storage and blueprint header round-tripping, not rendering or full in-game exports.

## Usage

<p align="center">
  <a href="https://youtu.be/jKn_yiqkJSM">
    <img src="https://i.ytimg.com/vi/jKn_yiqkJSM/hqdefault.jpg" width="480" alt="Multi Box Selection tutorial"><br>
    Watch the tutorial on YouTube
  </a>
</p>

### Creating a grid

Open the Axiom editor and go to **Box Select → Type → Multi Box**.

Set **Box Size** to fit one build and **Spacing** to the gap between builds. Both fields use **X, Z, Y** order, with height last. Drag over the area and check that each outline surrounds one build.

### Exporting blueprints

> [!NOTE]
> Turn off **Copy Entities** before using either export button.

- **Save grid directly** — Click this before pressing Enter if you only need the blueprints.
- **Save Blueprints** — Press Enter to confirm the selection first, then click this under **Actions**.

Keep `{number}` in both the blueprint name and the file name. For example, `tree_{number}` produces:

```text
tree_1.bp
tree_2.bp
tree_3.bp
```

Choose an empty folder and keep the editor open until the export finishes. If a file already exists, the export stops rather than overwriting it.

---

## Compatibility

This version only works with **Axiom 6.2.1**. The addon disables itself if it detects a different version.

> [!WARNING]
> This release is experimental. Back up your world and try a small grid before exporting a large collection.

## Issues

[Open an issue](https://github.com/ifelsecolor/multi-box-selection/issues) to report a bug or suggest a feature. For bugs, include your mod versions and the steps to reproduce the problem.

<details>
<summary>Building from source</summary>

Install JDK 25 and PowerShell 7, then run `pwsh -File ./build.ps1` from the repository root. The first build downloads the dependencies listed in `tools/dependencies.lock`, checks their SHA-256 hashes and caches them under `work/deps`. No launcher profile is required. Only the addon classes and resources go into the JAR in `outputs/`.

Edit `src/multibox` once. The build compiles against Minecraft 26.3 and generates a second set of classes for Fabric's 1.21.x intermediary names. `Gate` selects the Mixin set at startup. When adding Minecraft API calls, update `tools/Legacy.java` and check the signatures on both version families. Do not commit generated classes or dependency JARs.

</details>

---

<p align="center"><sub>Developed by ifelsecolor · Not affiliated with or endorsed by Moulberry or the Axiom team.</sub></p>
