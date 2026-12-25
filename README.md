# MCmod_QuadaParticles

A Fabric mod that adds custom particles from resource packs for Minecraft 26.4.1.
This mod was written with an AI coding tool (Claude Code) and is checked by the maintainer in real use.

## At a glance

| Item | Value |
|---|---|
| Version | `0.3.0` (test build) |
| Target | Minecraft 26.4.1, Fabric, client only |
| Requires | Fabric Loader 0.20.1+, Fabric API |
| Works with | Iris, Figura (both optional) |
| Java | 25 |

## What it does

- Reads `assets/<namespace>/particles/<name>.json` files that have a `quada` block.
- Registers each one as a real particle type, so anything that spawns particles by name can use it.
- Picks up new, changed and removed particles on a resource reload (F3+T), without a restart.
- Moves, colors and animates particles with formulas in the file, and lets a file build on another one.
- Draws particles as normal, as added light, or through walls, with and without an Iris shader pack.
- Gives Figura avatars a `quadaParticles` global: same-looking particles on every screen, and values to change.
- Keeps the last working version of a particle when its file has an error, and logs which field is wrong.

Bouncing, rules, sounds and other shapes come in later versions.

## More

- [Particle files](docs/Home.md): the file format, formulas and Figura functions of this version

## Building

`./gradlew build` with JDK 25 gives `build/libs/quadaparticles-<version>+26.4.1.jar`.

## License

[MPL-2.0](LICENSE)
