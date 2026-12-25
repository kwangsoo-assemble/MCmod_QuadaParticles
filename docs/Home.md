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

A file with a vanilla name, such as `assets/minecraft/particles/flame.json`, replaces that vanilla particle.
Take the file out of the pack and reload to get the vanilla particle back.

## Errors

Errors are written to `logs/latest.log` with the file, the pack and the field.
A particle with a broken file keeps its last working version until the file is fixed.

## Servers

The particle exists on the client only.
A server does not know the name, so the vanilla `/particle` command cannot send it.
