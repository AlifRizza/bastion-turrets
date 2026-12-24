# Jalur Railgun dan Hydra (Mk2, Oblivion Rail-Cannon, Harbinger Swarm Array) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans atau superpowers:subagent-driven-development (dipilih user). Langkah memakai checkbox.

**Goal:** Railgun Mk2 dengan debuff Fractured, Oblivion Rail-Cannon yang menembus tembok dan menghancurkan boss, Hydra Mk2 dengan 16 misil, dan Harbinger dengan salvo 48 misil.
**Architecture:** Fractured adalah `turret/Fracture` (pola `HuntersMark`) yang ikut dijumlahkan di `DamageBonus`. Rail-Cannon memakai `RailgunWeapon` sebagai induk dan satu fungsi trace baru yang menghitung tebal blok di garis. Hydra Mk2 memakai kelas yang sama dengan jumlah tabung dari data. Harbinger adalah tipe senjata baru yang meluncurkan `TurretRocketEntity` pelacak.
**Tech Stack:** Forge 1.20.1, GeckoLib 4, GameTest, `tools/*.py`, earshot.
**Spec:** `docs/superpowers/specs/2026-12-24-railgun-hydra-upgrades-design.md`

## Global Constraints

- 0.6.6 sudah di-commit (`3b59864`), jadi Task 2 boleh mulai begitu rencana disetujui. Tidak ada commit, versi, jar, atau push sampai user minta. Rilis yang direncanakan: 0.6.7.
- Angka persis spec §3, semuanya di JSON + `TurretStatsConfig`. Angka Railgun Mk1 dan Hydra Mk1 tidak berubah.
- `PROTOCOL` "21" → "22". Paket yang dikirim dengan `sendNear` didaftarkan di `TurretEvents.KINDS`.
- NO-VANILLA (PLAN bagian 1); kode client hanya di package `client`; efek lewat `VfxManager` supaya urutannya benar dengan Oculus dan ImmediatelyFast.
- Efek, model, dan tekstur sudah dipoles sejak versi pertama (`CLAUDE.md`). Mob tetap terlihat di dalam efek.
- Jangan `.set()` config di GameTest. Dua run Gradle tidak bersamaan. Client tidak dibuka untuk user; showcase yang menutup sendiri boleh.
- `design_weapons.py` menulis ulang semua geo: pakai `gen_some.py`, lalu `sync_bbmodel --check` dan `geo_check`.

## Review Focus

1. Garis tembus tembok melewati chunk yang tidak dimuat, blok setengah (slab), dan air: berhenti atau dihitung benar, tidak memuat chunk (`throughStopsAtUnloaded`).
2. Teman di belakang tembok yang tidak terlihat pemain: tidak terluka, juga di bawah Overwatch (`railSparesFriendsBehindWalls`).
3. Stagger pada boss yang mati, pindah dimensi, atau server ditutup di tengah stagger: tidak ada modifier kecepatan yang tertinggal.
4. World lama dengan Hydra 12 tabung dan update tag `RackSync` 16 bit: bit ke-16 tidak menjadi angka negatif (`rackSyncCarriesSixteen`).
5. 48 misil saat semua target mati di tengah salvo, turret dibongkar, atau atap rendah: tidak ada misil menggantung dan tidak error.

---

### Task 1: Bentuk kedua Mk3 (selesai, menunggu persetujuan user)

- [x] `build/design-refs/oblivion_blockout.py` → `.png` (4° diam, 32° charge); bebas dari lantai -20° sampai 60°. `harbinger_blockout.py` → `.png` (tutup, buka).
- [ ] Persetujuan user (gerbang bagian model di Task 5 saja).

### Task 2: Fractured, Railgun Mk2, Hydra Mk2 (server)

**Files:** Create `turret/Fracture.java`, `network/FractureSync.java`, `turret_weapons/{railgun_mk2,missile_launcher_mk2}.json`, `gametest/{RailgunUpgradeTests,HydraUpgradeTests}.java`. Modify `turret/DamageBonus.java`, `weapon/types/{RailgunWeapon,MissileLauncherWeapon}.java`, `projectile/TurretRocketEntity.java`, `turret/ManualControl.java`, `client/overwatch/OverwatchHud.java`, `client/render/WeaponModel.java`, `registry/BastionItems.java`, `research/ResearchTree.java`, `config/TurretStatsConfig.java`, `tools/gen_recipes.py`, lang en/id, `gametest/{NamingTests,UpgradeTests}.java`.

**Produces:**
- `Fracture.apply(LivingEntity, float bonus, int ticks)`, `Fracture.bonus(LivingEntity)` (semua sumber damage; yang `BYPASSES_INVULNERABILITY` sudah dilewati `DamageBonus`), `FractureSync(int id, int ticks)`.
- `RailgunWeapon.giant(LivingEntity)`: tag `BOSSES` atau max HP > 150. `RailgunWeapon.multiplier(LivingEntity, WeaponData)`; param `boss_multiplier`, `giant_health` (0 = tag saja, Mk1), `multiplier_step`, `multiplier_per_health`, `max_multiplier`, `fracture_bonus`, `fracture_ticks`.
- `MissileLauncherWeapon`: param `tubes` (12 / 16), `retarget_range` (10 / 16). Tabung 12–15 = baris keempat di **atas** tiap pod (12, 13 pod kiri; 14, 15 pod kanan). `ManualControl.MAX_LOCKS` = 16.

- [ ] Test gagal dulu: `fractureHurtsFromEverySource` (turret dan pukulan pemain ×1,2), `fractureAddsToTheMark` (×1,45), `fractureRefreshesNotStacks`, `fractureEndsAfterSixSeconds`, `milkKeepsTheFracture`, `mk2HitsGiantsHarder` (husk 85; Wither dan mob 200 HP tanpa tag 187, lalu 224,4), `railgunMk1KeepsItsNumbers`, `hydraMk2FiresSixteen`, `hydraMk1StaysTwelve`, `hydraMk2TakesSixteenLocks`, `hydraMk2RetargetsFarther` (target baru di 13 blok), `rackSyncCarriesSixteen`.
- [ ] Implementasi, nama "Railgun Mk1/Mk2" dan "Hydra Missile Pod Mk1/Mk2", node `augment_core_mk2`. Build + suite. Ledger.

### Task 3: Oblivion Rail-Cannon (server)

**Files:** Create `weapon/types/OblivionWeapon.java` (turunan `RailgunWeapon`), `weapon/ThroughWalls.java`, `network/RailBeamEvent.java`, `turret_weapons/oblivion.json`, `gametest/OblivionTests.java`. Modify `turret/TurretStun.java`, registry, `ResearchTree`, `TurretStatsConfig`, `gen_recipes.py` (part `oblivion_rails`, `flux_capacitor`), lang.

**Produces:**
- `ThroughWalls.trace(Level, Vec3 from, Vec3 dir, double range, double maxSolid, Predicate<Entity>)` → `Result(List<EntityHitResult> hits, List<Vec3> holes, Vec3 end)`. Tebal = panjang garis di dalam collision shape. Berhenti di chunk yang tidak dimuat dan sesudah `maxSolid` habis.
- `TurretStun.stagger(LivingEntity, int ticks, int immuneTicks, int color)`: seperti `stun` tapi berlaku untuk boss; `stun` tetap menolak boss.
- `RailBeamEvent(from, end, holes, hits)` untuk client. Param: `max_solid` 8, `execute_health` 0,25, `execute_multiplier` 2, `stagger_ticks` 50, `stagger_immune_ticks` 160, `shock_radius` 6.
- Urutan per target: hapus efek baik dan absorption → hitung Execute dari darah sebelum tembakan → damage → Fractured, stagger, gelombang kejut.

- [ ] Test gagal dulu: `multiplierGrowsWithHealth` (151, 550, 950, 5.000 → ×2,5; 2,6; 2,7; 3,71; 100.000 → ×10), `executesBelowAQuarter` (24% kena ×2, 26% tidak), `stripsBuffsAndAbsorption` (Slowness tetap), `staggersABossOnce` (50 tick, turret kedua ditolak 160 tick), `teslaStillCannotStunABoss`, `hitsEverythingInLine`, `aimsAtAGiantBehindEightBlocks`, `nineBlocksStopIt`, `ignoresAZombieBehindAWall`, `hitsThatZombieInTheLine`, `leavesTheBlocks`, `throughStopsAtUnloaded`, `railSparesFriendsBehindWalls`, `takesFourSlugsAndEnergy`, `cycleIsSixAndAHalfSeconds`, `railBeamRoundTrips`.
- [ ] Implementasi, resep dan riset seperti Mk3 lain. Build + suite. Ledger.

### Task 4: Harbinger Swarm Array (server)

**Files:** Create `weapon/types/HarbingerWeapon.java`, `turret_weapons/harbinger.json`, `gametest/HarbingerTests.java`. Modify `projectile/TurretRocketEntity.java`, `registry/{BastionWeaponTypes,BastionItems,BastionEntities}.java`, `ResearchTree`, `TurretStatsConfig`, `gen_recipes.py` (part `swarm_silo`, `swarm_guidance_core`), lang.

**Produces:**
- `HarbingerWeapon.assign(List<LivingEntity> targets, int missiles)` → target per misil: sampai 24 target, masing-masing 2 lalu dibagi rata; ada giant: ≥ 24 ke giant ber-HP terbesar.
- Entity `turret_micro_missile`: naik tegak sampai `climb` (maks 14, menyesuaikan atap, ruang minimal 5 blok), meliuk (`weave`, sudut dari nomor misil), lalu mengejar. `retarget_range` 24.
- Peluncuran 2 misil per tick selama 24 tick; 16 Missiles dibayar di misil pertama. Overwatch: 16 kunci, 3 misil per kunci.

- [ ] Test gagal dulu: `twoMissilesPerTarget` (24 target), `fewTargetsShareEvenly`, `loneGiantGetsAll`, `giantInACrowdGetsHalf`, `swarmLaunchesFortyEight`, `swarmCostsSixteen`, `missilesTurnToTheLiving`, `missilesEndWithoutTargets`, `needsFiveBlocksAbove`, `climbFollowsTheRoof`, `hitsFlyers`, `swarmSparesFriends`, `swarmOutlivesItsTurret`, `sixteenLocksThreeEach`.
- [ ] Implementasi. Build + suite. Ledger.

### Task 5: Tampilan dan suara (bagian model sesudah bentuknya disetujui)

**Files:** Create `client/{FractureEffects,OblivionEffects,SwarmEffects}.java`, showcase `OblivionShowcase`, `HarbingerShowcase`. Modify `client/{ClientPacketHandler,ClientTurret,TurretFireEffects}.java`, `client/render/{RailRenderer,WeaponModel,SmokeTrailRenderer}.java`, `client/vfx/{WeaponFx,VfxPresets}.java`, `tools/{gen_textures,cut_sfx,fit_item_display}.py`, `tools/blockout/design_weapons.py`, `sounds.json`.

- [ ] Mock-up offline siang dan malam: Fractured (dibandingkan dengan Superheated, Hunter's Mark, Static Shock), garis Rail-Cannon dengan lubang tembok, dan salvo 48 misil.
- [ ] Rail-Cannon: kapasitor berputar makin cepat, cincin menyala dari pangkal ke moncong, cakar membuka, udara tersedot, siluet giant di balik tembok; lalu garis tebal, cincin kejut, lubang cahaya, sisa plasma.
- [ ] Harbinger: tutup membuka per baris, jejak asap tipis dengan plafon sendiri (di luar batas 96 jejak yang ada), ledakan kecil. LOW: satu dari tiga jejak.
- [ ] Geo kedua Mk3 dari blockout dengan tekstur; bone `mk2_*` di geo Railgun dan Hydra (pod naik satu baris); ikon; `geo_check` 0.
- [ ] Suara `oblivion/{charge,fire,fire_tail,impact}`, `fracture/crack`, `harbinger/{open,launch,launch_tail}` lewat alur `CLAUDE.md`, diaudit; sheet `build/sfx-sheets/068_oblivion_schedule.wav` dan `069_harbinger_schedule.wav`.
- [ ] Kedua showcase dilihat tanpa mod dan dengan Oculus + ImmediatelyFast, siang dan malam.

### Task 6: Uji beban, dokumen, review

- [ ] Beban: 5 Harbinger, lalu 5 Rail-Cannon, melawan 300 zombie; target < 1 ms per tick tambahan; FPS sebelum dan sesudah.
- [ ] Dokumen: PLAN §8, TURRET_ROSTER (53), TESTING (checklist main), SOUND_SHEET, HANDOFF, changelog 0.6.7 di UPLOAD, DESCRIPTION.
- [ ] Review akhir: Opus 5.6 xhigh, dengan Review Focus dan ledger. **Semua** temuan diperbaiki, termasuk minor.
- [ ] Build + suite + suite `-PwithCompatMods`. Laporan ke user dengan gambar dan path suara.
