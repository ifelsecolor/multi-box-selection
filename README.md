<h1 align="center">Multi Box Selection</h1>
<p align="center">An unofficial addon for <a href="https://modrinth.com/mod/axiom">Axiom</a></p>
<p align="center"><code>Minecraft 26.3</code> · <code>Fabric</code> · <code>Client-side</code> · <code>v0.5.3</code></p>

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
| Minecraft Java Edition | 26.3 |
| [Fabric API](https://modrinth.com/mod/fabric-api) | 26.3 compatible |
| [Axiom](https://modrinth.com/mod/axiom) | 6.2.1 only |

Close Minecraft and place `multi-box-0.5.3-mc26.3.jar` in your profile's `mods` folder alongside Axiom and Fabric API. Launch the game with Fabric.

## Usage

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

## Issues

[Open an issue](https://github.com/ifelsecolor/multi-box-selection/issues) to report a bug or suggest a feature. For bugs, include your mod versions and the steps to reproduce the problem.

<details>
<summary>Building from source</summary>

On Windows, install JDK 25 and PowerShell 7. Launch a Modrinth App profile named `Fabric 26.3` with Fabric Loader 0.20.1, Fabric API, and Axiom 6.2.1 at least once. Run `./build.ps1` from the project folder. The JAR will appear in `outputs/`.

</details>

---

<p align="center"><sub>Developed by ifelsecolor · Not affiliated with or endorsed by Moulberry or the Axiom team.</sub></p>
