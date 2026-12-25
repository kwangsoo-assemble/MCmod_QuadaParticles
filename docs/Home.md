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
| `quada.format` | Always `1` |

A file with a vanilla name, such as `assets/minecraft/particles/flame.json`, replaces that vanilla particle.
Take the file out of the pack and reload to get the vanilla particle back.

## Fields of `quada`

| Field | Meaning |
|---|---|
| `parent` | Name of another particle to start from. This file then overrides it field by field |
| `vars` | Named numbers that the caller can change, with their defaults |
| `curves` | Named curves as points, `[[0, 0], [0.2, 1], [1, 0]]` |
| `keep` | Values worked out once at birth and kept |
| `birth` | Values set once at birth |
| `tick` | Values worked out again every tick |
| `look` | How the particle is drawn |

Every number in `keep`, `birth` and `tick` can also be a formula in quotes.
Fields run in the order they are written, and each one sees the result of the ones above it.

```json
{
  "textures": ["mypack:dust"],
  "quada": {
    "format": 1,
    "vars": { "big": 1 },
    "curves": { "grow": [[0, 0], [0.12, 1], [0.6, 0.7], [1, 0]] },
    "keep": { "wave": "rand(0, 1000)" },
    "birth": { "lifetime": "rand(40, 80)", "gravity": -0.04, "friction": 0.94 },
    "tick": {
      "xd": "xd + (noise(wave + age * 0.07) - 0.5) * 0.008",
      "size": "0.11 * big * curve(grow, life)",
      "alpha": "0.7 + 0.3 * sin(age * 0.9 + wave)"
    },
    "look": { "layer": "add", "light": 15 }
  }
}
```

A blue version of it only needs its parent and what is different:

```json
{ "quada": { "parent": "mypack:dust", "tick": { "r": 0.3, "g": 0.6 } } }
```

## Values

You can read all of these in a formula.

| Value | Meaning | Default | Can be set in |
|---|---|---|---|
| `x` `y` `z` | Position in the world | where it was spawned | `birth`, `tick` |
| `xd` `yd` `zd` | Speed, in blocks per tick | from the caller | `birth`, `tick` |
| `size` | Half of the width, in blocks | `0.1` | `birth`, `tick` |
| `r` `g` `b` `alpha` | Color, from 0 to 1 | `1` | `birth`, `tick` |
| `roll` | Turn of the picture, in radians | `0` | `birth`, `tick` |
| `gravity` | 1 falls like a vanilla particle, below 0 rises | `0` | `birth`, `tick` |
| `friction` | Part of the speed kept each tick | `0.98` | `birth`, `tick` |
| `lifetime` | Life in ticks | `40` | `birth` |
| `age` | Ticks since birth | | |
| `life` | Age from 0 to 1 | | |
| `speed` | Length of the speed | | |
| `on_ground` | 1 while it lies on a block | | |
| `born` `ending` | 1 on the first tick, 1 on the last tick | | |
| `distance` | Blocks to the camera | | |
| `time` | World time in ticks | | |
| `light` | Light where the particle is, 0 to 15 | | |

The names in your `vars` and `keep` can be read too.
They must not be the same as a value or a function.

## Formulas

- Operators: `+ - * / % ^`, `< <= > >= == !=`, `&& || !`, `condition ? a : b`. True is 1 and false is 0.
- Numbers: `pi`, `tau`. Angles are in radians, and `rad(90)` turns degrees into radians.
- One value: `sin` `cos` `tan` `abs` `sign` `floor` `ceil` `round` `fract` `sqrt` `exp` `rad` `noise`
- Two values: `min` `max` `pow` `atan2` `mod` `step` `hash` `rand(from, to)` `curve(name, position)`
- Three values: `clamp(a, low, high)` `mix(a, b, part)` `smoothstep(from, to, a)`

`rand` gives a new number each time it runs, so put it in `keep` or `birth` when the value should stay.
`noise` moves smoothly between 0 and 1, and changes to a new value about once per whole number.
A result that is not a number, such as a division by zero, is ignored and the old value stays.

## Movement

Each tick runs in the same order as a vanilla particle: `tick` formulas, gravity, move, friction.
Particles stop at blocks and slide along them, with a box of 0.2 blocks around the center.
On the ground they also lose 30 percent of their sideways speed each tick.

## Look

| Field | Values | When left out |
|---|---|---|
| `layer` | `opaque`, `translucent`, or `add` | Chosen from the picture, as in vanilla |
| `see_through` | `true` draws the particle through walls | `false` |
| `light` | `world`, or a whole number from `0` to `15` | `world`: the light where the particle is |
| `frame` | `by_age`, `random`, or a formula | `by_age`: plays all `textures` once over its life |

- `add` adds the picture to what is behind it, so it only makes things brighter. Black adds nothing.
- With `add`, use `light: 15` for something that glows by itself. With `world` it gets dim in dark places.
- `see_through` particles are always blended, even with `"layer": "opaque"`.
- Both work with and without an Iris shader pack. A shader pack applies its own colors and bloom.
- With a shader pack on, `see_through` particles also cover your own arm in first person.
- With Improved Transparency on, blended things in front of a `see_through` particle still show over it. Solid blocks do not.
- `frame` as a formula counts from 0 and starts over after the last picture.

## Figura

Avatars spawn these particles by name, like any other: `particles:newParticle("mypack:dust", pos)`.
What the script sets is added on top of the file:

| Script | Effect |
|---|---|
| `setColor` | Multiplied with the color of the file |
| `setScale` | Multiplied with the size of the file |
| `setLifetime` | Used instead of the one in the file |
| `setGravity` | Used instead of the one in `birth`. A `tick` formula still wins |
| `setPhysics(false)` | Goes through blocks |

The global `quadaParticles` does the rest. It is `nil` for people without the mod.

| Function | Effect |
|---|---|
| `quadaParticles:setSeed(particle, seed)` | The same seed looks the same on every screen. Call it right after `newParticle` |
| `quadaParticles:setVar(particle, name, value)` | Changes one of the `vars` |
| `quadaParticles:getVar(particle, name)` | Reads one of the `vars` |

## Errors

Errors are written to `logs/latest.log` with the file, the pack, the field and the place in the formula.
All mistakes of a file are listed at once.
A particle with a broken file keeps its last working version until the file is fixed.
A field that this version does not know is an error too, so a typo never passes silently.

## Servers

The particle exists on the client only.
A server does not know the name, so the vanilla `/particle` command cannot send it.
