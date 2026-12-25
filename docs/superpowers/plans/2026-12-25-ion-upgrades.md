# Jalur Ion (Mk2, Phased Ion Resonator) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (native, seperti batch sebelumnya; user sedang tidur dan minta langsung dikerjakan). Langkah memakai checkbox.

**Goal:** Ion Projector Mk2 dengan medan yang melompat sekali, dan Phased Ion Resonator yang mengikat sampai 8 musuh dalam satu jaring dengan damage bersama, Web Zone, dan ledakan resonansi.
**Architecture:** Mk2 memakai `IonRifleWeapon` yang sama; lompatannya dinyalakan param `field_jumps`. Jaring Mk3 adalah `weapon/IonWebs` (pola `StaticFields`/`Meltdown`: daftar per dimensi, tick server) yang mendengar `LivingDamageEvent` dan membagi damage di akhir tick. Client menggambar benang dari id entity, jadi tidak ada sync per tick.
**Tech Stack:** Forge 1.20.1, GeckoLib 4, GameTest, `tools/*.py`, earshot.
**Spec:** `docs/superpowers/specs/2026-12-25-ion-upgrades-design.md`

## Global Constraints

- Kode dimulai sesudah 0.6.7 di-commit. Ion tidak di-commit, tidak menaikkan versi, tidak ada jar atau push sampai user minta. Rilis yang direncanakan: 0.6.8.
- Angka persis spec §3, semuanya di JSON + `TurretStatsConfig`. Angka Ion Mk1 tidak berubah.
- `PROTOCOL` naik satu. Paket yang dikirim dengan `sendNear` didaftarkan di `TurretEvents.KINDS`.
- NO-VANILLA (PLAN bagian 1); kode client hanya di package `client`; efek lewat `VfxManager` dan `SoftBeam`.
- Efek, model, dan tekstur sudah dipoles sejak versi pertama. Mob tetap terlihat di dalam jaring.
- Jangan `.set()` config di GameTest. Dua run Gradle tidak bersamaan. Client tidak dibuka untuk user; showcase yang menutup sendiri boleh.
- Frame uji dihapus begitu selesai dilihat.

## Review Focus

1. Pukulan pemain ke musuh terikat: bagian damage tidak memakan jeda kebal vanilla (`playersBlowStillLandsOnTiedFoes`).
2. Musuh terikat pindah dimensi, unload, atau server ditutup: tidak ada modifier kecepatan atau referensi tertinggal (`webLetsGoOfTheRemoved`).
3. Kematian di tengah pembagian damage (bagian yang membunuh, lalu meledak, lalu membunuh lagi): tidak ada ConcurrentModificationException dan tiap musuh meledak sekali (`everyTiedFoeBlowsUpOnce`).
4. `/kill` dan void: tidak dibagi (`voidDamageIsNotShared`).
5. Turret dibongkar atau diganti di tengah jaring: jaring tetap selesai tanpa error (`webOutlivesItsTurret`).

---

### Task 1: Bentuk Resonator

- [ ] `build/design-refs/resonator_blockout.py` → `.png` (diam, mengisi). Bebas dari alas saat pilar berputar. Dipilih sendiri; user menilai besok.

### Task 2: Ion Projector Mk2 (server)

**Files:** Create `turret_weapons/ion_rifle_mk2.json`, `gametest/IonUpgradeTests.java`. Modify `weapon/types/IonRifleWeapon.java`, `registry/BastionItems.java`, `research/ResearchTree.java`, `config/TurretStatsConfig.java`, `tools/gen_recipes.py`, lang en/id, `gametest/NamingTests.java`.

**Produces:** `IonRifleWeapon.Field(radius, damage, color, ticks, jumps)`; param `field_jumps` (0 / 1), `jump_delay` 4. Lompatan menunggu di antrean per dimensi dan memakai `IonField` yang sama.

- [ ] Test gagal dulu: `mk2HitsHarderAndWider` (11, dan 7 di 3,5 blok), `fieldJumpsOnceToNewFoes`, `jumpSparesThoseAlreadyHit`, `noJumpWithoutNewFoes`, `jumpSparesFriends`, `ionMk1KeepsItsNumbers`.
- [ ] Implementasi, nama, resep, riset. Build + suite. Ledger.

### Task 3: Phased Ion Resonator (server)

**Files:** Create `weapon/types/IonResonatorWeapon.java`, `weapon/IonWebs.java`, `network/{IonWebEvent,ResonanceBurst}.java`, `turret_weapons/ion_resonator.json`, `gametest/IonResonatorTests.java`. Modify registry, `ResearchTree`, `TurretStatsConfig`, `gen_recipes.py` (part `resonance_pillars`, `ion_sphere`), `parts.json`, lang, damage type `turret_resonance` (menembus armor).

**Produces:**
- `IonWebs.tie(ServerLevel, List<LivingEntity> members, Rule, Predicate<Entity> canHit, DamageSource)`; `IonWebs.tied(LivingEntity)`; `IonWebs.Rule(ticks, share, zoneDamage, zoneInterval, slow, blastDamage, blastRadius, stunTicks, chainInterval, threadReach, color)`.
- `IonWebs.inside(Vec3 point, List<Vec3> nodes, double reach)` → di dalam bidang jaring (hull horizontal) atau dekat benang, dengan toleransi tinggi 2 blok.
- `IonWebEvent(webId, memberIds, ticks, color)` (anggota pertama = target utama), `ResonanceBurst(webId, memberId, at, radius, color)`.

- [ ] Test gagal dulu: `mainAndLinkedDamage` (28; 16), `linksAtMostSeven`, `linksThroughWalls`, `mainMustBeSeen`, `tiedFoesShareForty` (10 → 4), `shareIgnoresArmor`, `shareIsNotSharedAgain`, `blastOnAllDoesNotCompound`, `voidDamageIsNotShared`, `playersBlowStillLandsOnTiedFoes`, `tiedFoesAreSlowed`, `zoneHurtsPassersBy` (4 per 10 tick, yang di luar tidak), `deadOneBlowsUpAlone`, `restBlowUpAfterFourSeconds` (beruntun), `everyTiedFoeBlowsUpOnce`, `blastStunsButNotBosses`, `webSparesFriends`, `oneWebPerFoe`, `prefersTheUntied`, `webLetsGoOfTheRemoved`, `webOutlivesItsTurret`, `resonatorTakesEnergy`, `ionWebRoundTrips`.
- [ ] Implementasi, resep dan riset seperti Mk3 lain. Build + suite. Ledger.

### Task 4: Tampilan dan suara

**Files:** Create `client/IonWebEffects.java`, showcase `IonWebShowcase`. Modify `client/{IonEffects,ClientPacketHandler,TurretFireEffects,ClientTurret}.java`, `client/vfx/{WeaponFx,VfxPresets}.java`, `client/render/WeaponModel.java`, `tools/{gen_textures,cut_sfx,fit_item_display}.py`, `tools/blockout/design_weapons.py`, `sounds.json`.

- [ ] Benang gelombang berdiri, selaput Web Zone, getaran yang merapat, ledakan orbit; dibandingkan di game dengan Tesla, Fractured, dan Repulsor, siang dan malam.
- [ ] Geo Resonator dari blockout dengan tekstur; bone `mk2_*` di geo Ion; ikon; `geo_check` 0; `sync_bbmodel --check`.
- [ ] Suara `ion_resonator/{charge,fire,fire_tail,web,burst}`, `ion/jump`, diaudit; sheet `build/sfx-sheets/070_resonator_schedule.wav`.
- [ ] Showcase tanpa mod dan dengan Oculus + ImmediatelyFast.

### Task 5: Uji beban, dokumen, review

- [ ] Beban: 10 Resonator dan 20 Ion Mk2 melawan 300 zombie; target < 1 ms per tick tambahan; FPS sebelum dan sesudah.
- [ ] Dokumen: PLAN §8, TURRET_ROSTER (55), TESTING, SOUND_SHEET, HANDOFF, changelog 0.6.8 di UPLOAD, DESCRIPTION.
- [ ] Review akhir: Opus 5.6 xhigh, dengan Review Focus dan ledger. **Semua** temuan diperbaiki, termasuk minor.
- [ ] Build + suite + suite `-PwithCompatMods`. Laporan ke user dengan gambar dan path suara.
