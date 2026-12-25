# Particle files

One particle is one file: `assets/<namespace>/particles/<name>.json`.
The particle is then called `<namespace>:<name>`.

```json
{
  "textures": ["mypack:spark"],
  "quada": { "format": 1 }
}
```

| Field | Meaning |
|---|---|
| `textures` | Same as in vanilla. `mypack:spark` is `assets/mypack/textures/particle/spark.png` |
| `quada` | Marks the file as ours. Files without it are left to vanilla |
| `quada.format` | Always `1` in this version |
| `quada.look` | How the particle is drawn. Optional, see below |

A file with a vanilla name, such as `assets/minecraft/particles/flame.json`, replaces that vanilla particle.
Take the file out of the pack and reload to get the vanilla particle back.

## Look

```json
{
  "textures": ["mypack:glow"],
  "quada": {
    "format": 1,
    "look": { "layer": "add", "light": 15, "see_through": false }
  }
}
```

| Field | Values | When left out |
|---|---|---|
| `layer` | `opaque`, `translucent`, or `add` | Chosen from the picture, as in vanilla |
| `see_through` | `true` draws the particle through walls | `false` |
| `light` | `world`, or a number from `0` to `15` | `world`: the light where the particle is |

- `add` adds the picture to what is behind it, so it only makes things brighter. Black adds nothing.
- With `add`, use `light: 15` for something that glows by itself. With `world` it gets dim in dark places.
- `see_through` particles are always blended, even with `"layer": "opaque"`.
- Both work with and without an Iris shader pack. A shader pack applies its own colors and bloom.
- With a shader pack on, `see_through` particles also cover your own arm in first person.
- With Improved Transparency on, blended things in front of a `see_through` particle still show over it. Solid blocks do not.

## Errors

Errors are written to `logs/latest.log` with the file, the pack and the field.
A particle with a broken file keeps its last working version until the file is fixed.

## Servers

The particle exists on the client only.
A server does not know the name, so the vanilla `/particle` command cannot send it.
