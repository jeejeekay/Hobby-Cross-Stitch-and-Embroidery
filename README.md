# Hobby Cross Stitch and Embroidery: the source of every version

This branch holds the one copy of the mod. `python3 generate.py <folder>` writes it out for each Minecraft version,
and each of those is what the branch `mc/<version>` holds. Change the mod here, never in an `mc/` branch.
How the mod plays, credits and licences are in [`projects/root/README.md`](projects/root/README.md), the readme of every version.

| | |
|---|---|
| `versions.json` | The Minecraft versions, and the loader, library and build tool versions for each |
| `generate.py` | Writes the versions. Its top lines explain the `//#if MC >= 1.21.5` lines in the sources |
| `src/common/` | The mod itself. No loader code in here |
| `src/forge/`, `src/neoforge/`, `src/fabric/` | How each loader starts the mod, registers things and sends messages |
| `src/check/` | The in-game test. Never part of a jar that is given out |
| `projects/` | The build files of each loader, and the readme and build workflow every branch gets |

A commit here with `[test]` in its message builds all 28 jars, installs each in a real game and plays through the mod,
alone and on a dedicated server (`[test 1.21.1 26.4-fabric]` for some of them). The tested jars go to the branch `ci-out/jars`.

| Jar | Minecraft |
|---|---|
| Forge | 1.20.1 |
| NeoForge | 1.20.4, 1.20.6, 1.21.1, 1.21.3, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3, 26.4 |
| Fabric (with Fabric API) | 1.20.1, 1.20.3-1.20.4, 1.20.5-1.20.6, 1.21-1.21.1, 1.21.2-1.21.3, 1.21.4, 1.21.5, 1.21.6-1.21.8, 1.21.9-1.21.10, 1.21.11, 26.1-26.1.2, 26.2, 26.3, 26.4 |
