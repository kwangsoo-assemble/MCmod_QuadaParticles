# MCmod_QuadaParticles

A Fabric mod that adds custom particles from resource packs for Minecraft 26.4.1.
This mod was written with an AI coding tool (Claude Code) and is checked by the maintainer in real use.

## At a glance

| Item | Value |
|---|---|
| Version | `0.8.0` (test build) |
| Target | Minecraft 26.4.1, Fabric, client only |
| Requires | Fabric Loader 0.20.1+, Fabric API |
| Works with | Iris, Figura, FiguraFSB (all optional) |
| Java | 25 |

## What it does

- Reads `assets/<namespace>/particles/<name>.json` files that have a `quada` block.
- Registers each one as a real particle type, so anything that spawns particles by name can use it.
- Picks up new, changed and removed particles on a resource reload (F3+T), without a restart.
- Moves, colors and animates particles with formulas in the file, and lets a file build on another one.
- Lets particles bounce, slide, stick or float, with a box of their own size.
- Runs rules, for example to play a sound and make smoke when a particle lands, and lets one particle set off a whole effect.
- Carries particles with wind and pull points that a server sets for everyone, and blows them aside when someone walks by.
- Keeps particles apart from each other, so a crowd spreads out instead of piling up in one point.
- Lets blocks, items, entities, biomes and areas give off particles by themselves, from a small file in the pack.
- Replaces a vanilla particle such as smoke or flame when a file has its name.
- Draws a particle as a picture, crossed pictures, a small block, a ribbon along its way, or an item model.
- Turns it to the camera, along its flight, flat on the side it hit, or any fixed way, and stretches it with speed.
- Draws particles as normal, as added light, through walls, or with soft edges, with and without an Iris shader pack.
- Gives Figura avatars a `quadaParticles` global: same-looking particles on every screen, values to change, particles that follow a model part, and a call when one lands.
- Plays the one-time bursts a server sends, also for people without an avatar, and lets other mods play the same bursts from Java.
- Keeps emitters going that a server has turned on, also for people who join later, and clears particles by tag.
- Keeps the last working version of a particle when its file has an error, and logs which field is wrong.

## More

- [Particle files](docs/Home.md): the file format, formulas and Figura functions of this version
- `/qparticles stats` shows how many particles there are and how long they take

## Building

`./gradlew build` with JDK 25 gives `build/libs/quadaparticles-<version>+26.4.1.jar`.

## License

[MPL-2.0](LICENSE)
