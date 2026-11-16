# AgriCraft Zen++

This fork is maintained by **Lun_Xun** and is based on [Refitbench/AgriCraft](https://github.com/Refitbench/AgriCraft).

Fork repository: [LunnXun/AgriCraft-ZenPlusPlus](https://github.com/LunnXun/AgriCraft-ZenPlusPlus).

Refitbench is a suborganization of [CleanroomMC](https://cleanroommc.com) that concentrates on maintaining and developing old open-source mods on 1.12.2.

### Fork changes

- Local build setup with Gradle daemon JVM selection and Java 8 compilation.
- Fork maintainer attribution and license files included in packaged artifacts.
- CraftTweaker ZenScript support for defining and modifying plants, soils, mutations, and preset fertilizers during startup.
- Bundled JSON defaults are generated only when `config/agricraft/json` is missing; subsequent startup loads preserve edits and deletions without writing back.

### ZenScript plant API

The first scripting layer is documented in [docs/zenscript-plants.md](docs/zenscript-plants.md). Scripts use `Plants.create(id)` and `Plants.modify(id)`, and every builder must finish with `.register()`.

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

### Notes:
- Generally advise to refresh configurations when switching from the old AgriCraft to this **refitted version**!
  - (And look out for patch notes, some versions may require you to refresh configurations to see the changes)
- If VintageFix is installed, turn off `mixin.mod_opts.agricraft` in their configuration.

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

Pushing a version tag matching `mod_version` (for example, `2.18.0` or `v2.18.0`) builds the project in GitHub Actions and attaches the runtime JAR to a GitHub Release. Maven, CurseForge, and Modrinth publishing are disabled and are not part of the release workflow yet.

### License and attribution

This fork remains under the [MIT License](LICENSE).

- Upstream copyright: Copyright (c) 2022 InfinityRaider, RefitBench.
- Fork modifications: Copyright (c) 2026 Lun_Xun.
- Upstream authors, contributor credits, and source-file author comments are retained. The bundled InfinityLib keeps its upstream author metadata.

Bundled third-party licenses are listed in [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES). Built JARs include both license files under `META-INF`.

Visit the [mod page for more information on mod mechanics](https://www.curseforge.com/minecraft/mc-mods/agricraft)
