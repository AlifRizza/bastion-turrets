# Jalur Mortar (area api baru, Hellfire Mortar Mk2, Cataclysm Firestorm) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans atau superpowers:subagent-driven-development (dipilih user). Langkah memakai checkbox.

**Goal:** area api Mortar yang bundar dan halus, Mk2 dengan salvo 3 peluru, dan Cataclysm Firestorm yang melahirkan tornado api berjalan.
**Architecture:** `FirePatches` berubah dari kotak ke radius dan mendapat filter target opsional, jadi dipakai juga untuk jejak tornado. Tornado adalah `weapon/Firestorm`: antrian per dimensi di server (seperti `Implosion`), bukan entity; client menggambar dari paket awal dan paket posisi. Daya angkat ada di satu fungsi, `Repulsion.lift`.
**Tech Stack:** Forge 1.20.1, GeckoLib 4, GameTest, `tools/*.py`, earshot.
**Spec:** `docs/superpowers/specs/2026-12-24-mortar-upgrades-design.md`

## Global Constraints

- **Task 2 ke atas dimulai sesudah 0.6.5 (Longshot) di-commit.** Tidak ada commit, versi, jar, atau push sampai user minta. Rilis yang direncanakan: 0.6.6.
- Angka persis tabel spec §3.4, semuanya di JSON + `TurretStatsConfig`. Mk1: hanya bentuk areanya yang berubah (kotak 3x3 → radius 2).
- `PROTOCOL` "20" → "21".
- NO-VANILLA (PLAN bagian 1); kode client hanya di package `client`; efek lewat `VfxManager` supaya urutannya benar dengan Oculus dan ImmediatelyFast.
- Efek, model, dan tekstur sudah dipoles sejak versi pertama (`CLAUDE.md`).
- Jangan `.set()` config di GameTest. Dua run Gradle tidak bersamaan. Client tidak dibuka untuk user; showcase yang menutup sendiri boleh.
- `design_weapons.py` menulis ulang semua geo: pakai `gen_some.py`, lalu `sync_bbmodel --check` dan `geo_check`.

## Review Focus

1. Turret dibongkar saat tornado masih berjalan: tornado tetap hidup dan tetap memakai aturan target turret itu (`stormOutlivesItsTurret`).
2. Mob yang terangkat lalu mati, naik kendaraan, teleport, atau pindah dimensi (`thrownMobMayLeave`).
3. Tornado di tepi jurang, di air, dan di chunk yang tidak dimuat (`stormStaysOnTheGround`).
4. Server lama dengan `patch_size` di config turret: dibaca tanpa error, nilai lama diabaikan.
5. Dua tornado menyentuh mob yang sama: tidak saling melempar terus-menerus (`twoStormsThrowOnce`).

---

### Task 1: Bentuk Firestorm (selesai, menunggu persetujuan user)

- [x] `build/design-refs/firestorm_blockout.py` → `firestorm_blockout.png`, 50° dengan cerobong tertutup dan 72° dengan cerobong terbuka. Bebas dari lantai 45° sampai 86°.
- [ ] Persetujuan user (gerbang bagian model di Task 5 saja).

### Task 2: Area api bundar dan Mk2 (server)

**Files:** Modify `weapon/FirePatches.java`, `weapon/types/MortarWeapon.java`, `projectile/TurretRocketEntity.java`, `network/TurretImpactEvent.java`, `config/TurretStatsConfig.java`, `registry/BastionItems.java`, `research/ResearchTree.java`, `turret_weapons/mortar.json`, `tools/gen_recipes.py`, lang en/id, `gametest/{TurretMortarTests,NamingTests,UpgradeTests}.java`. Create `turret_weapons/mortar_mk2.json`, `gametest/MortarUpgradeTests.java`.

**Produces:**
- `FirePatches.Patch(float radius, int ticks, int burnTicks, float burnDamage, boolean ignites)`; param `patch_radius` menggantikan `patch_size`.
- `FirePatches.start(ServerLevel, Vec3, Patch, @Nullable Predicate<Entity> canHit)`; null = membakar siapa saja (Mk1, Mk2).
- `MortarWeapon`: param `shells` (1 / 3) dan `shell_interval` (5 tick); `spots(...)` memilih mob lain dalam 6 blok dari target, atau titik 2–3 blok di sekitarnya.

- [ ] Test gagal dulu: `patchIsRound` (husk di radius 1,8 terbakar, di pojok 1,8/1,8 tidak), `patchBurnsEveryone`, `overlappingPatchesDoNotStack`, `mk2FiresThreeShells` (ammo −3), `mk2SpreadsOverTheCrowd`, `mk2AloneTargetGetsOneDirectHit`, `mk1KeepsItsNumbers`.
- [ ] Implementasi. Pemilihan blok yang menyala ikut lingkaran. Nama "Hellfire Mortar Mk1" dan "Hellfire Mortar Mk2"; Mk2 di node `augment_core_mk2`. Build + suite. Ledger.

### Task 3: Cataclysm Firestorm (server)

**Files:** Create `weapon/types/FirestormWeapon.java` (turunan `MortarWeapon`), `weapon/Firestorm.java`, `network/StormSync.java`, `turret_weapons/firestorm.json`, `gametest/FirestormTests.java`. Modify `weapon/Repulsion.java`, `projectile/TurretRocketEntity.java`, `registry/{BastionWeaponTypes,BastionItems}.java`, `ResearchTree`, `TurretStatsConfig`, `tools/gen_recipes.py` (part `firestorm_barrel`, `firestorm_furnace`), lang.

**Produces:**
- `Repulsion.lift(LivingEntity)` → 0..1: `min(1, 1.8 / (w·w·h)) × (1 − knockback resistance)`; boss dan `repulsorHeavyMobs` 0. Penunggang + tunggangan memakai badan terbesar.
- `Firestorm.start(ServerLevel, Vec3 at, Rule, Predicate<Entity> canHit, DamageSource)`; `Rule(ticks, speed, radius, seek, pulseTicks, damage, throwHeight, FirePatches.Patch trail)`.
- `StormSync(int id, Vec3 at, int ticksLeft)`: saat lahir dan tiap 5 tick; client menghaluskan di antaranya.
- Peluru: `shell_speed` cukup untuk 56 blok (≥ 1,7 pada gravity 0,05).

- [ ] Test gagal dulu: `stormWalksToTheNearest`, `stormStopsAtAWall`, `stormClimbsOneBlock`, `stormStaysOnTheGround`, `stormEndsAfterSixSeconds`, `stormHurtsEveryHalfSecond` (Iron Golem yang jadi target: diam, 8 per 0,5 dtk), `liftFollowsSizeAndWeight` (zombie 1; horse 0,58; hoglin 0,26; golem, ravager, warden, wither 0), `lightMobsAreThrown` (naik > 4 blok, mendarat di luar radius), `heavyMobsOnlyStagger`, `thrownOnceInTwoSeconds`, `twoStormsThrowOnce`, `thrownMobMayLeave`, `stormSparesFriends` (villager, serigala jinak, pemain trusted), `stormHurtsFireproofMobs` (Blaze di tanah), `trailBurnsTargetsOnly`, `trailLightsNoBlocks`, `stormOutlivesItsTurret`, `stormSyncRoundTrips`.
- [ ] Implementasi: bergerak di permukaan tanah (raycast turun, naik paling banyak 1 blok), berbelok menyusur tembok. Resep dan riset seperti Mk3 lain. Build + suite. Ledger.

### Task 4: Tampilan area api (semua Mortar)

**Files:** Rewrite `client/MortarEffects.java`. Modify `client/vfx/{VfxPresets,VfxManager}.java`, `client/render/BastionRenderTypes.java`, `tools/gen_textures.py`. Hapus `fire_sheet.png` bila tidak ada pemakai lain.

- [ ] Mock-up offline siang dan malam: radius 2 dan 3, saat menjalar, menyala, dan padam. Dibandingkan dengan Static Field, plasma pool, shrapnel, dan ledakan roket; harus terlihat beda.
- [ ] Lembar animasi api bergulung dan tanah retak membara beresolusi tinggi, tepi halus, tanpa garis potong di tanah dan tembok (perbaikan yang sama dengan `BlastWaves`).
- [ ] Batas nyala = radius yang membakar. Plafon area api naik untuk 5 Firestorm (sekarang 48), yang terjauh dibuang dulu. LOW: separuh lapisan.

### Task 5: Tampilan dan suara Firestorm (bagian model sesudah bentuknya disetujui)

**Files:** Create `client/FirestormEffects.java`, showcase `FirestormShowcase`. Modify `client/ClientPacketHandler.java`, `client/vfx/WeaponFx.java`, `client/render/WeaponModel.java`, `tools/{cut_sfx,gen_sounds,fit_item_display}.py`, `tools/blockout/design_weapons.py`, `sounds.json`.

- [ ] Mock-up offline tornado siang dan malam: corong ±8 blok, pita api memilin, inti kuning-putih, mahkota asap, rok debu sewarna blok; meliuk mengikuti arah jalan. Dibandingkan dengan Supernova dan Blue Inferno.
- [ ] Geo Firestorm dari blockout dengan tekstur; `flap_l/r` membuka dan tungku menyala saat mengisi, laras mundur saat menembak. Bone `mk2_*` di geo Mortar; ikon; `geo_check` 0.
- [ ] Suara `firestorm/fire`, `fire_tail`, `roar` (loop yang mengikuti tornado), `throw` lewat alur `CLAUDE.md`, diaudit; sheet `build/sfx-sheets/067_firestorm_schedule.wav`.
- [ ] `-Pshowcase=firestorm` dilihat tanpa mod dan dengan Oculus + ImmediatelyFast, siang dan malam.

### Task 6: Uji beban, dokumen, review

- [ ] Beban: 5 Firestorm melawan 300 zombie, target < 1 ms per tick tambahan; FPS dengan 10 Mortar Mk2 dan 5 Firestorm.
- [ ] Dokumen: PLAN §8, TURRET_ROSTER (49), TESTING (checklist main), SOUND_SHEET, HANDOFF, changelog 0.6.6 di UPLOAD, DESCRIPTION.
- [ ] Review akhir: Opus 5.6 xhigh, dengan Review Focus dan ledger. **Semua** temuan diperbaiki, termasuk minor.
- [ ] Build + suite + suite `-PwithCompatMods`. Laporan ke user dengan gambar dan path suara.
