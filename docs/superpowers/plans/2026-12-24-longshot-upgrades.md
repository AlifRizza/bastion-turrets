# Jalur Longshot (Longshot Mk2, Reaper Marksman) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans atau superpowers:subagent-driven-development (dipilih user). Langkah memakai checkbox.

**Goal:** Longshot Mk2 yang menandai target untuk turret lain, dan Reaper Marksman yang pelurunya berbelok dari target ke target.
**Architecture:** `turret/HuntersMark` menyimpan tanda per mob seperti `Superheat`; satu listener `turret/DamageBonus` menjumlahkan bonus keduanya. Tembakan pertama Reaper memakai `Bullets`; begitu kena, `weapon/Ricochet` menjalankan ruas berikutnya di server (antrian per dimensi, bukan entity) dan memberi tahu client tiap ruas lewat `TurretEvents`.
**Tech Stack:** Forge 1.20.1, GeckoLib 4, GameTest, `tools/*.py`, earshot.
**Spec:** `docs/superpowers/specs/2026-12-24-longshot-upgrades-design.md`

## Global Constraints

- Tidak ada commit, versi, jar, atau push sampai user minta. Rilis yang direncanakan: 0.6.5 (0.6.4 = `1844fe5`).
- Angka persis tabel spec §3.5, semuanya di JSON + `TurretStatsConfig`; bonus dan lama tanda di `BastionConfig` (`huntersMarkBonus` 0,25; `huntersMarkTicks` 100). Angka Mk1 tidak berubah.
- `PROTOCOL` "19" → "20". Paket baru: `MarkSync`, `RicochetLeg` (jenis `TurretEvents`).
- NO-VANILLA (PLAN bagian 1); kode client hanya di package `client`; efek lewat `VfxManager` supaya urutannya benar dengan Oculus dan ImmediatelyFast.
- Jangan `.set()` config di GameTest. Dua run Gradle tidak bersamaan. Client tidak dibuka untuk user; showcase yang menutup sendiri boleh.
- `design_weapons.py` menulis ulang semua geo: pakai `gen_some.py`, lalu `sync_bbmodel --check` dan `geo_check`.

## Review Focus

1. Target mati, pindah dimensi, atau teleport saat peluru menuju ke sana (`reaperPicksAgainWhenTheNextDies`).
2. Turret dibongkar atau modulnya diganti saat peluru masih berbelok (`reaperBulletOutlivesItsTurret`).
3. Mob multipart (Ender Dragon, mob Spore): satu peluru tidak mengenai mob yang sama lewat bagian tubuh lain (`reaperHitsAMultipartMobOnce`).
4. Dua Longshot menandai target yang sama bergantian (`twoLongshotsBoostEachOther`).
5. Bonus dari unit dan efek lanjutan: gigitan Brood Spider memakai damage mob biasa, bukan tipe turret (`markBoostsUnitsAndBurns`).

---

### Task 1: Bentuk Reaper (selesai, menunggu persetujuan user)

- [x] `build/design-refs/reaper_blockout.py` → `reaper_blockout.png`, mendatar dengan sirip tertutup dan 35° dengan sirip terbuka. Bebas dari pedestal −25° sampai 85°.
- [ ] Persetujuan user (gerbang Task 4 saja).

### Task 2: Hunter's Mark, tembus armor, Longshot Mk2 (server)

**Files:** Create `turret/HuntersMark.java`, `turret/DamageBonus.java`, `network/MarkSync.java`, `gametest/LongshotUpgradeTests.java`, `turret_weapons/sniper_mk2.json`, tag `data/bastion/tags/damage_type/turret.json`, resep dan model item lewat `tools/gen_recipes.py`. Modify `turret/Superheat.java`, `weapon/types/SniperWeapon.java`, `config/{BastionConfig,TurretStatsConfig}.java`, `network/BastionNetwork.java`, `registry/BastionItems.java`, `research/ResearchTree.java`, lang en/id, `gametest/{NamingTests,UpgradeTests}.java`.

**Produces:**
- `HuntersMark.mark(LivingEntity, GlobalPos marker)`, `HuntersMark.bonus(LivingEntity, DamageSource)` → 0 atau `huntersMarkBonus`, `HuntersMark.view(LivingEntity)` untuk sync.
- `HuntersMark.from(GlobalPos marker, BooleanSupplier hit)`: selama `hit` berjalan, tanda milik `marker` tidak memberi bonus.
- `DamageBonus.onHurt`: satu-satunya listener; `amount × (1 + Superheat.bonus(entity) + HuntersMark.bonus(entity, source))`. `Superheat.onHurt` dihapus.
- `SniperWeapon.strike(Bullet, EntityHitResult, float damage)`: tembus armor, damage, lalu tanda bila target selamat. Dipakai ulang oleh Reaper.
- Param `armor_pierce` (0,5) dan `marks` (1); Mk1 tidak punya keduanya.

- [ ] Test gagal dulu: `mk2PiercesThree` (4 husk berjajar: 36, 36, 36, 0), `survivorsAreMarked` (100 tick; yang mati tidak; kena lagi memulai ulang), `markBoostsOtherTurretsOnly` (tembakan turret lain 1,25×; penandanya, pemain, dan panah 1×), `markAddsToSuperheat` (8 stack: 1,65×), `twoLongshotsBoostEachOther`, `markBoostsUnitsAndBurns`, `armorPierceHalvesArmor` (armor 10 menerima damage seperti armor 5; tanpa armor sama), `armorIsBackAfterTheHit`, `mk1MarksNothing`, `bossCanBeMarked`, `markSyncRoundTrips`.
- [ ] Implementasi. Tembus armor: modifier sementara `MULTIPLY_TOTAL −armor_pierce` di sekitar satu hit, dilepas di `finally`, sehingga dihitung sesudah Superheated.
- [ ] Unit dikenali dari penyerang langsungnya (`HiveDroneEntity`, `BroodSpiderEntity`), sisanya dari tag `bastion:turret` berisi kesembilan tipe damage.
- [ ] Nama "Longshot Mk1" dan "Longshot Mk2"; Mk2 masuk node `augment_core_mk2`. Build + suite hijau. Ledger.

### Task 3: Reaper Marksman (server)

**Files:** Create `weapon/types/ReaperWeapon.java` (turunan `SniperWeapon`), `weapon/Ricochet.java`, `network/RicochetLeg.java`, `turret_weapons/reaper.json`, `gametest/ReaperTests.java`. Modify `registry/{BastionWeaponTypes,BastionItems}.java`, `network/TurretEvents.java`, `ResearchTree`, `TurretStatsConfig`, `tools/gen_recipes.py` (part `reaper_barrel`, `reaper_seeker_core`), lang.

**Produces:**
- `Ricochet.launch(...)` dari hit pertama; `Ricochet.next(ServerLevel, Vec3 from, Set<Integer> hit, Predicate<Entity> canHit, double radius)` → target dengan `getHealth()` terbesar yang garisnya bebas blok, atau null.
- Param: `turns` 2, `turn_radius` 12, `turn_bonus` 0,375, `turn_bonus_max` 0,75, `turn_speed_blocks` 3,5 (paling sedikit 3 tick per ruas).
- `RicochetLeg(Vec3 from, int target, Vec3 to, int ticks, int step)`.

- [ ] Test gagal dulu: `reaperHitsThreeForMoreEachTime` (40, 55, 70), `reaperPrefersTheHealthiest`, `reaperHitsALoneTargetOnce`, `reaperNeedsAClearLine` (husk di balik tembok dilewati), `reaperSparesFriends` (villager dan serigala jinak tidak dipilih dan tidak menghalangi), `reaperPicksAgainWhenTheNextDies`, `reaperFollowsAMovingTarget`, `penetratorAddsTurns` (Mk1 → 4 target, Mk3 → 6), `reaperTurnsPastItsRange`, `reaperBulletOutlivesItsTurret`, `reaperHitsAMultipartMobOnce`, `reaperMarksEveryoneItHits`, `reaperStopsAtABlock`, `ricochetLegRoundTrips`.
- [ ] Implementasi. Predikat target: `Bullets.filtered` (tanpa batas jangkauan). Posisi target dibaca ulang tiap tick; damage jatuh saat ruasnya habis, bila garis dari titik asal masih bebas.
- [ ] Siklus 60 tick: `charge_ticks` 26 + `fire_interval` 34; Mk2 26 + 30. Resep dan riset seperti Mk3 lain. Build + suite. Ledger.

### Task 4: Tampilan dan suara (sesudah bentuk Reaper disetujui)

**Files:** Create `client/MarkEffects.java`, `client/RicochetEffects.java`, showcase `LongshotShowcase`. Modify `client/ClientPacketHandler.java`, `client/vfx/{WeaponFx,VfxPresets,VfxManager}.java`, `client/render/{BastionRenderTypes,WeaponModel}.java`, `tools/{gen_textures,cut_sfx,gen_sounds,fit_item_display}.py`, `tools/blockout/design_weapons.py`, `sounds.json`.

- [ ] Mock-up offline tanda dan jejak belokan, siang dan malam, dibandingkan dengan reticle Precision Lock Sentry, kunci misil Hydra, retakan Superheated, dan busur Tesla. Harus terlihat beda.
- [ ] Tanda: empat siku + wajik, merah; dua lintasan gambar (di depan blok penuh, di balik blok redup). Paling banyak 64 terdekat.
- [ ] Peluru: jejak satu kurva mulus melewati semua titik kena, ±12 tick, makin panas tiap ruas; kilat kena berbentuk garis tajam searah peluru.
- [ ] Geo Reaper dari blockout dengan tekstur, bone `vane_0..3` membuka mengikuti charge dan menutup sesudah menembak; bone `mk2_*` di geo Longshot; ikon; `geo_check` 0.
- [ ] Suara `reaper/fire_0..1`, `fire_tail`, `turn_0..2` (nada naik), `mark` lewat alur `CLAUDE.md` (bahan `sfx/sniper_*`), diaudit; sheet `build/sfx-sheets/066_reaper_schedule.wav`.
- [ ] `-Pshowcase=longshot` dilihat tanpa mod dan dengan Oculus + ImmediatelyFast, siang dan malam, termasuk tanda di balik tembok.

### Task 5: Uji beban, dokumen, review

- [ ] Beban: 10 Reaper melawan 300 zombie dibanding tanpa turret, target < 1 ms per tick tambahan; FPS dengan 64 tanda.
- [ ] Dokumen: PLAN §8, TURRET_ROSTER (47), TESTING (checklist main), SOUND_SHEET, HANDOFF, changelog 0.6.5 di UPLOAD, DESCRIPTION.
- [ ] Review akhir: Opus 5.6 xhigh, dengan Review Focus dan ledger. **Semua** temuan diperbaiki, termasuk minor.
- [ ] Build + suite + suite `-PwithCompatMods`. Laporan ke user dengan gambar dan path suara.
