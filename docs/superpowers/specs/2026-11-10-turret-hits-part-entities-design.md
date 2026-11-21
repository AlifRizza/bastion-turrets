# Tembakan turret mengenai part entity (Forge multipart)

Status: draft 2026-11-10, builder check selesai, belum disetujui user. Versi: **0.5.2** (belum rilis, tidak dinaikkan).

## 1. Intent

Library Anatomy (`../Anatomy`, dipakai Xersian) memberi mob kotak tambahan yang ikut tulang: `AnatomyPartEntity extends
PartEntity<LivingEntity>` (Forge multipart, seperti bagian ender dragon). Mob pertama: `xersian:grazer`. Tujuannya: tidak ada
tembakan yang tembus bagian mob yang terlihat (kepala, leher, ekor, badan yang keluar dari kotak entity). TaCZ 1.1.8 sudah
begini (`EntityKineticBullet.MaybeMultipartEntity`). Bastion sekarang menembus part: peluru hanya mengenai kotak utama.

Sebab di Bastion: `Level.getEntities(Entity, AABB, Predicate)` versi Forge **sudah** mengembalikan part
(`getPartEntities()`, dicek di bytecode Forge 47.4.26), tetapi setiap predikat target menolaknya karena hanya menerima
`LivingEntity` (`Bullets.validTargets`/`filtered`, `LaserRifleWeapon`, `HiveDroneEntity.affects`, `canHitEntity` roket,
javelin, panah, `BroodCapsuleEntity.hits`, `ManualAim.pick`).

## 2. Goals

1. Semua senjata turret dengan titik kena bisa mengenai part entity yang induknya target sah: Gun, Machine Gun, Shotgun,
   Sniper, Sling, Railgun, Ion Rifle, Plasma Repeater, Plasma Cannon (lewat `Bullets`), Laser Rifle (`Hitscan.trace`), peluru
   Hive drone (`Hitscan.trace`), Rocket/Missile, Javelin, Brood Capsule, Arrow Launcher (proyektil).
2. Semua filter (TargetSelector `isCandidate`, `hits`, kategori ENEMY/NEUTRAL, invulnerable, pihak/controller, `canTarget`,
   `Hitscan.canHit`) dinilai pada **induk** (`PartEntity.getParent()`).
3. Satu peluru melukai satu mob sekali: dedupe dan hitungan pierce **per induk**. Dari semua kotak satu mob (kotak utama dan
   part-part-nya) yang dilewati peluru, yang paling dekat ke titik awal sinar yang kena. Antar-tick juga: `Bullet.hitIds`
   menyimpan id induk.
4. Damage, knockback, kill credit, efek (slowness MG, api, ion, plasma, glow panah) ke induk. Handler senjata
   (`Bullets.Hit.hit`, loop Laser, drone) menerima `EntityHitResult` dengan `getEntity()` = induk dan `getLocation()` = titik
   kena asli di kotak part. Contoh kenapa ini wajib: `IonRifleWeapon.zap` mengecualikan "yang kena" (`hit.getEntity()`) dari
   field-nya; kalau itu part, induknya kena field juga.
5. `TurretHitEvent`: `getTarget()` tetap induk, `getHitPos()` titik kena asli, field baru `@Nullable Entity getHitPart()`:
   part yang kena, null kalau kena kotak utama atau mob bukan multipart. Konstruktor 5-argumen lama tetap ada (mendelegasi
   dengan `hitPart = null`), jadi mod lama yang tidak membaca field itu tetap jalan. Javadoc menyebut "since 0.5.2".
6. Part entity tidak pernah jadi target bidikan: turret tetap membidik badan induk. Ini sudah begitu
   (`TargetSelector` memakai `getEntitiesOfClass(LivingEntity.class, ...)`, part bukan `LivingEntity`); dikunci dengan test.
   `ManualAim.pick` (Overwatch) yang kena part mengembalikan induk sebagai `Pick.entity` (titik = titik kena di part; mode
   ballistic = kaki induk), supaya kunci misil di sayap naga berfungsi.

## 3. Non-goals

- Splash/area (`Splash.around`, field Ion, ledakan Plasma, blast roket/javelin, Mortar, Tesla, Flamethrower, burn, kamikaze
  drone) tidak berubah: tetap `getEntitiesOfClass(LivingEntity)` pada induk, tetap tidak mem-post event.
- Bastion tidak memanggil `part.hurt(...)` dan tidak tahu Anatomy. Damage selalu `Hitscan.damage(induk, ...)`.
- Tidak ada perubahan pada pemilihan target, aim point, lead, atau GUI.
- Nested part (part dari part) tidak didukung.
- **Ender dragon tetap kebal terhadap turret (keputusan user 2026-11-10).** Badan naga `isPickable()` = false, dan karena
  `Hitscan.canHit` (termasuk cek pickable) dinilai pada induk, part naga juga ditolak. Tag `always_hurts_ender_dragons`
  tidak diubah. Hasilnya sama dengan sekarang: tidak ada tembakan turret yang mengenai naga.

## 4. Anti-goals (gagal walau "jalan")

- Satu peluru memberi dua hit (dua event, dua damage) ke mob yang sama karena melewati part dan kotak utama.
- Part dipakai untuk menghabiskan pierce: peluru pierce 1 yang melewati part + kotak utama mob A harus tetap mengenai mob B
  di belakangnya.
- Mob non-multipart berubah perilakunya, atau semua test lama yang ada (≥449) ada yang gagal.
- Performa stress turret naik berarti.

## 5. Keputusan desain

**Satu titik ubah untuk hitscan/peluru.** `Hitscan.trace(level, from, direction, range, canHit, pierce)`:
- Predikat ke `getEntities` dibungkus helper baru (lihat bawah) sehingga `canHit` diuji pada induk.
- Semua kotak yang dipotong sinar dikumpulkan dan diurutkan menurut jarak seperti sekarang, lalu **dedupe per induk**
  (yang pertama menang) **sebelum** memotong ke `pierce + 1`.
- Setiap hasil dibuat sebagai `Hitscan.Hit extends EntityHitResult` (entity = induk, location = titik di kotak yang kena,
  `@Nullable Entity part`). `Trace.end` saat pierce habis juga hasil ini.
- Predikat `Bullets.validTargets` / `Bullets.filtered` / Laser / drone **tidak diubah** (tetap `LivingEntity`-only): karena
  trace yang membungkus, Splash dan `BastionExplosion` yang memakai predikat yang sama tetap menolak part.

**Helper bersama** di `Hitscan` (nama bebas, misalnya):
- `owner(Entity e)`: `e instanceof PartEntity<?> p ? p.getParent() : e`.
- `throughParts(Predicate<Entity> canHit)`: part → `part.isPickable() && canHit.test(part.getParent())`; bukan part →
  `canHit.test(e)`.
- **Part hanya bisa kena kalau `part.isPickable()`** (seperti `EnderDragonPart` dan proyektil vanilla/TaCZ, yang memakai
  `canBeHitByProjectile`). `AnatomyPartEntity.isPickable()` sudah true selama induk hidup dan part belum hilang, jadi part
  yang sudah putus (kotak nol) dilewati.

**`Hitscan.damage`**: overload dengan titik kena mendapat parameter `@Nullable Entity part` yang diteruskan ke event;
`damage(Bullet, EntityHitResult, ...)` membaca part dari `Hitscan.Hit` (null untuk `EntityHitResult` biasa). Overload lama
tanpa part tetap ada dan mengirim null.

**Proyektil** (`TurretRocketEntity`, `JavelinMissileEntity`, `BroodCapsuleEntity`, `TurretArrowEntity`):
- `canHitEntity`/`hits`: `super.canHitEntity(entity)` tetap dinilai pada entity yang ditemui (part) — itu mengecek
  `canBeHitByProjectile` dan owner proyektil; bagian Bastion (`affects`, filter turret) dinilai pada `owner(entity)`.
- Roket: `explode(...)` dengan `direct` = induk, titik kena = `impactPoint(part, ...)` (kotak part), part ke event. Splash
  tetap dari `BastionExplosion.detonate(..., this::affects, ...)` (part ditolak oleh `affects`).
- Javelin: meledak saat menyentuh part (sekarang tembus); hanya blast, tanpa event. **Keputusan saya:** mob yang disentuh
  langsung (induk dari part atau kotak utama) dihitung jarak 0 dalam blast-nya (damage penuh), supaya ledakan di ujung
  ekor/leher tidak lebih lemah daripada di kaki. Perubahan hanya di `JavelinMissileEntity.explode` (meneruskan induk yang
  disentuh); `Splash.around` tidak berubah.
- Brood Capsule: kena kepala lewat part → damage ke induk, event dengan part, `impactPoint` di kotak part. `hits` dipakai
  langsung oleh `ProjectileUtil.getEntityHitResult` tanpa `super.canHitEntity`, jadi bungkus dengan `throughParts`: cek
  `part.isPickable()` eksplisit wajib (part Anatomy yang putus = kotak nol di mob, dan pencarian ini menggembungkan kotak
  0.3).
- Panah (`TurretArrowEntity extends Arrow`): kalau `onHitEntity` mendapat part, ganti dengan `EntityHitResult(induk,
  titik)` sebelum `super.onHitEntity` (cooldown induk dinolkan), supaya damage/knockback/glow/kill credit vanilla jalan di
  induk. Panah tetap tidak mem-post event (Anatomy melacak proyektil sendiri).

**Hive drone**: `shoot` sudah lewat `Hitscan.trace` → otomatis; teruskan part dari `Hitscan.Hit` ke `Hitscan.damage`.

**Ledakan tanpa filter** (`BastionExplosion.detonate(level, at, r, dmg, kb)` → `e -> true`, dipakai turret yang hancur):
sekarang mengenai part **dan** induk (damage ganda ke mob multipart). Filter dasar di `detonate` ditambah
`!(e instanceof PartEntity)`. Ini satu-satunya perubahan di area splash (alasan: bug damage ganda).

**Ender dragon**: lihat Non-goals. Sebuah part hanya kena kalau part itu sendiri pickable **dan** induknya lolos semua
filter, termasuk `Hitscan.canHit` (yang mengecek `isPickable()` induk). Mob Anatomy lolos (induknya mob biasa yang pickable),
naga tidak (induknya tidak pickable). Ini disengaja.

**Gun headshot** (`GunWeapon.isHeadshot`): tetap memakai kotak induk (titik kena y ≥ seperempat atas kotak induk).
Keputusan builder boleh dipertahankan; body-part mod mengurus kepala sendiri.

## 6. GameTest (wajib, ditulis RED dulu)

Mob uji tanpa entity type baru: kelas di package `gametest`, misalnya `PartedZombie extends Zombie` (type `ZOMBIE`, NoAI,
tidak disimpan) dengan satu `PartEntity` pickable kira-kira 1×1×1 yang diletakkan di luar kotak zombie (misalnya 2 blok di
samping atau di atas), `isMultipartEntity()` true, `getParts()` mengembalikan part itu sejak sebelum `addFreshEntity`
(ServerLevel mendaftarkan part saat entity masuk). Posisi part di-set ulang tiap tick relatif ke induk.

1. **Peluru lewat part**: `Bullets.fire` (pola `bulletsTakeTime`) dengan sinar yang hanya memotong part. Induk terluka;
   tepat satu `TurretHitEvent` dengan `getTarget()` = induk, `getHitPart()` = part, `getHitPos()` di kotak part.
2. **Laser lewat part**: `LaserRifleWeapon.onFire` dengan arah lewat part saja → induk terluka, satu event dengan part.
3. **Pierce per induk**: peluru pierce 1 yang melewati part lalu kotak utama mob A, lalu mob B (husk) di belakang → A satu
   event dan satu kali damage (dihitung lewat `LivingHurtEvent`), B kena.
4. **Non-multipart tidak berubah**: test event lama (`gunShotPostsTurretHitEvent`) ditambah assert `getHitPart() == null`.
5. **Turret tidak membidik part**: turret bersenjata dengan `PartedZombie` dalam jangkauan → target yang dipilih = induk.
6. **Roket kena part**: pola `rocketDirectHitPostsTurretHitEvent`, roket diarahkan ke part saja → satu event dengan part,
   target induk.
7. **Ledakan tanpa filter**: `BastionExplosion.detonate(level, at, r, dmg, 0)` di dekat `PartedZombie` → induk hanya dilukai
   sekali (satu `LivingHurtEvent`).

8. **Part tidak pickable dilewati**: part mob uji di-set tidak pickable → peluru tembus, tidak ada event.

Test untuk javelin, kapsul brood, panah, drone, dan ManualAim boleh ditambahkan kalau murah; minimal masuk checklist manual.
Pelajaran test yang berlaku: tunggu entity siap beberapa tick di chunk baru; `onEachTick` pakai ambang, bukan `==`; jangan
pernah `.set()` config di GameTest.

## 7. Performa

Perubahan per kandidat: satu `instanceof` + dedupe kecil (list ≤ beberapa entity). Ukur seperti biasa: `-Pshowcase=stress`
di spawn chunks (`src/dev/java/dev/bastion/dev/StressShowcase.java`), sebelum dan sesudah, tick time server. Batas: tidak
naik berarti (dalam variasi run-ke-run M4; bandingkan rasio, bukan ms absolut). Layar Mac terkunci = showcase tidak bisa
jalan: catat sebagai "belum diukur" dan minta user, jangan dilewati diam-diam.

## 8. Dokumen yang ikut diubah

- `docs/release/UPLOAD.md` bagian changelog 0.5.2: satu baris "turret shots hit the extra hitboxes of multipart mobs
  (Forge PartEntity) instead of passing through them". Tanpa menyebut Anatomy/Xersian (keputusan user 2026-11-01: belum rilis).
- `docs/TESTING.md` bagian "Turret hits → body parts (0.5.2)": item manual untuk grazer (kepala, leher, ekor kena; part
  putus ditembus) dan satu item "ender dragon tetap tidak dilukai turret".
- `docs/HANDOFF.md` NOW: satu paragraf.
- Javadoc `TurretHitEvent` (kelas + getter baru).

## 9. Yang diserahkan ke builder

Nama helper dan kelas uji, posisi tepat part di mob uji, apakah `Hitscan.Hit` jadi kelas bernama atau record-like,
pembagian task di rencana, tambahan test murah di bagian 6.

## 10. Untuk Anatomy (di luar repo ini)

`BastionCompat` boleh membaca `event.getHitPart()`: kalau itu `AnatomyPartEntity` dengan `getParent() == target`, pakai
`piece.part` langsung; kalau null, tetap `resolveRay`. Butuh jar Bastion 0.5.2 yang baru (jar 0.5.2 lama belum punya getter-nya).
