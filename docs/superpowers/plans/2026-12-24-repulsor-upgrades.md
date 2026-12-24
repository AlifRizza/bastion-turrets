# Jalur Repulsor (Mk2, Dome sebagai Mk3, Deflector) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (native, user 2026-12-24 12:12). Langkah memakai checkbox.

**Goal:** Repulsor Mk2 yang mendorong lebih kuat dan memantulkan proyektil musuh ke penembaknya; Repulsor Dome memantulkan ke segala arah dan menjadi Mk3.
**Architecture:** `weapon/Deflector` menyimpan daftar proyektil hidup per dimensi (event join/leave), dan dipanggil dari `WeaponType.tick` milik `RepulsorWeapon` dan `RepulsorDomeWeapon`. Block entity ber-tick setelah entity, jadi lintasan tick berikutnya diperiksa sebelum proyektil bergerak. Client menerima `DeflectEvent` lewat `TurretEvents` dan menggambar di `client/DeflectEffects`.
**Tech Stack:** Forge 1.20.1, GeckoLib 4, GameTest, `tools/*.py`, earshot.
**Spec:** `docs/superpowers/specs/2026-12-24-repulsor-upgrades-design.md`

## Global Constraints

- Tidak ada commit, versi, jar, atau push sampai user minta. Rilis yang direncanakan: 0.6.4.
- Angka persis tabel spec §3.4, semuanya di JSON + `TurretStatsConfig`. Mk1 dan angka dorong Dome tidak berubah.
- `PROTOCOL` "18" → "19" (0.6.3 sudah di-commit dengan 18). Paket baru: `DeflectEvent`.
- NO-VANILLA (PLAN bagian 1); kode client hanya di package `client`; efek baru lewat `VfxManager` supaya urutannya benar dengan Oculus dan ImmediatelyFast.
- Jangan `.set()` config di GameTest. Dua run Gradle tidak bersamaan. Client tidak dibuka untuk user; showcase yang menutup sendiri boleh.
- `design_weapons.py` menulis ulang semua geo: kembalikan geo `missile_launcher` sesudahnya, lalu `sync_bbmodel --check` dan `geo_check`.

## Review Focus

1. Peluru secepat 10+ blok per tick, dan yang lahir di dalam radius (`deflectorCatchesAFastRound`).
2. Penembak mati, keluar dimensi, atau turret dibongkar saat pantulan masih terbang (`deflectedArrowOutlivesTurretAndShooter`).
3. Dua Repulsor, atau dua kubu PvP, saling memantulkan proyektil yang sama tanpa akhir (`deflectedOnlyOnce`).
4. Proyektil milik teman dan pihak ketiga di jalur pantulan (`deflectorLeavesFriendlyShotsAlone`, `deflectedArrowSparesAVillager`).
5. World lama: node riset `repulsor_dome` yang sudah dihapus, dan Dome tersimpan tanpa muatan pantul (`oldDomeResearchStillLoads`, `savedDomeStartsCharged`).

---

### Task 1: Deflector (server)

**Files:** Create `weapon/Deflector.java`, `network/DeflectEvent.java`, `gametest/DeflectorTests.java`. Modify `weapon/WeaponState.java`, `network/TurretEvents.java`, `network/BastionNetwork.java`, `config/BastionConfig.java`, `weapon/types/RepulsorDomeWeapon.java`, `turret_weapons/repulsor_dome.json`, `config/TurretStatsConfig.java`. Test mod lain: `src/dev/.../CompatModTests.java`.

**Produces:**
- `Deflector.tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats)`: isi muatan, lalu pantulkan yang terdekat dulu.
- `Deflector.entry(Vec3 from, Vec3 step, Vec3 center, double radius)` → titik masuk ke bola, `from` bila sudah di dalam, `null` bila tidak bertemu.
- `Deflector.hostile(Projectile, TurretBaseBlockEntity)`: penembaknya `LivingEntity` dan `turret.hits(owner, null)`; bukan `FishingHook`, bukan di `repulsorIgnoredProjectiles`, belum pernah dipantulkan.
- `WeaponState.deflectCharges` (float, −1 = penuh). Param: `deflect_radius`, `deflect_charges`, `deflect_recharge` (tick per muatan), `energy_per_deflect`. Tanpa `deflect_radius` = tidak memantulkan.
- `DeflectEvent(BlockPos turret, Vec3 at, int projectile, Vec3 velocity, boolean destroyed)`.

- [ ] **Probe TaCZ dulu** (`-PwithCompatMods`): di `CompatModTests`, tembakkan `EntityKineticBullet` milik husk, kosongkan owner, balik kecepatannya; husk harus terluka. Catat hasilnya di ledger. Gagal → kelas itu dihancurkan, bukan dipantulkan.
- [ ] Tulis test di `DeflectorTests` dengan Dome terisi FE, lalu lihat semuanya gagal:
  - `domeSendsAnArrowBack`: panah husk dari 12 blok; HP husk turun, armor stand di belakang Dome utuh.
  - `deflectorCatchesAFastRound`: kecepatan 10 blok/tick, tidak pernah lewat 8 blok dari pusat Dome ke sisi lain.
  - `deflectorLeavesFriendlyShotsAlone`: panah owner, panah tanpa owner, dan `TurretRocketEntity` tidak berubah arah.
  - `deflectedArrowSparesAVillager`: villager di garis balik HP penuh, husk di belakangnya terluka.
  - `domeDeflectsEightOfTen`: 10 panah serentak → 8 berbalik, FE turun tepat 1.600; satu muatan kembali dalam 2–3 tick.
  - `deflectorNeedsEnergy`: FE 0 → 0 berbalik. `switchedOffDeflectsNothing`.
  - `deflectedOnlyOnce`: dua Dome berjarak 4 blok, satu panah → total FE turun 200.
  - `shulkerBulletIsDestroyed`; `ghastFireballGoesBack` (arah menghadap penembak, sudut < 5°).
  - `deflectedArrowOutlivesTurretAndShooter`: tidak ada exception, panah tetap terbang.
  - `savedDomeStartsCharged`: simpan dan muat NBT tanpa data muatan → penuh.
- [ ] Implementasi. Arah balik: ke tengah badan penembak ≤ 64 blok, dengan koreksi gravitasi iteratif dari gravitasi dan drag yang sama dengan jenisnya (panah 0,05/0,99; lemparan 0,03/0,99; tanpa gravitasi: lurus); selain itu kecepatan × −1. Posisi dipindah ke titik masuk, owner dikosongkan, `hurtMarked` dan `hasImpulse` menyala. `AbstractHurtingProjectile`: `xPower/yPower/zPower` ikut diputar.
- [ ] Hanya target sah yang terluka: aturan target dari `ClusterBatteryWeapon.rule` (hidup terus tanpa turret) disimpan per proyektil di `WeakHashMap`; `ProjectileImpactEvent` dilewati untuk bukan target, dan `LivingAttackEvent` dibatalkan sebagai jaring kedua untuk mod yang tidak memakai event itu.
- [ ] Build + suite hijau. Ledger.

### Task 2: Repulsor Mk2, resep, riset

**Files:** Create `turret_weapons/repulsor_mk2.json`, resep dan model item lewat `tools/gen_recipes.py`. Modify `weapon/Repulsion.java`, `weapon/types/RepulsorWeapon.java`, `registry/BastionItems.java`, `research/ResearchTree.java`, `config/TurretStatsConfig.java`, lang en/id, `gametest/{TurretRepulsorTests,NamingTests,UpgradeTests,TurretStatsConfigTests}.java`.

**Produces:** `REPULSOR_TURRET_MK2` (senjata `repulsor_mk2`, type `bastion:repulsor`); param `heavy_push` (Mk1 tidak ada = mob berat diabaikan, Mk2 0,5, Dome 1; dikali `repulsorHeavyMobPush`).

- [ ] Test gagal dulu: `repulsorMk2PushesSix` (husk 6 blok jauhnya terdorong 5,5–6,5), `repulsorMk2MovesAGolem` (0,5–2 blok, HP penuh), `repulsorMk2DeflectsOneAtATime` (5 panah serentak → 1; yang datang 12 tick kemudian juga terpantul), `repulsorMk2GuardsItsBack` (panah dari belakang laras), `repulsorMk1DeflectsNothing`, `domeIsMadeFromTheMk2` (resep: Mk2 + Augment Core Mk3 + 3 part), `oldDomeResearchStillLoads` (id `repulsor_dome` di data lama → tidak ada exception, Dome terkunci sampai `augment_core_mk3`).
- [ ] Implementasi. `canTarget` dan `push` membaca `heavy_push`. Node `repulsor_dome` dihapus; Dome + `dome_core`, `dome_pylons`, `dome_mount` masuk `augment_core_mk3`; Mk2 masuk `augment_core_mk2`. `BastionItems.upgrades`: Repulsor → Mk2, Dome. Nama Mk1 "Repulsor Mk1" (tanpa baris "Formerly", seperti Salvo Pod Mk1 dan Plasma Mk1).
- [ ] Test Mk1 dan Dome yang lama tetap hijau tanpa diubah angkanya. Build + suite. Ledger.

### Task 3: Tampilan dan suara

**Files:** Create `client/DeflectEffects.java`. Modify `client/RepulsorEffects.java`, `client/ClientPacketHandler.java`, `client/vfx/{WeaponFx,VfxPresets,VfxManager}.java`, `render/BastionRenderTypes.java` bila perlu, `tools/{gen_textures,cut_sfx,gen_sounds,fit_item_display}.py`, `tools/blockout/design_weapons.py`, `sounds.json`, dev `RepulsorShowcase`.

- [ ] `RepulsorEffects.CONE` masih tetap 35°: baca `cone_angle` senjatanya, supaya gelombang Mk2 selebar 45°.
- [ ] Riak perisai: potongan bola radius pantul (±35°) di titik kena, normal ke luar, pola sel resolusi tinggi dengan tepi memudar, gelombang riak dari titik kena, 8 tick, paling banyak 32. Jejak pantulan dari lintasan proyektil di client sampai hilang (paling lama 40 tick). Garis energi emitter → titik pantul 3 tick. Emitter redup saat muatan habis.
- [ ] Mock-up offline dulu, siang dan malam; dibandingkan dengan semburan Dome, medan Ion, dan Implosion. Harus terlihat beda.
- [ ] Bone `mk2_*` di geo Repulsor: cincin deflektor dan strip pangkat; ikon; `geo_check` 0.
- [ ] Suara `repulsor/deflect_0..2` dan `deflect_tail` lewat alur `CLAUDE.md` (bahan lokal dulu, dirakit ulang di `cut_sfx.py`), audit `sfx check`, `measure`, `describe`, dan `ab`; sheet `build/sfx-sheets/065_deflector_schedule.wav`.
- [ ] Showcase `-Pshowcase=repulsor` ditambah Mk2 dan Dome yang ditembaki skeleton; dilihat tanpa mod dan dengan Oculus + ImmediatelyFast, siang dan malam.

### Task 4: Uji beban, dokumen, review

- [ ] Beban server: 10 Dome dan 200 skeleton yang menembak, dibanding tanpa Dome. Target < 1 ms per tick tambahan. FPS dicatat.
- [ ] Dokumen: PLAN §8, TURRET_ROSTER (45), TESTING (checklist main), SOUND_SHEET, HANDOFF, changelog 0.6.4 di UPLOAD (termasuk perubahan riset dan resep Dome untuk world lama), DESCRIPTION.
- [ ] Review akhir: Opus 5.6 xhigh, dengan Review Focus dan ledger. **Semua** temuan diperbaiki, termasuk minor.
- [ ] Build + suite + suite `-PwithCompatMods`. Laporan ke user dengan gambar dan path suara.
