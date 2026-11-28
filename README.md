<div align="center">
  <img src="src/main/resources/assets/agricraft/textures/logo.png" alt="AgriCraft Zen++ Logo" width="96" />
  <h1>AgriCraft Zen++</h1>
  <p>
    <a href="https://github.com/LunnXun/AgriCraft-ZenPlusPlus/releases/latest">
      <img src="https://img.shields.io/github/v/release/LunnXun/AgriCraft-ZenPlusPlus" alt="GitHub Release" />
    </a>
    <a href="LICENSE">
      <img src="https://img.shields.io/github/license/LunnXun/AgriCraft-ZenPlusPlus" alt="License" />
    </a>
  </p>
</div>

> [!IMPORTANT]
> - **VintageFix compatibility**: If VintageFix is installed, turn off `mixin.mod_opts.agricraft` in its configuration (required for this fork as well as upstream Refitbench/AgriCraft).
> - **Switching from old AgriCraft**: Generally advised to refresh configurations when switching from the old AgriCraft to this **refitted version** (and look out for patch notes, as some versions may require refreshing configurations to see the changes).

This fork is maintained by **Lun_Xun** and is based on [Refitbench/AgriCraft](https://github.com/Refitbench/AgriCraft).

Fork repository: [LunnXun/AgriCraft-ZenPlusPlus](https://github.com/LunnXun/AgriCraft-ZenPlusPlus).

Refitbench is a suborganization of [CleanroomMC](https://cleanroommc.com) that concentrates on maintaining and developing old open-source mods on 1.12.2.

### Fork changes

- Local build setup with Gradle daemon JVM selection and Java 8 compilation.
- Fork maintainer attribution and license files included in packaged artifacts.
- CraftTweaker ZenScript support for defining and modifying plants, soils, mutations, preset fertilizers, startup-registered runtime crop event callbacks, per-crop modifiers, and decoupled dynamic growth stages (1–64).
- Bundled JSON defaults are generated only when `config/agricraft/json` is missing; subsequent startup loads preserve edits and deletions without writing back.
- Work-in-progress items that are not yet guaranteed in all runtime setups are tracked in [WIP.md](WIP.md).

### Installation

- Minecraft 1.12.2 with Forge, or a compatible Cleanroom environment. Standard Forge runs on Java 8; Cleanroom is optional.
- CraftTweaker2 is required separately. This release is built and tested against `1.12-4.1.20.711`.
- Install the `agricraft-<version>.jar` from this repository's GitHub Releases in place of the original AgriCraft JAR. InfinityLib is bundled.
- Install the same mod version, scripts, and custom texture resources on the client and server.

### ZenScript API & Wiki

Full bilingual documentation (getting started, complete API reference, crop events, dynamic growth stages, examples, and developer guide) is available on the **[GitHub Wiki](https://github.com/LunnXun/AgriCraft-ZenPlusPlus/wiki)** ([简体中文](https://github.com/LunnXun/AgriCraft-ZenPlusPlus/wiki/ZH-Home) | [English](https://github.com/LunnXun/AgriCraft-ZenPlusPlus/wiki/EN-Home)).

`Plants`, `Soils`, and `Mutations` provide `create(id)` and `modify(id)`; `Fertilizers` provides `create(id)` with preset growth behavior; `Crops` (and `PlantBuilder`) provide startup-registered runtime crop event callbacks (`onPlant`, `onInteract`, `onFertilize`, `onGrowthCheck`, `onGrown`, `onHarvestPrepare`, `onHarvested`, `onRemove`) with per-crop `customData`, named modifiers, dynamic growth stages & texture mapping, and synced tooltips. Every builder must finish with `.register()`.

These APIs configure definitions and event handlers during startup on top of JSON. They do not support runtime script reloading, and do not add dedicated scripting APIs for irrigation, machines, or other runtime systems.

Bundled JSON defaults are generated only if the entire `config/agricraft/json` directory is missing. Removing individual files or only `json/defaults` preserves those deletions. Remove the whole `json` directory to regenerate defaults; updates do not automatically add defaults to an existing directory. Server-synchronized JSON is cached separately in `config/agricraft/cache/json`.

### Changes inherited from Refitbench

#### General Changes
- Fixed lighting on blocks in-world and in-GUIs.
- Fixed recipes not differentiated from each other, and being grouped in JEI/HEI together.
- Removed Reflections library which incurred a lot of memory usage in instances.
- Fixed Biomes O' Plenty Farmland/Soil Compatibility
- Proper collision for water tanks
- WAILA/HWYLA support for crop sticks
- TerraFirmaCraft and TFC Rocks+ native soil support

#### Technical Changes
- AIO. No need to download InfinityLib, and packs AgriCore, AgriPlants all in one repository.
- Relocated JOML from `org.joml` => `com.infinityraider.org.joml`
- Code Cleanups
- Optimizations when suppressing model errors

### Building locally

- Use the included Gradle 9.2.1 wrapper. RetroFuturaGradle 2.0.2 requires Java 25 to run the build.
- `gradle/gradle-daemon-jvm.properties` selects Java 25 for the Gradle daemon, with download URLs when no matching local JDK is detected. This also works when the shell's `JAVA_HOME` points to Java 8.
- Compilation and tests still use a Java 8 toolchain. The Foojay toolchain resolver can provision it if needed.
- In IntelliJ IDEA, select the wrapper and Java 25 for Gradle. Do not change the project's Java language level to 25.

From PowerShell in the project directory:

```powershell
.\gradlew.bat build
```

The `build` task compiles the mod, runs tests, and produces the packaged artifacts under `build/libs`. To run only tests, use `.\gradlew.bat test`.

Pushing a version tag matching `mod_version` (for example, `2.19.0` or `v2.19.0`) builds and tests the project in GitHub Actions, uses the matching CHANGELOG entry as the release notes, and attaches the runtime JAR to a GitHub Release. Maven, CurseForge, and Modrinth publishing are disabled and are not part of the release workflow yet.

### License and attribution

This fork remains under the [MIT License](LICENSE).

- Upstream copyright: Copyright (c) 2022 InfinityRaider, RefitBench.
- Fork modifications: Copyright (c) 2026 Lun_Xun.
- Upstream authors, contributor credits, and source-file author comments are retained. The bundled InfinityLib keeps its upstream author metadata.

Bundled third-party licenses are listed in [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES). Built JARs include both license files under `META-INF`.

Visit the [mod page for more information on mod mechanics](https://www.curseforge.com/minecraft/mc-mods/agricraft)
