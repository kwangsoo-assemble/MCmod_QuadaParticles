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
| `textures` | Same as in vanilla. `mypack:spark` is `assets/mypack/textures/particle/spark.png`. `[]` makes an invisible particle, which is useful as the root of a bigger effect |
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
| `body` | Size of the box that touches things |
| `touch` | What happens when it touches blocks, bodies or water |
| `react` | How much wind, other particles and other pushes move it |
| `look` | How the particle is drawn |
| `rules` | When something happens, do something |
| `phases` `start` | Named stages of its life, and the one to begin in |
| `tag` | A name to clear it by. What it makes gets the same tag |
| `priority` | `0` to `3`. When there are too many particles, low ones are left out first. `1` when left out |

Almost every number can also be a formula in quotes.
Only `vars`, `curves`, `every`, `priority`, `light`, `planes`, `soft` and the three `tail` fields need a plain number.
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
| `xd` `yd` `zd` | Speed, in blocks per tick. A speed given by the caller beats `birth`, unless `keep` or the speed formulas in `birth` read `xd`, `yd`, `zd` or `speed` | from the caller | `birth`, `tick` |
| `size` | Half of the width, in blocks | `0.1` | `birth`, `tick` |
| `r` `g` `b` `alpha` | Color, from 0 to 1 | `1` | `birth`, `tick` |
| `roll` | Turn of the picture, in radians | `0` | `birth`, `tick` |
| `yaw` `pitch` | Turn to the side, and tilt, in radians. Added to where `facing` points it. The order is `yaw`, `pitch`, `roll` | `0` | `birth`, `tick` |
| `gravity` | 1 falls like a vanilla particle, below 0 rises | `0` | `birth`, `tick` |
| `friction` | Part of the speed kept each tick | `0.98` | `birth`, `tick` |
| `lifetime` | Life in ticks | `40` | `birth` |
| `age` | Ticks since birth | | |
| `life` | Age from 0 to 1 | | |
| `speed` | Length of the speed at the start of the tick. When it hits something, this is how fast it hit | | |
| `phase_age` | Ticks since the current phase began, 1 on its first tick | | |
| `on_ground` | 1 while it lies on a block | | |
| `touched` | 1 on the tick it touches something new | | |
| `in_water` | 1 while its center is under water | | |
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

Each tick runs in the same order as a vanilla particle: `tick` formulas, pushes, gravity, move, friction, `rules`.

```json
"body": { "width": 0.06, "height": 0.06 },
"touch": { "block": "bounce", "strength": 0.45, "ground_friction": 0.7 },
"react": { "wind": 0.5, "scatter": 1, "apart": 0.2 }
```

| Field of `body` | Meaning | When left out |
|---|---|---|
| `width` `height` | Size of the box in blocks. It is not tied to `size` | `0.2` |
| `center` | `true` puts the picture in the middle of the box. `false` puts it at the bottom, as in vanilla | `true` |

| Field of `touch` | Values | When left out |
|---|---|---|
| `block` | `none` goes through. `slide` stops and slides along. `bounce` flies back. `stick` stays there. `remove` disappears | `slide` |
| `strength` | Part of the speed kept in a bounce | `0.5` |
| `ground_friction` | Part of the sideways speed kept each tick on the ground | `0.7` |
| `entity` | Same as `block` without `stick`, for players and other living things | `none` |
| `water` | `none`, `float` rises to the surface and follows the stream, `remove` disappears | `none` |

| Field of `react` | Meaning | When left out |
|---|---|---|
| `wind` | How much the wind carries it | `1` |
| `force` | How much pull points move it | `1` |
| `scatter` | How much it is blown aside by someone who passes within 1.5 blocks | `0` |
| `apart` | How far it keeps from other particles that have `apart` too, in blocks, up to 4 | `0` |

- A particle that is removed by touching still runs its rules on that tick, with `touched` at 1.
- A particle that has come to rest looks for its ground only every 10 ticks, so many of them cost little.
- Particles more than 64 blocks away do not touch anything.
- With `apart`, two particles that are too close each move half of the way, over a few ticks. It moves them and gives no speed, so they come to rest side by side. Blocks still stop them.
- For balls that touch, use `apart` twice as large as `size`. Two different values use the middle of both.
- `apart` works between all particles that have it, up to 2000 of them. Later ones are not pushed. Keep the values close to each other, as small ones push less while much larger ones are around.

## Rules

```json
"rules": [
  { "when": "touched && speed > 0.15",
    "do": [{ "sound": { "id": "minecraft:block.lava.pop", "volume": 0.1, "pitch": "rand(1.4, 1.8)" } }] },
  { "when": "on_ground && speed < 0.02",
    "do": [{ "emit": { "particle": "minecraft:smoke" } }, "remove"] }
]
```

| Field | Meaning |
|---|---|
| `when` | Formula. The rule runs on each tick where it is not 0. Without it the rule always runs |
| `do` | List of things to do, in order |
| `once` | `true` runs the rule only the first time |
| `every` | Ticks to wait before the rule can run again. Cannot be used with `once` |

| In `do` | Effect |
|---|---|
| `"remove"` | The rest of this list still runs. Then the particle is gone and later rules are skipped |
| `{ "set": { "yd": 0.3 } }` | Changes values. The names in `keep` can be set too |
| `{ "phase": "drop" }` | Goes to another phase from the next tick. Only the first one in a tick counts |
| `{ "emit": { ... } }` | Makes other particles |
| `{ "sound": { "id": ..., "volume": ..., "pitch": ... } }` | Plays a sound for this player. Volume and pitch are 1 when left out |
| `{ "notify": "landed" }` | Tells the avatar that spawned it. See `onEvent` below |

### emit

| Field | Meaning | When left out |
|---|---|---|
| `particle` | Name of the particle, ours or vanilla | |
| `count` | How many | `1` |
| `from` | Where they start, see below | `"point"` |
| `toward` | Where a ring, disc or cone faces: `up`, `velocity`, `surface` for the side it touched, or `[x, y, z]` | `up` |
| `speed` | Speed away from the shape. Worked out for each particle, so `rand` works | `0` |
| `inherit` | `["color", "velocity"]` or one of them | nothing |
| `vars` | Values for the `vars` of the new particle | its defaults |

| `from` | Shape | They fly |
|---|---|---|
| `"point"` | One point | Any way |
| `{ "box": [x, y, z] }` | Anywhere in a box of this size | Any way |
| `{ "line": [x, y, z] }` | Along a line that ends there | Any way |
| `{ "ball": radius }` | Anywhere in a ball | Outward |
| `{ "sphere": radius }` | On the surface of a ball | Outward |
| `{ "ring": radius }` | On a circle | Outward |
| `{ "disc": radius }` | Anywhere in a circle | Outward |
| `{ "cone": angle }` | One point | Within this angle of `toward`, in radians |

New particles get their seed from the one that made them, so a whole effect looks the same on every screen.

## Phases

A phase can have its own `tick`, `touch`, `react`, `look` and `rules`.
It starts from what is written outside of `phases` and overrides that field by field. `rules` are replaced as a whole.

```json
"tick": { "alpha": "1 - life" },
"start": "fly",
"phases": {
  "fly":   { "tick": { "gravity": 0.3 }, "touch": { "block": "stick" },
             "rules": [{ "when": "touched", "do": [{ "phase": "cling" }] }] },
  "cling": { "touch": { "block": "stick" },
             "rules": [{ "when": "phase_age >= 40", "do": [{ "phase": "drop" }] }] },
  "drop":  { "tick": { "gravity": 1 }, "touch": { "block": "remove" } }
}
```

A value set in one phase stays when the next one does not set it. Here `gravity` is still 0.3 in `cling`.
Fields of `look` do not stay. They go back to what is written outside of `phases`.

## Particles that come by themselves

A second kind of file makes particles appear without anyone spawning them: `assets/<namespace>/quadaparticles/auto/<name>.json`.
The name of the file does not matter.

```json
{ "block": "minecraft:redstone_lamp[lit=true]", "particle": "mypack:glow", "chance": 0.5, "at": "top" }
```

| Field | Meaning | When left out |
|---|---|---|
| `block` | A block, written as in commands: `minecraft:campfire[lit=true]` or `#minecraft:candles` | |
| `item` | The model an item is shown with, which is the item name unless it has another `item_model`. Or an item tag, `#minecraft:swords` | |
| `entity` | An entity type or `#tag` | |
| `biome` | A biome or `#tag`. The particles float in the air there | |
| `area` | `[x, y, z, x, y, z]`, two corner blocks as in `/fill`. Alone, the particles float in the air there. Together with one of the four above, it only counts inside | everywhere |
| `particle` | Name of the particle, ours or vanilla | |
| `chance` | Above 0 and up to 1. Has to be written | |
| `count` | How many at a time, from 1 to 64 | `1` |
| `at` | `surface` on the sides you can see, `inside`, `top` or `bottom`. Not for the air | `surface` |

Write one of `block`, `item`, `entity` and `biome`, or only `area`.

- `block`: random places around you are looked at each tick, as vanilla does for torches. A block right next to you gets its chance about 4 times a second, one 8 blocks away 2 times, one 16 blocks away once in 5 seconds, and none beyond 32 blocks. A covered block makes nothing with `surface`.
- `biome` and `area`: 1334 places around you are looked at each tick. About `1334 * chance * lifetime` particles float around you, so start near `0.001`.
- `item` and `entity`: each one within 48 blocks gets its chance every tick.
- An item counts in either hand, lying on the ground, in an item frame and in an item display. In a hand the place is a guess from the way the body faces. To follow the hand of an avatar exactly, use `quadaParticles:follow`.
- Entities you cannot see are left out, but what an invisible one holds still counts.
- At most 256 come each tick, and none while 3000 of our particles are there.
- With Particles set to Decreased in Video Settings fewer come, and with Minimal none.
- The places are random on every screen, so two people do not see the same ones.
- Everyone who has the pack on sees them. To stop them, take the file out or turn the pack off.

## Limits

- A particle can make others, and those can make others, four times deep. Two particles that make each other stop there.
- All particles together make at most 512 others and 16 sounds in one tick.
- From 6000 particles on, `priority` 0 is left out. 1 goes up to 7000, 2 up to 8000, and 3 up to the vanilla limit.

`/qparticles stats` counts for one second and then shows how many there are of each and how long they take in one tick.
Only you see it.

## Look

```json
"look": { "facing": "velocity", "stretch": 1.5, "layer": "add", "light": 15 }
```

| Field | Values | When left out |
|---|---|---|
| `shape` | `quad`, `box`, `ribbon` or `item`. See below | `quad` |
| `facing` | Where the picture faces. See below | `camera` |
| `width` `height` | How many times `size` it is wide and tall. Below 0 mirrors the picture | `1` |
| `stretch` | Makes it longer by this many times the distance it moved in a tick | `0` |
| `pivot` | `[x, y]`, the point of the picture that sits on the position. `[0, 0]` is the middle, `[0, -1]` the bottom edge | `[0, 0]` |
| `double_sided` | `true` shows it from behind too | `false` |
| `layer` | `opaque`, `translucent`, or `add` | Chosen from the picture, as in vanilla |
| `see_through` | `true` draws the particle through walls | `false` |
| `soft` | Distance in blocks. It fades out where it comes this close to a block, instead of ending in a hard line | `0` |
| `light` | `world`, or a whole number from `0` to `15` | `world`: the light where the particle is |
| `frame` | `by_age`, `random`, or a formula | `by_age`: plays all `textures` once over its life |

`width`, `height`, `stretch`, `pivot` and `frame` can be formulas, worked out every tick.

### facing

| Value | The picture |
|---|---|
| `camera` | Lies flat on the screen, as in vanilla |
| `camera_y` | Stands upright and only turns sideways to the camera. Good for flames and pillars |
| `camera_point` | Points at your eyes, so it does not turn when you only look around |
| `fixed` | Faces south and stays there. Turn it with `yaw`, `pitch` and `roll`. `yaw` goes from south to west, and `"pitch": "rad(-90)"` lays it flat, facing up |
| `velocity` | Has its top toward where it flies |
| `surface` | Lies on the side it touched last |

A `fixed` or `surface` picture is seen from the front only. Add `"double_sided": true` when people can walk around it.

### shape

- `quad` is one picture. `"planes": 2` crosses two of them, like grass. It goes up to 4.
- `box` is a small block, `width` wide and deep and `height` tall. Every side shows the whole picture.
  Its sides are darker than its top like on a real block, unless `light` is a number.
- `ribbon` is a band along the way it came. The top of the picture is at the head.
- `item` is an item model, with `size` as half of its width.

| For `ribbon` | Meaning | When left out |
|---|---|---|
| `tail` | How many ticks back it reaches, from `2` to `32` | `12` |
| `tail_width` | Width of the end, as a part of the head | `0` |
| `tail_alpha` | Alpha of the end, as a part of the head | `0` |

A ribbon turns its flat side to the camera. With `fixed` or `surface` it faces the way a picture would, so `surface` makes a trail on the ground.

| For `item` | Meaning |
|---|---|
| `item` | Name of an item model, `assets/<namespace>/items/<name>.json`. It does not have to be a real item |

- An item is drawn by the game like a dropped item. `r` `g` `b` `alpha` do nothing, and `layer`, `see_through` and `soft` are errors.
- A model that changes with time stands still.
- Items cost much more than pictures. Use tens of them, not hundreds.

### layer, see_through and soft

- `add` adds the picture to what is behind it, so it only makes things brighter. Black adds nothing.
- With `add`, use `light: 15` for something that glows by itself. With `world` it gets dim in dark places.
- `see_through` particles are always blended, even with `"layer": "opaque"`.
- All of this works with and without an Iris shader pack. A shader pack applies its own colors and bloom.
- With a shader pack on, `see_through` particles are drawn as if they were right in front of you. Fog does not hide them.
- With Improved Transparency on, blended things in front of a `see_through` particle still show over it. Solid blocks do not.
- `soft` does not go together with `see_through` or `"layer": "opaque"`. It is blended when `layer` is left out.
- With a shader pack on, `soft` needs a pack that supports soft particles for ShaderFX, such as BSL quadaFork. Other packs show a hard line.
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
| `quadaParticles:follow(particle, part)` | Puts the particle at the pivot of a model part and moves it along |
| `quadaParticles:unfollow(particle)` | Lets go. The particle goes on from where it is |
| `quadaParticles:onEvent(particle, function)` | Calls the function when something happens to this particle. `nil` stops it |
| `quadaParticles:setTag(particle, tag)` | Adds a tag to clear it by |
| `quadaParticles:clear(tag)` | Removes the particles this avatar spawned, and what they made. Without a tag, all of them |
| `quadaParticles:release(particle)` | Makes it no longer belong to this avatar, so `clear` leaves it alone |
| `quadaParticles:isCustom(name)` | `true` when a pack has this particle and its file has a `quada` block |

### follow

```lua
local dust = particles:newParticle("mypack:hand_dust", player:getPos())
quadaParticles:follow(dust, models.model.RightArm.Hand)
```

- The file still moves the particle. A formula for `x` `y` `z` works around the place where it was spawned, and the part carries the result along.
- To leave a trail of dust, follow with an invisible particle (`"textures": []`) that emits the dust. The dust stays where it was made.
- While the part is hidden or not drawn, the particle waits at the last place.
- When the part jumps more than 8 blocks in a tick, the particle jumps too and draws no line or ribbon in between.
- A player outside your view is not drawn, so the particle waits at the last place. When you look back, it jumps to the part without a line.

### onEvent

```lua
quadaParticles:onEvent(ball, function(event, particle, name)
  if event == "notify" and name == "landed" then sounds:playSound("block.note_block.bell", particle:getPos()) end
end)
```

| `event` | When | `name` |
|---|---|---|
| `touch` | It touches something new | |
| `phase` | It goes to another phase | The phase |
| `notify` | A rule runs `notify` | The text in the rule |
| `remove` | It is gone | |

It tells about this one particle only, not about those it makes.

## Shared by the server

Wind, pull points, emitters that stay on and clearing come from the global shared state `quadaParticles` of FiguraFSB.
The server sets them once and everyone sees the same, also people who join later.
Without Figura there is none of this.

```
{
  wind: { x, y, z },
  forces: { name: { x, y, z, power, radius } },
  emitters: { name: { id, world, x, y, z, seed, vars: { name: number }, color: [r, g, b] } },
  clear: { n, tag }
}
```

- `wind` is the speed of the air in blocks per tick. A particle ends up near this speed, sooner with more air drag. With `friction` 1 it is not carried at all.
- A pull point adds `power` to the speed each tick, less toward the edge and nothing beyond `radius`. A `power` below 0 pushes away.
- An emitter is one particle that is kept alive. When its life ends, the next one starts. Taking it out of the list ends it, and what it made lives on.
- `id` must be a particle with a `quada` block. `world` is the dimension, such as `minecraft:overworld`. `seed`, `vars` and `color` can be left out.
- An emitter only runs for people within 128 blocks. Its name is also its tag.
- Raising `clear.n` by one removes everything with that `tag`, or everything when there is no `tag`. Emitters that are still in the list start again.
- In a Flashback replay all of this comes back, also after jumping to another time. A particle that was spawned once shows only when the replay plays through that moment.

### Bursts

A burst is played once, by the FiguraFSB signal `CUSTOM_PARTICLE` or `CUSTOM_PARTICLE_PROXY`.
The mod takes both before any avatar hears them, so everyone sees the burst once, with or without an avatar.
Without the mod the signals reach the avatars as before.

```
{
  id: "global:fire/explosion",
  pos: [x, y, z],
  key: "17",
  sub: { amount, spread: [x, y, z], vel: [x, y, z], vel_spread: [x, y, z], color: [r, g, b, a],
         gravity, lifetime, physics, power, seed, vars: { name: number }, tag }
}
```

- `id` can be a vanilla particle too. Those know nothing of `vars` and `tag`.
- Signals with the same `key` that arrive within a second are one burst.
- With a `seed` the burst looks the same on every screen.
- `amount` is at most 256. Everything in `sub` can be left out, and a field that makes no sense is taken as left out.
- Nothing arrives in the first seconds after joining, until Figura and the server know each other.
- Jumping over a burst in a Flashback replay skips it, like a vanilla particle.

## From other mods

`kr.asmbl.quadaparticles.api.Burst` plays the same bursts from Java. Call it on the render thread.

```java
Burst.of("global:fire/explosion", x, y, z).seed(7).var("big", 2).color(1, 0.4F, 0.2F, 1).play();
```

`play()` returns how many particles came out. An unknown name is logged once and gives 0.

## Errors

Errors are written to `logs/latest.log` with the file, the pack, the field and the place in the formula.
All mistakes of a file are listed at once.
A particle with a broken file keeps its last working version until the file is fixed, and so does a file in `auto`.
A field that this version does not know is an error too, so a typo never passes silently.

## Servers

The particle exists on the client only.
A server does not know the name, so the vanilla `/particle` command cannot send it. On a server the names are also left out of the suggestions of `/particle`.
