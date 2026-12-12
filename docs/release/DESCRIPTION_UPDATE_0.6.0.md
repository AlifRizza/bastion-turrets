# Store description: what changed since the 0.5.0 text

**Easiest (user 2026-12-12): replace the whole description.** `build/upload/0.6.0/description.curseforge.html` is the
full CurseForge text with the live pictures already in it: paste it in the editor's Source code view over everything.
The Weapons table is gone (user: no table, a few turrets and "many more"); the parts below say what changed, for Modrinth
or a by-hand edit. Part 0: the Weapons table becomes a short list of eight turrets and a "many more" line (see
`DESCRIPTION.md`).

Only these parts change; everything else (and every old image) stays as it is. Each part has the Modrinth text
(Markdown) and the CurseForge text (HTML, editor in Source code view). Full files: `DESCRIPTION.md` (Modrinth),
`DESCRIPTION.curseforge.html` (CurseForge). The 0.6.0 changelog is in `UPLOAD.md`.

Draft (2026-11-21): not built or uploaded; `mod_version` is still 0.5.2. Following the store style (user 2026-10-31),
the new turrets get no rows in the Weapons table: the upgrades get a section of their own.

## 1. New section: Turret upgrades

After the Weapons section (its last screenshot line), before "Turret bases".

Modrinth:

```markdown
## Turret upgrades

Some turrets grow with you. An **Augment Core** turns a weapon module into its next Mk at a workstation:

- **Mk2**: the same turret, stronger, with a new look, on the same base: the Sentry, Gatling, Scattergun, Incinerator, Beam Lance and Interceptor Mk2 take the module and an Augment Core Mk2 at the Module Workstation.
- **Mk3**: a new turret with a new job, on a bigger base, assembled at the Part Assembler from the Mk2, an Augment Core Mk3 and two new parts.
  - **Executioner Rifle** (from the Sentry): the finisher. Every hit on a mob under 30% health deals triple damage, bosses too.
  - **Vulcan Autocannon** (from the Gatling): a heavy rotary cannon. Big rounds that punch through armour, slower fire, spins up and runs hot.
  - **Hellstorm Flak Cannon** (from the Scattergun): explosive buckshot, twelve pellets that each blow up small where they hit, for crowds. The blasts hurt only what the turret may shoot.
  - **Blue Inferno** (from the Incinerator): blue fire that reaches farther, spreads wider and burns hotter.
  - **Laser Scythe** (from the Beam Lance): charges, then sweeps its beam across a wide front, through every mob in its path.
  - **Aegis Skyguard** (from the Interceptor, on the Fortress Turret Base): three cannon pods that each aim and fire on their own, at up to three flyers at once, or all together at one.

And a new turret for the sky: the **Interceptor Mk1** (Large Turret Base) shoots flying mobs only, phantoms, ghasts and blazes in the air, from four barrels in turn.

More turrets get their upgrades in the next updates.
```

CurseForge:

```html
<h2>Turret upgrades</h2>
<p>Some turrets grow with you. An <strong>Augment Core</strong> turns a weapon module into its next Mk at a workstation:</p>
<ul>
<li><strong>Mk2</strong>: the same turret, stronger, with a new look, on the same base: the Sentry, Gatling, Scattergun, Incinerator, Beam Lance and Interceptor Mk2 take the module and an Augment Core Mk2 at the Module Workstation.</li>
<li><strong>Mk3</strong>: a new turret with a new job, on a bigger base, assembled at the Part Assembler from the Mk2, an Augment Core Mk3 and two new parts.
<ul>
<li><strong>Executioner Rifle</strong> (from the Sentry): the finisher. Every hit on a mob under 30% health deals triple damage, bosses too.</li>
<li><strong>Vulcan Autocannon</strong> (from the Gatling): a heavy rotary cannon. Big rounds that punch through armour, slower fire, spins up and runs hot.</li>
<li><strong>Hellstorm Flak Cannon</strong> (from the Scattergun): explosive buckshot, twelve pellets that each blow up small where they hit, for crowds. The blasts hurt only what the turret may shoot.</li>
<li><strong>Blue Inferno</strong> (from the Incinerator): blue fire that reaches farther, spreads wider and burns hotter.</li>
<li><strong>Laser Scythe</strong> (from the Beam Lance): charges, then sweeps its beam across a wide front, through every mob in its path.</li>
<li><strong>Aegis Skyguard</strong> (from the Interceptor, on the Fortress Turret Base): three cannon pods that each aim and fire on their own, at up to three flyers at once, or all together at one.</li>
</ul>
</li>
</ul>
<p>And a new turret for the sky: the <strong>Interceptor Mk1</strong> (Large Turret Base) shoots flying mobs only, phantoms, ghasts and blazes in the air, from four barrels in turn.</p>
<p>More turrets get their upgrades in the next updates.</p>
```

Screenshot: a gallery image of the eighteen side by side would fit here (`-Pshowcase=upgrades` takes the shots; gallery
images go up by hand, under 850 px wide in the description).

## 2. Research: one sentence about the cores

In "Research and the Turret Codex", after its first paragraph.

Modrinth:

```markdown
The Augment Cores are researched in the Workshop tab; each turret's Codex page lists its upgrades.
```

CurseForge:

```html
<p>The Augment Cores are researched in the Workshop tab; each turret's Codex page lists its upgrades.</p>
```

## 3. Known limits: nothing to add

The Vulcan Autocannon, the Hellstorm Flak Cannon and the Interceptor Mk1 got their own sounds (2026-11-21, kitbashed from real takes and
earshot renders, `docs/SOUND_SHEET.md`), so the page needs no placeholder-sound line for 0.6.0.

## 4. Renamed turrets: change the names in the existing text

32 of the 36 turret names change in 0.6.0 (Blue Inferno, Laser Scythe, Repulsor and Repulsor Dome stay). Replace each one, in the text and in the HTML; first the full names:

- Gun Turret → Sentry Mk1
- Gun Turret Mk2 → Sentry Mk2
- Executioner → Executioner Rifle
- Machine Gun Turret → Gatling Mk1
- Machine Gun Turret Mk2 → Gatling Mk2
- Autocannon Turret → Vulcan Autocannon
- Shotgun Turret → Scattergun Mk1
- Shotgun Turret Mk2 → Scattergun Mk2
- Flak Cannon Turret → Hellstorm Flak Cannon
- Flamethrower Turret → Incinerator Mk1
- Flamethrower Turret Mk2 → Incinerator Mk2
- Laser Rifle Turret → Beam Lance Mk1
- Laser Rifle Turret Mk2 → Beam Lance Mk2
- Anti-Air Turret → Interceptor Mk1
- Anti-Air Turret Mk2 → Interceptor Mk2
- Skyguard → Aegis Skyguard
- Cobblestone Turret → Cobble Slinger
- Snowball Repeater → Snow Repeater
- Potato Shotgun → Spud Blaster
- Arrow Launcher → Volley Launcher
- Sniper Turret → Longshot
- Rocket Launcher Turret → Salvo Pod
- Ion Rifle Turret → Ion Projector
- Plasma Repeater Turret → Plasma Repeater
- Mortar Turret → Hellfire Mortar
- Railgun Turret → Railgun
- Tesla Coil Turret → Tesla Coil
- Plasma Cannon Turret → Plasma Cannon
- Missile Launcher Turret → Hydra Missile Pod
- Javelin Missile Turret → Javelin
- Brood Cannon Turret → Broodmother Cannon
- Hive Carrier Turret → Hive Carrier

Then the short forms the description uses (line numbers in `DESCRIPTION.md` as of 0.5.2):

- line 23 (Plasma Repeater row): "vents like the Machine Gun" → "vents like the Gatling"
- line 38: "The Gun, Machine Gun, Shotgun, Sniper, Ion Rifle and both plasma turrets" → "The Sentry, Gatling, Scattergun, Longshot, Ion Projector and both plasma turrets"
- line 48: "(Missile Launcher, Tesla Coil, Railgun, Mortar, Repulsor Dome and Plasma Cannon)" → "(Hydra Missile Pod, Tesla Coil, Railgun, Hellfire Mortar, Repulsor Dome and Plasma Cannon)"; "the Javelin Missile, Brood Cannon and Hive Carrier Turrets" → "the Javelin, Broodmother Cannon and Hive Carrier"
- line 69: "Mortar and Brood Cannon shots" → "Hellfire Mortar and Broodmother Cannon shots"
- line 71: "Rocket and Missile Launchers fire" → "the Salvo Pod and Hydra Missile Pod fire"; "The Missile Launcher locks" → "The Hydra Missile Pod locks"
- line 85: "(Shotgun only)" → "(Scattergun only)"; line 86: "(Rocket and Missile Launcher only)" → "(Salvo Pod and Hydra Missile Pod only)"
- line 137: "the Ion Rifle" → "the Ion Projector"

Search the text once more for Gun, Machine Gun, Shotgun, Sniper, Flamethrower, Laser Rifle, Anti-Air, Mortar, Rocket Launcher, Missile Launcher, Ion Rifle, Brood Cannon, Cobblestone, Snowball, Potato, Arrow Launcher (ammo names such as Mortar Shells, Rockets and Sniper Rounds stay).

One sentence for the update section: "32 turrets have new names in 0.6: your turrets stay, and their tooltip says what they were called."