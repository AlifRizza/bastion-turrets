# Tembakan turret mengenai part entity — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Semua senjata turret dengan titik kena mengenai part entity Forge (`PartEntity`) yang induknya target sah, satu hit per induk, dan `TurretHitEvent` memberi tahu part mana yang kena.

**Architecture:** Satu helper di `Hitscan` (`owner`, `throughParts`) menilai filter pada induk; `Hitscan.trace` memakainya, mendedupe per induk sebelum pierce, dan mengembalikan `Hitscan.Hit` (entity = induk, titik asli, part). Proyektil dan `ManualAim` memakai helper yang sama. Predikat target lama (`LivingEntity`-only) tidak diubah, jadi Splash tetap menolak part.

**Tech Stack:** Forge 1.20.1 (47.4.26), Java 17, Forge GameTest.

**Spec:** `docs/superpowers/specs/2026-11-10-turret-hits-part-entities-design.md`

## Global Constraints

- Versi tetap **0.5.2** (`gradle.properties` `mod_version=0.5.2`), tidak dinaikkan.
- `TurretHitEvent`: konstruktor 5-argumen lama tetap ada; getter baru `@Nullable Entity getHitPart()`, javadoc "since 0.5.2".
- Part hanya kena kalau `part.isPickable()` **dan** induk lolos seluruh predikat (termasuk `Hitscan.canHit` pada induk). Ender dragon tetap kebal (keputusan user 2026-11-10).
- Damage, efek, knockback, kill credit selalu ke induk; Bastion tidak pernah memanggil `part.hurt`.
- Splash/area tidak berubah, kecuali: `BastionExplosion.detonate` menolak `PartEntity`, dan Javelin memberi mob yang disentuh damage penuh (jarak 0).
- PLAN §1 NO-VANILLA dan §9 berlaku. GameTest: jangan `.set()` config; `onEachTick` pakai ambang; tunggu beberapa tick setelah spawn di chunk baru.
- Changelog/TESTING tidak menyebut Anatomy/Xersian.
- Commit hanya kalau user minta (langkah commit di bawah = "siapkan, tunggu izin").

## Review Focus

1. Peluru Shotgun (8 pelet) ke mob multipart: knockback dijumlah per **induk** (`pelletsPerTarget` dikunci `hit.getEntity()` = induk). Dicek di Task 1 lewat test `shotgunPelletsOnPartsPushTheParentOnce`.
2. Ion Rifle kena part: field tidak mengenai induk lagi (`zap` mengecualikan `hit.getEntity()`). Test `ionBoltOnPartSparesTheParentFromItsField` di Task 1.
3. Part yang sudah ditandai tidak pickable (part Anatomy putus) di depan kotak utama: peluru tembus ke kotak utama, event `getHitPart() == null`. Test `unpickablePartIsPassedThrough` di Task 1.
4. Bullet dari tick sebelumnya sudah mengenai induk lewat part: tick berikutnya kotak utama induk yang sama tidak kena lagi (`hitIds` menyimpan id induk). Dicakup `pierceCountsEachParentOnce` (bullet speed 1, part dan kotak utama di tick berbeda).
5. Kunci misil Overwatch di part: `ManualAim.pick` mengembalikan induk. Test `manualPickOnPartReturnsTheParent` di Task 2.

---

### Task 0: Ukur performa dasar (sebelum mengubah kode)

- [ ] **Step 1:** Cek layar tidak terkunci: `ioreg -r -k IOConsoleUsers -d 1 | grep CGSSessionScreenIsLocked` (harus kosong/No). Terkunci → catat "baseline belum diukur" dan lanjut; minta user nanti.
- [ ] **Step 2:** `caffeinate -dimsu &` lalu `./gradlew devClasses runClient --offline -Pshowcase=stress -PstressCount=200 -PshowcaseWorld=showcase_fx -PnoDevMods`. Catat tiga baris `[stress]` (empty / idle / combat MSPT). Ulang sekali; simpan keduanya di ledger `.superpowers/sdd/2026-11-10-part-entities/progress.md`.

### Task 1: Inti — `Hitscan` lewat part, event dengan part, mob uji

**Files:**
- Modify: `src/main/java/dev/bastion/api/TurretHitEvent.java`
- Modify: `src/main/java/dev/bastion/weapon/Hitscan.java`
- Create: `src/main/java/dev/bastion/gametest/PartedZombie.java`
- Create: `src/main/java/dev/bastion/gametest/PartEntityTests.java` (`@GameTestHolder(Bastion.MOD_ID)`, `@PrefixGameTestTemplate(false)`, template `"arena"`, pola dan konstanta `BASE (2,2,3)` / `FAR (9,2,3)` seperti `TurretCombatTests`)
- Modify: `src/main/java/dev/bastion/gametest/TurretCombatTests.java` (assert tambahan di `gunShotPostsTurretHitEvent`)

**Interfaces:**
- Produces:
  - `TurretHitEvent(Entity target, Vec3 hitPos, Vec3 direction, @Nullable ResourceLocation weapon, DamageSource source, @Nullable Entity hitPart)`; konstruktor lama 5-arg → `hitPart = null`; `@Nullable Entity getHitPart()`.
  - `Hitscan.owner(Entity e) -> Entity` (`PartEntity` → `getParent()`, lainnya → `e`).
  - `Hitscan.throughParts(Predicate<Entity> canHit) -> Predicate<Entity>` (part → `part.isPickable() && canHit.test(part.getParent())`; lainnya → `canHit.test(e)`).
  - `public static final class Hitscan.Hit extends EntityHitResult` dengan `@Nullable public final Entity part`; `Hitscan.part(EntityHitResult hit) -> @Nullable Entity` (null kalau bukan `Hit`).
  - `Hitscan.damage(Entity target, DamageSource source, float amount, Vec3 hitPos, Vec3 direction, @Nullable ResourceLocation weapon, @Nullable Entity part) -> boolean`; overload 6-arg lama mendelegasi dengan `part = null`; `damage(Bullet, EntityHitResult, source, amount)` meneruskan `part(hit)`.
  - `PartedZombie(ServerLevel level, Vec3 offset)`: `Zombie` (type `ZOMBIE`), satu `PartedZombie.Piece extends PartEntity<PartedZombie>` 1×1×1 yang kakinya di `position().add(offset)` (diperbarui di `tick()` dan saat `setPos`), `isMultipartEntity()` true, `getParts()` = `{piece}` sejak konstruktor, `shouldBeSaved()` false, `piece.pickable` (boolean, default true) dibaca oleh `Piece.isPickable()`. Helper statis `PartedZombie.spawn(GameTestHelper helper, BlockPos at, Vec3 offset) -> PartedZombie` (NoAI, `moveTo` pusat blok, `addFreshEntity`).

- [ ] **Step 1: Tulis test RED di `PartEntityTests`** (semua menembak lewat `Bullets.fire` dengan `FireContext` seperti `TurretCombatTests.bulletsTakeTime`, turret Gun tanpa amunisi lalu `disarm`, listener `TurretHitEvent` + `LivingHurtEvent` dengan `EventPriority.LOWEST`, unregister di akhir):
  - `bulletThroughPartHitsTheParent`: mob `PartedZombie.spawn(helper, FAR, new Vec3(0, 0, 2))`, arah dari muzzle ke pusat kotak part. Assert: induk HP < max; tepat 1 event untuk induk; `getTarget() == zombie`; `getHitPart() == zombie.piece`; `piece.getBoundingBox().inflate(0.2).contains(getHitPos())`.
  - `pierceCountsEachParentOnce`: zombie A di `FAR` dengan offset `(-1.5, 0, 0)` (part di antara turret dan A), husk B di `FAR.east(3)`; satu bullet speed 1, pierce 1, sejajar +x setinggi pusat part. Assert: A tepat 1 `LivingHurtEvent` dan 1 event (dengan part); B terluka (pierce tidak habis oleh part).
  - `unpickablePartIsPassedThrough`: seperti pierce test tapi `piece.pickable = false`, tanpa husk. Assert: A kena 1×, event `getHitPart() == null`, titik kena di kotak utama A.
  - `shotgunPelletsOnPartsPushTheParentOnce`: turret Shotgun bersenjata (item `SHOTGUN_TURRET` + amunisinya, pola `gunTurret`), zombie offset `(-1.5, 0, 0)` di `FAR`, NoAI. Setelah tembakan pertama (event pertama tercatat): semua `TurretHitEvent` tembakan itu punya `getTarget() == zombie`, dan zombie terdorong menjauh (`getDeltaMovement().x > 0` atau posisi x naik). Tanpa dedupe per induk test ini tetap lolos, jadi fungsinya menjaga regresi knockback per induk, bukan RED.
  - `ionBoltOnPartSparesTheParentFromItsField`: `IonRifleWeapon.bolt(level, 5, field radius 3 / damage 4, Bullets.filtered(...), source)` ditembakkan lewat `Bullets.fire` ke part (offset `(0,0,2)`). Assert: induk tepat 1 `LivingHurtEvent` (bolt saja, bukan field).
  - `turretAimsAtTheParentAndHitsThePart`: turret Gun bersenjata (`gunTurret(helper, 10)`), zombie offset `(-1.5, 0, 0)`. Pada tick 60: `turret.target() == zombie`, ada event dengan `getHitPart() == zombie.piece`.
  - Di `TurretCombatTests.gunShotPostsTurretHitEvent` tambah `helper.assertTrue(hit.getHitPart() == null, "a plain husk reported a part")`.
- [ ] **Step 2:** `./gradlew runGameTestServer --offline 2>&1 | tail -40`. Expected: compile error (`getHitPart`, `PartedZombie`) → buat dulu `PartedZombie` dan getter kosong (return null) supaya compile, lalu jalankan lagi: test baru FAIL (peluru tembus part), test lama PASS.
- [ ] **Step 3: Implementasi** di `TurretHitEvent` dan `Hitscan` sesuai Interfaces. `trace`: predikat ke `getEntities` = `throughParts(canHit)`; setiap kotak yang dipotong → `new Hit(owner(e), titik, e instanceof PartEntity ? e : null)`; urutkan menurut jarak; buang hasil yang induknya sudah muncul (yang pertama menang); baru potong ke `pierce + 1`. Javadoc `Trace` dan `canHit` menyebut part.
- [ ] **Step 4:** Jalankan GameTest lagi. Expected: semua PASS (jumlah lama + 6 baru), `./gradlew build --offline` lolos.
- [ ] **Step 5:** Siapkan commit (jangan commit tanpa izin user): `git add` file di atas.

### Task 2: Laser, drone, bidikan manual

**Files:**
- Modify: `src/main/java/dev/bastion/weapon/types/LaserRifleWeapon.java:58-60` (teruskan `Hitscan.part(hit)` ke `Hitscan.damage` 7-arg)
- Modify: `src/main/java/dev/bastion/unit/HiveDroneEntity.java:326-328` (sama)
- Modify: `src/main/java/dev/bastion/weapon/ManualAim.java:40-43` (predikat dibungkus `Hitscan.throughParts`, `Pick.entity` = `Hitscan.owner(hit.getEntity())`, ballistic = `owner.position()`)
- Test: `src/main/java/dev/bastion/gametest/PartEntityTests.java`

**Interfaces:**
- Consumes: `Hitscan.owner`, `Hitscan.throughParts`, `Hitscan.part`, `Hitscan.damage(..., part)` dari Task 1; `PartedZombie.spawn`.

- [ ] **Step 1: Test RED:**
  - `laserThroughPartHitsTheParent`: pola `TurretLaserTests.laser(helper, 3)` (turret laser bersenjata), zombie offset `(-1.5, 0, 0)` di `FAR`. Tick 150: induk terluka, ≥1 event, setiap event untuk induk punya `getHitPart() == zombie.piece` atau titik di kotak utama, dan **tidak ada dua event untuk induk dari satu tembakan** (hitung event per `getSource()` instance: maksimal 1 per source).
  - `manualPickOnPartReturnsTheParent`: `ManualAim.pick(viewer, from, to, false)` dengan `viewer` = armor stand atau husk lain di BASE, sinar lewat part saja (offset `(0,0,2)`). Assert `pick.entity() == zombie` dan titik di kotak part; `ballistic = true` → `pick.point().equals(zombie.position())`.
  - `droneBulletThroughPartHitsTheParent` (murah kalau `HiveTests` punya pembuat drone; kalau tidak, lewati dan masuk checklist).
- [ ] **Step 2:** Jalankan GameTest → test baru FAIL.
- [ ] **Step 3:** Ubah tiga file sesuai daftar Files.
- [ ] **Step 4:** GameTest semua PASS; `./gradlew build --offline` lolos.
- [ ] **Step 5:** Siapkan commit (tunggu izin).

### Task 3: Proyektil dan ledakan

**Files:**
- Modify: `src/main/java/dev/bastion/projectile/TurretRocketEntity.java` (`canHitEntity` → `super.canHitEntity(entity) && Hitscan.throughParts(this::affects).test(entity)`; di `tick` entity yang ditemui `met`: `explode(impactPoint(met, position(), motion), Hitscan.owner(met), met instanceof PartEntity ? met : null, normal)`; `explode` dapat parameter `@Nullable Entity part` → `Hitscan.damage` 7-arg)
- Modify: `src/main/java/dev/bastion/projectile/JavelinMissileEntity.java` (`canHitEntity` sama; `explode(Vec3 at, @Nullable Entity touched)`: kalau `touched` = `owner` yang lolos `affects` → `Hitscan.damage(touched, source, damage)` penuh dan `Splash.around(..., except = touched)`; ujung penerbangan → `touched = null`)
- Modify: `src/main/java/dev/bastion/projectile/BroodCapsuleEntity.java:147-150` (`ProjectileUtil.getEntityHitResult(..., Hitscan.throughParts(this::hits))`; damage ke `owner`, `impactPoint` di kotak yang ditemui, part ke event)
- Modify: `src/main/java/dev/bastion/projectile/TurretArrowEntity.java:100-119` (aturan sekarang pindah ke `private boolean valid(Entity e)`; `canHitEntity` = `super.canHitEntity(entity) && Hitscan.throughParts(this::valid).test(entity)`; `onHitEntity`: part → `hit = new EntityHitResult(part.getParent(), hit.getLocation())` sebelum logika yang ada)
- Modify: `src/main/java/dev/bastion/damage/BastionExplosion.java:43-44` (filter dasar + `!(e instanceof PartEntity)`)
- Test: `src/main/java/dev/bastion/gametest/PartEntityTests.java`

**Interfaces:**
- Consumes: semua helper Task 1; konstruktor roket uji seperti `TurretCombatTests.rocketDirectHitPostsTurretHitEvent` (`new TurretRocketEntity(level, helper.absolutePos(BASE), 4, 2, 2, 0, 60)`, tanpa turret → menyerang hostile).

- [ ] **Step 1: Test RED:**
  - `rocketOnPartHitsTheParent`: zombie offset `(-1.5, 0, 0)`, roket dari 3 blok di depan part, arah +x setinggi pusat part. Tick 40: tepat 1 event untuk induk, `getHitPart() == piece`, `getHitPos()` di `piece.getBoundingBox().inflate(0.35)`.
  - `blastHurtsAMultipartMobOnce`: `BastionExplosion.detonate(level, zombie.position().add(1, 0.5, 0), 3, 5, 0)` dengan offset `(1,0,0)` (part di dalam radius). Assert: tepat 1 `LivingHurtEvent` untuk induk.
  - `arrowOnPartHitsTheParent` (murah kalau `EarlyTurretTests` punya cara membuat `TurretArrowEntity` dengan turret; kalau tidak, checklist).
- [ ] **Step 2:** GameTest → test baru FAIL.
- [ ] **Step 3:** Ubah file sesuai daftar.
- [ ] **Step 4:** GameTest semua PASS; `./gradlew build --offline` lolos.
- [ ] **Step 5:** Siapkan commit (tunggu izin).

### Task 4: Ukur ulang, dokumen, review akhir

**Files:**
- Modify: `docs/release/UPLOAD.md` (changelog 0.5.2: "Turret shots hit the extra hitboxes of multipart mobs (Forge PartEntity) instead of passing through them.")
- Modify: `docs/TESTING.md` bagian "Turret hits → body parts (0.5.2)"
- Modify: `docs/HANDOFF.md` (paragraf NOW)

- [ ] **Step 1:** Ulang pengukuran Task 0 dua kali dengan perintah yang sama. Combat MSPT tidak naik lebih dari variasi antar-run baseline. Catat di ledger.
- [ ] **Step 2:** Tulis tiga dokumen. TESTING item: grazer kena di kepala/leher/ekor oleh Gun, MG, Laser, Railgun, Ion, Plasma, roket, javelin, kapsul, panah, drone; part putus ditembus; mob biasa tidak berubah; ender dragon tetap tidak dilukai turret.
- [ ] **Step 3:** `./gradlew build --offline` dan `./gradlew runGameTestServer --offline` lolos; catat jumlah test.
- [ ] **Step 4:** Review akhir oleh subagent baru: model **Opus 5.5, effort xhigh** (bukan Fable), atas diff penuh + spec. Perbaiki Important; minor dicatat di ledger.
- [ ] **Step 5:** Laporan ke user: versi 0.5.2, bentuk `TurretHitEvent` baru, checklist test di game, angka performa. Ingatkan prompt Xersian (BastionCompat membaca `getHitPart()`). Commit hanya kalau diminta.
