# Sound Sheet: Bastion Turrets

Semua SFX di mod (92 sound event, termasuk 8 milik Ion Rifle dan Plasma, 4 milik Turret Control Hub, 6 milik turret early game, 6 milik Javelin Missile, 7 milik Brood Cannon, 4 milik Hive Carrier dan 1 milik Turret Codex). Untuk tiap SFX: **kata kunci** untuk mencari di situs SFX gratis, dan **prompt** untuk AI generator suara. Semua yang ada sekarang masih placeholder hasil sintesis (`tools/gen_sounds.py`).

## Mulai dari sini

1. Ganti **8 SFX P1** dulu. Itu yang terdengar terus setiap main (tabel di bawah).
2. Lewati baris **Lewati**: terdaftar tapi tidak pernah diputar di game.
3. Taruh file baru di `src/main/resources/assets/bastion/sounds/` + path yang tertulis (nama file sama persis), lalu jalankan game. Tidak perlu ubah kode selama jumlah varian sama.
4. `tools/gen_sounds.py` sekarang hanya menulis file yang belum ada, jadi SFX yang sudah diganti aman. `--force` menimpa semuanya dengan placeholder.

## Syarat file (wajib)

- **OGG Vorbis, mono.** Minecraft hanya memberi arah dan jarak (suara 3D) ke file mono; file stereo terdengar dari mana-mana.
- 44,1 atau 48 kHz. Tanpa jeda hening di awal (maksimal ~5 ms). Puncak sekitar -1 dBFS; volume antar-SFX dibuat seimbang.
- **Varian**: kalau tertulis 3 varian, buat 3 file berbeda (`fire_0.ogg`, `fire_1.ogg`, `fire_2.ogg`). Game memilih acak dan menggeser pitch ±8%.
- **Loop**: harus menyambung mulus (awal dan akhir cocok). Di ElevenLabs nyalakan opsi loop; kalau tidak ada, potong di zero-crossing dan crossfade.
- **Versi jauh (`_tail`)**: diputar untuk pemain di atas 32 blok. Isinya versi teredam + gema, bukan suara dekat yang dikecilkan.

## Sumber gratis

| Situs | Lisensi | Catatan |
|---|---|---|
| [Freesound](https://freesound.org) | campur: filter **Creative Commons 0** | CC0 tanpa kredit; CC-BY wajib kredit; hindari NonCommercial |
| [Kenney](https://kenney.nl/assets/category:Audio) | CC0 | paket Sci-fi Sounds, Impact Sounds |
| [OpenGameArt](https://opengameart.org) | campur: filter CC0 | cek lisensi per file |
| [Pixabay](https://pixabay.com/sound-effects/) | Pixabay Content License | gratis tanpa kredit, tapi melarang membagikan file apa adanya; file di dalam jar mod ikut terbagi, jadi baca lisensinya dulu |
| [Sonniss GDC Bundle](https://sonniss.com/gameaudiogdc) | royalty-free untuk game | boleh dipakai di game; baca syarat redistribusinya |

Paling aman: **CC0**. Catat sumber dan pembuat tiap file di README (PLAN 5.7).

## Generator AI

- Prompt ditulis dalam bahasa Inggris (hasilnya lebih baik). Atur **durasi** di tool sesuai kolom Durasi; buat 3-4 take, pilih yang terbaik.
- Tool contoh: ElevenLabs Sound Effects (ada pengaturan durasi dan loop), Stable Audio. **Cek lisensi hasilnya**: paket gratis sering melarang pemakaian komersial atau mewajibkan kredit.
- Tiap prompt berdiri sendiri, jadi bisa langsung disalin.

## Status SFX asli (2026-10-10)

Sumber dari user ada di `sfx/` (root repo). `tools/cut_sfx.py` memotong, memisah, membuat loop, menyamakan volume (RMS
placeholder +2 dB) dan menulis OGG mono. Jalankan ulang setelah mengganti file sumber: `python3 tools/cut_sfx.py`.
Cek potongan dengan mata: `python3 tools/cut_sfx.py --sheet "<file>" <detik> ...` menulis waveform + spektrogram (frekuensi log,
garis merah di detik yang diberikan) ke `build/sfx-sheets/` (ide dari opus-sound-layer, tanpa dependensi baru: ffmpeg).

| Event | Sumber | Diolah |
|---|---|---|
| `turret.deploy` | `turret_deploy.wav` | dipotong 0,45 dtk |
| `turret.idle_hum` | `turret_idle_hum.wav` | loop 2 dtk (crossfade 0,25 dtk) |
| `turret.repair` | `turret_repair.wav` | - |
| `turret.destroyed` | `turret_destroyed_small_turret.wav` | mulai dari ledakan (jeda 1,5 dtk di awal dibuang) |
| `turret.destroyed_large` (baru) | `turret_destroyed_large_turret.wav` | idem; dipakai Large Turret Base |
| `gun.fire` (3) | `gun_fire.wav` | varian pitch 1 / 0,97 / 1,03 |
| `gun.fire_tail` (2) | `rifle_gun_tail.wav` | - |
| `gun.lock` | `gun_lock.wav` | - |
| `machine_gun.spin_up` | `minigun spin up - spinning - spin down.mp3` | 0-1,3 dtk; diputar saat laras mulai berputar |
| `machine_gun.spin_loop` | idem | loop 2 dtk dari putaran stabil (2,0-4,2 dtk); masuk pelan di seperempat akhir spin-up, ~10 dB di bawah tembakan |
| `machine_gun.spin_down` | idem | 7,15-8,6 dtk; diputar saat laras mulai melambat |
| `machine_gun.fire` (3) | `machine_gun_fire.wav` | dari 3 titik di dalam raungan (0,715 / 0,735 / 0,755 dtk) sampai akhir decay (1,05 dtk); tiap tembakan turret satu potong, jadi menyambung jadi satu rentetan |
| `machine_gun.fire_tail` (2) | `machine_gun_fire_trail.wav` | 2-3 tembakan jauh per potong (0,365-0,442 / 0,442-0,528 dtk) |
| `shotgun.fire` (3), `shotgun.fire_tail` (2) | `shotgun_fire.wav`, `shotgun_fire_tail.wav` | jeda 0,3 dtk di awal dibuang |
| `shotgun.pump` | `shotgun_pump (... remove artifact ...).wav` | dua gerakan didekatkan (jeda 80 ms), derak di awal dibuang |
| `shotgun.shell` (2) | `shotgun _shell (...).wav` | tiap varian satu pantulan |
| `sniper.fire` (2) | `sniper_generated.wav` (Gemini Omni, 10-16, `-Pshowcase=video_sniper`; menggantikan `sniper_fire.wav`) | tembakan 2 (4,79 dtk) dan 3 (7,775 dtk), keduanya mulai dari hening, 2,1 dtk sampai gaungnya habis; 0,3 dtk pertama sekeras tembakan lama |
| `sniper.fire_tail` (jauh) | idem (menggantikan `sniper_fire_tail.wav`) | tembakan 2, diredam di atas 900 Hz |
| `sniper.charge` | `sniper_charge_generated.wav` (Gemini Omni, 10-16, take kedua dari samping) | charge ke-3, 1,5 dtk terakhir sebelum tembakan (6,278-7,778 dtk): desis saat laser muncul lalu dengung yang makin terang; +6 dB (game memutarnya di 0,8) |
| `plasma_repeater.fire` (3) | `plasma_gun.mp3` | 3 tembakan dari 3-4 dtk (aliran tembakan tiap 250 ms = laju Repeater) |
| `rocket.launch` (2) | `rocket_launcher_generated.wav` (Gemini Omni, 10-14) | tembakan 1 (0,555-0,95 dtk, satu-satunya yang mulai dari hening) + varian pitch 0,94 |
| `rocket.explode` (2) | idem | ledakan tembakan 1 (0,95-2,37 dtk) dan 4 (6,305-7,69 dtk), sampai peluncuran berikutnya, fade 0,4 dtk; juga dipakai ledakan Mortar |
| `missile.launch` (2) | `missile_launcher_generated.wav` (Gemini Omni, 10-14, mode single, satu-satu) | tembakan 1 (0,49 dtk) dan 2 (3,79 dtk), 0,46 dtk, fade ke loop terbang |
| `missile.explode` (2) | idem | ledakan 1 (1,89-3,75 dtk, habis sampai hening) dan 2 (5,17-6,95 dtk) |
| `rocket.fly` (roket + misil) | idem | 8 dtk dari potongan acak 0,25 dtk bagian terbang stabil ketiga tembakan (`texture()`), di-loop; loop 1,34 dtk sebelumnya terdengar berulang (user 10-14). Pitch acak +-5% per roket |
| `rocket.launch_tail` (roket + misil, jauh) | idem | launch + terbang tembakan 1 (0,49-1,85 dtk), diredam di atas 900 Hz |
| `rocket.reload` (baru) | `rocket_reload.wav` (SFX generator, 10-14) | file ter-loop: awal suara di 1,09 dtk + sisanya 0-0,40 dtk; diputar saat roket mulai masuk tabung |
| `missile.reload` | `missile_reload (delete the artifact ...).wav` | geser + clunk 0,50-0,72 dtk, desis panjang sesudahnya dibuang |
| `laser.charge` | `laser_rifle_generated.wav` (Gemini Omni, 10-15, `-Pshowcase=video_laser`) | charge ke-2, 2,5 dtk terakhir sebelum tembakan (5,44-7,94 dtk); +4 dB dibanding tembakan (Omni menaruhnya 12 dB di bawah) |
| `laser.fire` (2) | idem | tembakan 1 (3,025-4,95 dtk) dan 2 (7,937-10,0 dtk), sampai ring-out habis |
| `laser.fire_tail` (jauh) | idem | tembakan 1, diredam di atas 900 Hz |
| `flamethrower.ignite` (2, sebelumnya 1) | `flamethrower_generated.wav` (Gemini Omni, 10-15, `-Pshowcase=video_flame`) | awal semburan 1 (0,29 dtk) dan 2 (6,09 dtk), 0,6 dtk, sekeras raungan: di atas awal loop jadi lonjakan singkat. Omni tidak membuat "whoomph" yang jelas; juga dipakai api Mortar |
| `flamethrower.loop` | idem | 6 dtk dari potongan acak 0,25 dtk raungan stabil kedua semburan (1,2-3,6 / 6,4-8,65 dtk, `texture()`), di-loop |
| `flamethrower.burning` | idem | kobaran api setelah semburan 1 mati (4,2-5,1 dtk); juga dipakai api Mortar |
| `tesla.charge` | `tesla_coil_generated.wav` (Gemini Omni, 10-15, `-Pshowcase=video_tesla`, file dari ~/Downloads) | charge ke-4 (7,58-8,18 dtk), satu-satunya yang sepanjang charge game (0,6 dtk); +3 dB dibanding sambaran |
| `tesla.zap` (2) | idem | sambaran 2 (3,302 dtk) dan 4 (8,185 dtk), 1,3 dtk sampai desisnya habis |
| `tesla.crackle` (2) | idem | 0,3 dtk pertama charge 2 dan 3: percikan + dengung dari hening; juga percikan idle, charge Railgun, Workstation |
| `tesla.zap_tail` (jauh) | idem | sambaran 2, diredam di atas 900 Hz |
| `railgun.charge` | `railgun_generated.wav` (Gemini Omni, 10-16, `-Pshowcase=video_railgun`) | 3 dtk pertama charge 1 (0,312-3,312 dtk): serangan percikan lalu dengung yang makin terang ~10 dB; percikan busur listrik = `tesla.crackle` yang diputar game di atasnya (Omni tidak membuatnya) |
| `railgun.fire` (2) | idem | tembakan 1 (3,405 dtk) dan 2 (8,143 dtk), sampai desis listriknya habis (~1,85 dtk); 0,3 dtk pertama 1,5 dB di atas Sniper/Laser |
| `railgun.fire_tail` (jauh) | idem | tembakan 1, diredam di atas 900 Hz |
| `railgun.impact` (2) | `railgun_impact_generated.wav` (Gemini Omni, 10-16, `-Pshowcase=video_railgun_impact`: impact di lantai tanpa turret) | impact 3 (5,303 dtk) dan 4 (7,597 dtk), keduanya dari hening, 1,8 dtk; sekeras ledakan Missile |
| `plasma_cannon.charge` | `plasma_cannon_generated.wav` (Gemini Omni, 10-16, `-Pshowcase=video_plasma_cannon`, target kubus magma) | satu-satunya charge (0,325-1,33 dtk), 1 dtk seperti charge game |
| `plasma_cannon.fire` (2) | idem | tembakan 1 (1,33 dtk) dan 2 (4,62 dtk), ~1 dtk sampai habis; 0,3 dtk pertama antara Railgun dan Sniper |
| `plasma_cannon.hit` (2) | idem | ledakan 1 (2,36-4,56 dtk, habis) dan 2 (5,62-7,18 dtk) |
| `repulsor.charge` | `repulsor_generated.wav` (Gemini Omni, 10-16, `-Pshowcase=video_repulsor`) | Omni tidak membuat charge: ekor gelombang 1 diputar terbalik (1,81-2,41 dtk), tarikan napas 0,6 dtk yang naik ke dorongan; 0,1 dtk terakhir memudar di bawah awal dorongan |
| `repulsor.push` (2) | idem | gelombang 1 (0,895 dtk) dan 3 (6,105 dtk), whoosh yang naik ~0,5 dtk lalu habis ~1,5 dtk |
| `repulsor.push_tail` (jauh) | idem | gelombang 1, diredam di atas 900 Hz |
| `repulsor.dome_charge` | `repulsor_dome_generated.wav` (Gemini Omni, 10-16, `-Pshowcase=video_repulsor_dome`, take kedua: prompt angin) | Omni tidak membuat charge: ekor gust 1 diputar terbalik (1,75-2,35 dtk), 0,6 dtk, ujungnya memudar di bawah awal gust |
| `repulsor.dome_burst` (2) | idem | gust 1 (0,85 dtk) dan 2 (5,37 dtk), deru angin ~1 dtk lalu habis ~3 dtk; take pertama (`repulsor_dome_take1_generated.wav`) terdengar seperti tembakan |
| `repulsor.dome_burst_tail` (jauh) | idem | gust 1, diredam di atas 900 Hz |
| `ion.fire` (2) | `ion_generated.wav` (Gemini Omni, 10-16, `-Pshowcase=video_ion`) | tembakan 2 (2,227 dtk) dan 5 (7,672 dtk), paling beda spektrumnya, ~0,9-1,1 dtk sampai habis; juga suara jauhnya |
| `mortar.fire` (2) | `mortar_generated.wav` (Gemini Omni, 10-16, `-Pshowcase=video_mortar`) | peluncuran 1 (0,487-1,85 dtk) + varian pitch 0,94; peluncuran 2 tertumpuk crackle api ledakan 1 |
| `mortar.fire_tail` (jauh) | idem | peluncuran 1, diredam di atas 900 Hz |
| `cobblestone.fire` (2) | `cobblestone_fire.wav` (SFX generator, 10-27; take Omni `cobblestone_generated.wav` terdengar seperti gerbang didobrak) | 0,01-0,8 dtk: klak di 0,03 dtk, letupan lebih keras di 0,29 dtk; varian kedua pitch 1,06 (0,75 dtk), keduanya muat di jeda 0,75 dtk |
| `snowball.fire` (3) | `snowball_generated.wav` (Gemini Omni, 10-27, `-Pshowcase=video_snowball`) | tiga tembakan tunggal (4,68 / 7,405 / 9,155 dtk), masing-masing 0,2 dtk: klik ratchet lalu "fwump" ~50 ms kemudian |
| `potato.fire` (2) | `potato_generated.wav` (Gemini Omni, 10-27, `-Pshowcase=video_potato`) | tembakan 2 (2,313 dtk) dan 4 (6,353 dtk), 0,75 dtk dengan dengung pipa |
| `arrow_launcher.fire` (2) | `arrow_generated.wav` (Gemini Omni, 10-27, `-Pshowcase=video_arrow`) | hanya volley 3 (5,808 dtk) dan 4 (8,583 dtk), ~1,05 dtk; volley 1 dan 2 terlalu mirip vanilla (user) |
| `makeshift_base.place` | `makeshift_base_place.wav` (SFX generator, 10-27) | 0-0,6 dtk: dua ketukan dan derit; 0,3 dtk pertama sekeras `turret.deploy` |
| Turret 3x3 (17 event, termasuk `javelin.doors_open`/`doors_close` dan `brood_spider.step` yang baru) | SFX generator (10-27), satu file per suara, `*_2` untuk varian kedua | dipotong dari awal; diratakan per take (0,3 dtk pertama untuk ledakan/tembakan/peluncuran, sisanya utuh); Javelin peluncuran dan ledakan terbesar di mod; `fly` dan `drone_hum` loop 3,65 dtk; `drone_shot` dua tembakan dari senapan mesin 11,7/dtk (drone sekarang 10/dtk) |
| `makeshift_base.destroyed` | `makeshift_base_destroyed.wav` (SFX generator, 10-27) | 0-1,55 dtk: remuk, remuk kedua di 0,3 dtk, papan berjatuhan; 1 dB di bawah `turret.destroyed` |
| `turret.servo` | `turret_servo.wav` | loop dibuat, tapi event ini belum diputar di game |

**Dihapus (user 22:31, "nanti")**: suara proyektil kena, `impact.kinetic`, `plasma.hit_small`, `ion.hit` (event, file,
placeholder di `gen_sounds.py`). Ledakan besar (`railgun.impact`, `plasma_cannon.hit`, roket/misil) tetap.
Suara sakit mob karena turret: 1x per `turretHurtSoundInterval` (10 tick) per mob, volume `turretHurtSoundVolume` (0,5).

Machine Gun (user 10-11): dengung laras (spin_up, spin_loop, spin_down) dari satu rekaman, dipotong dengan satu gain
yang sama supaya sambungannya rata; rentetan tembakan di atasnya. `machine_gun.fire_loop` dihapus; rekaman Pixabay
minigun tidak dipakai lagi. Campuran uji sekali buat (10-11, tidak di-commit): `build/sfx-sheets/mg_preview.wav`,
satu siklus spin-up, tembak 3 dtk, spin-down sesuai jadwal tembak game.

**Kredit / lisensi**: (tidak dipakai lagi sejak 10-11) minigun = Pixabay, user *sovetsky_rastov72*, sound effect 244784 (Pixabay Content License: boleh di
dalam game/mod, tidak boleh dibagikan sebagai file lepas). File `.wav` lain dan `plasma_gun.mp3`: catat di sini tool dan
lisensinya (generator AI: cek apakah paketnya mengizinkan komersial/kredit). Rocket Launcher (10-14): audio dari Google Gemini
Omni (video bisu `-Pshowcase=video` + prompt), cek syarat penggunaan konten AI Google untuk rilis. Missile Launcher
(10-14): idem, `-Pshowcase=video_missile`. Laser Rifle (10-15): idem, `-Pshowcase=video_laser`. Flamethrower (10-15): idem, `-Pshowcase=video_flame`. Tesla Coil (10-15): idem, `-Pshowcase=video_tesla`. Sniper (10-16): idem, `-Pshowcase=video_sniper` (dua take: tembakan dari belakang turret, charge dari samping). Railgun (10-16): idem, `-Pshowcase=video_railgun` dan `video_railgun_impact`. Plasma Cannon (10-16): idem, `-Pshowcase=video_plasma_cannon`. Repulsor (10-16): idem, `-Pshowcase=video_repulsor` dan `video_repulsor_dome`. Ion Rifle (10-16): idem, `-Pshowcase=video_ion`. Mortar (10-16): idem, `-Pshowcase=video_mortar`. Turret early game (10-27): idem, `-Pshowcase=video_snowball`, `video_potato`, `video_arrow`; Cobblestone dan Makeshift Turret Base dari SFX generator (Omni memberi dobrakan gerbang dan suara kayu vanilla). Turret 3x3 (10-27): SFX generator.

## Autocannon, Flak Cannon, Anti-Air, Blue Inferno, Laser Scythe dan Executioner (0.6.0): hybrid kitbash (2026-11-21, 11-22, 11-28)

Dibuat dengan alur CLAUDE.md "Hybrid SFX Design & Sample Kitbashing Workflow", di `tools/cut_sfx.py` `hybrid_060()`
(`python3 tools/cut_sfx.py --only hybrid`). Bahan: take lokal `sfx/` + render earshot di `sfx/earshot/` (sub hit bank
`cut_hit/punch` dan `cut_hit/kick`; take baru katalog `explosion/small` dan `shield/block`, rekaman public domain).

| Event | Dirakit dari | QC earshot (2026-11-21) |
|---|---|---|
| `autocannon.fire` (3) | raungan barrage Machine Gun dari 3 titik dekat awalnya (0,700 / 0,715 / 0,725 dtk) -5,7 st, sub punch, clank breech; 0,5 dtk, menyambung jadi rentetan berat (user 23:00: turunan MG). Satu gain per take (review 2026-11-22): 50 ms terkeras -11,6 / -12,8 / -12,6 dBFS, 1-2 dB di atas MG (dulu -9) | clean; "a heavy autocannon firing" z +3,0..+3,7 kuat (versi sniper/gun +3,26; MG +2,5), p_real 0,86-0,91; mirip MG (cosine 0,83), lebih gelap dan panjang. Titik MG 0,755 terbaca snare (z +1,8), diganti |
| `autocannon.fire_tail` (2) | tembakan jauh MG (take trail, satu gain) -5,7 st, diredam 2,4 kHz; 50 ms terkeras -16 / -18 dBFS (±4,5 dB di bawah tembakan dekat, seperti ekor lain) | clean |
| `flak.fire` (3) | boom shotgun -3,4 st + thoomp mortar + sub kick, lalu 10 letupan kecil (explosion/small, dinaikkan 1,35-1,9x, high-pass) 70-330 ms, ≥15 dB di bawah | clean; "a big cannon firing" z +4,6, p_real 0,97; lama +2,2 untuk "shotgun blast + crackle", baru +2,9 |
| `anti_air.fire` (3) | **take user 23:45**: audio video turret ini yang user buat (Google, dari gambar `-Pshowcase=refs`; `sfx/anti_air_turret_video.wav`, mentah di `.tmp/raw_sfx/2026-11-21_anti_air_video/`). Tiga tembakan pertama (3,71 / 3,95 / 4,16 dtk, paling terpisah), dipotong sebelum tembakan berikutnya, high-pass 30 Hz, + ekor lapangan `outdoor()` (konvolusi noise meluruh, 9 dB di bawah); satu gain per take, 50 ms terkeras -10,7 dBFS (= Gun) | clean; "an anti-aircraft autocannon firing" z +4,82..+5,17 (versi kitbash lama +3,31, tembakan mentah +3,75), p_real 0,77; rentetan jadwal game 3,5/dtk z +5,72 |
| `anti_air.fire_tail` (2) | dua tembakan lain take itu diredam 2,4 kHz + gelegar/gema take itu sendiri (peluruhan setelah drone meledak di 7,6 dtk) 8 dB di bawah; ~4 dB di bawah tembakan dekat (seperti Autocannon/MG) | clean; "a distant cannon shot echoing" z +4,05/+4,09 (lama +4,2, cosine 0,93), p_real 0,5 (lama 0,61); ekor `outdoor()` saja +2,9 (terbaca dengung), gema salinan p_real 0,25 (terbaca sintetis) |
| `blue_inferno.ignite` (2) | take Flamethrower (`flamethrower_generated.wav`), satu gain + satu trim (+6,5 dB): dua burst-nya (0,29 / 6,09 dtk, tak tumpang tindih), 0,6 dtk, -2,8 st (review 2026-11-22: lebih dalam, satu gain) | clean; "a flamethrower roaring" z +3,2 / +3,6, p_real 0,55 / 0,69 (Mk1 ignite +4,0 / 0,47). Lapis body digelapkan atau sub kick earshot terbaca sintetis (z +2,5..+2,9), dibuang |
| `blue_inferno.loop` | tekstur raungan take itu -2,5 st + take itu sendiri diredam 350 Hz 2 dB di bawah (raungan lebih berat), loop mulus (lompatan sambungan 0,6× langkah median; Mk1 3,5×), tanpa DC | z +3,1 (loop Mk1 +2,5), p_real 0,69; peringatan "off zero/tail cut" bawaan loop, sama dengan Mk1 |
| `laser_scythe.sweep` (2) | take Laser Rifle (`laser_rifle_generated.wav`, satu gain), tiap tembakannya dirakit jadi sapuan -2 st: 0,28 dtk awal discharge, badan berdenyutnya ditahan 1 dtk (tekstur, grain 0,25: 0,2 memberi comb ring), lalu ring-out-nya sendiri; charge tetap `laser.charge` | clean; "a sci-fi laser beam firing" z +4,15 / +3,45 (tembakan Laser Rifle +4,34), p_real 0,65 / 0,78; mirip tembakan Laser Rifle (cosine 0,88), lebih panjang |
| `laser_scythe.charge` | charge kedua take Laser Rifle -2 st, dipotong 2,0 dtk (charge Scythe 40 tick) dan berakhir di tembakan; dimainkan lebih cepat/lambat bila `charge_ticks` diubah | "tail cut" bawaan (charge berhenti di tembakan, sama dengan `laser.charge`) |
| `executioner.fire` (3) | take Gun (`gun_fire.wav`, satu gain, `executioner_sfx()`): seluruh tembakan -3,0 / -3,4 / -2,6 st (high-pass sebelum dipotong: urutan sebaliknya memberi klik di ujung), sub punch bank 5 dB di bawah puncaknya, pantulan lapangan `outdoor()` 10 dB di bawah; 50 ms terkeras -10,5..-10,9 dBFS (= Gun -10,7) | clean (3/3); "a heavy sniper rifle shot" z +4,75 / +5,13 / +4,69 (Gun +3,24), p_real 0,83 (Gun 0,54); `ab` melawan Gun: cosine 0,83, 2 dB lebih keras, lebih panjang (0,64 vs 0,38 dtk), low end -3 vs -12 dB |
| `executioner.fire_tail` (2) | ekor jauh Gun (`rifle_gun_tail.wav`, satu gain) -3 st, diredam 2,4 kHz; 50 ms terkeras -14,6 dBFS (±4 dB di bawah tembakan dekat) | clean; "a muffled distant rifle shot" z +2,53 (ekor Gun +2,05, Autocannon +1,55); varian `outdoor()` / tembakan diredam tidak lebih baik (+1,9..+2,3) |
| `skyguard.fire` (3) | take Anti-Air (`anti_air_turret_video.wav`, satu gain = gain Anti-Air, `skyguard_sfx()`): tiga tembakan Anti-Air yang sudah dipotong -2 st (meriam lebih berat), sub punch bank 6 dB di bawah puncaknya, pantulan lapangan `outdoor()` 9 dB di bawah; satu trim -2,2 dB; -17,5 / -18,2 / -18,5 LUFS, true peak ≤ -1,4 dBTP (Anti-Air -18,0 LUFS); didengar sampai 48 blok; tiga pod menembak di tick yang sama = satu bunyi (TurretFireEffects) | clean (3/3); "a heavy anti-aircraft cannon firing" z +4,1 / +4,3 / +4,2 (Anti-Air +4,8), p_real 0,62 / 0,72 / 0,79 (Anti-Air 0,77); `ab` melawan Anti-Air: cosine 0,94, lebih gelap (1,9 vs 2,7 kHz), serangan lebih lunak (12 vs 5 ms); varian tanpa sub / sub -10 dB tidak lebih baik (z +3,9..+4,3, p_real 0,66..0,80), begitu juga -1,5 st dan pantulan -12 dB (rata-rata p_real 0,71..0,73); take mentah di tiga titik yang sama: p_real 0,79 / 0,66 / 0,48 (rata-rata 0,64), terbaca "a snare hit" z +3,0..+3,5, jadi hasilnya lebih nyata dan lebih tepat dari bahan mentahnya (potongan Anti-Air sendiri 0,77..0,78); dengar `build/sfx-sheets/060_skyguard_schedule.wav` (tiga pod bersamaan, lalu bergantian) |
| `skyguard.fire_tail` (2) | ekor jauh Anti-Air: dua tembakan jauh take (diredam 2,4 kHz) -2 st, gemuruh take sendiri (tidak di-pitch) 8 dB di bawah; -24,1 / -24,4 LUFS (Anti-Air -23,8); didengar sampai 64 blok | clean; "a distant cannon shot" z +3,4 (= Anti-Air), p_real 0,65 / 0,74 (Anti-Air 0,50); gemuruh ikut di-pitch: earshot "pitch climbs 5-7 semitones" (whip sintetis) dan p_real 0,56..0,58, jadi tidak |
| `executioner.execute` | hantaman ×3 di target: retakan impact ke-4 take Railgun (`railgun_impact_generated.wav` 7,597 dtk, 0,32 dtk) +2 st (kecil, dekat) di atas sub kick bank 9 dB di bawah, 0,6 dtk; 50 ms terkeras -11,5 dBFS (impact Railgun -10,3) | clean; "a heavy bullet impact" z +3,89 (kick -3 dB: +3,72), p_real 0,22 (hantaman sintetis-ish: kick bank) |
| `thunderhead.strike` (2) | 0.6.1, `thunderhead_sfx()`: crack take Tesla (`tesla_coil_generated.wav` 3,302 dtk, 0,12 dtk, gain Tesla) -3 st, 5 dB di bawah; badan guntur dari katalog earshot (`thunder/crack` seed 1 dan 2, `sfx/earshot/thunder_crack_*.wav`, high-pass 60 Hz sebelum dipotong, 2,4 dtk dari tepat sebelum puncaknya); sub punch bank 7 dB di bawah; satu trim -4 dB supaya 5 sambaran berjeda 0,2 dtk tidak clipping; -20,2 / -22,3 LUFS, true peak -5,9 dBTP; didengar sampai 64 blok | clean (2/2); "an explosion" z +4,1 / +4,3, "a thunder clap" z +2,6 (seed 2), p_real 0,79; `ab` melawan `tesla.zap`: cosine 0,71, lebih gelap (1,2 vs 4,2 kHz), ekor lebih panjang (2,0 vs 0,8 dtk); high-pass setelah dipotong memberi klik di 2,50 dtk (earshot sfx check), jadi sebelum |
| `thunderhead.strike_tail` | guntur jauh katalog (`thunder/distant` seed 1) diredam 2 kHz, high-pass 40 Hz, 3,5 dtk dari 0,9 dtk sebelum puncaknya; -20,6 LUFS; didengar sampai 128 blok | clean; "a deep cinematic whoosh" z +3,7, "a deep cinematic boom" z +2,9 (gemuruh jauh) |
| `thunderhead.charge` | 2,15 dtk (charge 40 tick): tension rise katalog (`rise/tension` seed 4, sampai puncaknya), dengung charge Tesla diregangkan (`texture`, 7,62-8,15 dtk) yang membesar, crackle Tesla (2,783 dtk) di akhir 9 dB di bawah; -17,5 LUFS; didengar sampai 40 blok | clean; "an uplifter sweep" z +2,1, "a reverse cymbal swell" z +2,5 |
| `cluster.fire` (2) | 0.6.2, `cluster_sfx()` (`cut_sfx.py --only cluster`): launch bersih take Rocket Launcher (`rocket_launcher_generated.wav` 0,555-0,95 dtk) empat kali, -5..-7 st, berjarak 25-35 ms; letupan katalog (`sfx/earshot/pop_*.wav`) -7 st untuk hentakan awal, thoomp Mortar -4 st, sub kick bank; raungan terbang take Missile Launcher (`texture`) -6 st yang memudar 9 dB di bawah, pantulan lapangan `outdoor()`; -12,0 / -12,3 LUFS, true peak ≤ -0,9 dBTP; didengar sampai 48 blok | clean; "a heavy rocket artillery launch" z +5,5; p_real 0,89 / 0,87 |
| `cluster.tail` | launch, thoomp dan raungan yang sama diredam 900 Hz + gema 2 dtk; -18,5 LUFS; didengar sampai 112 blok | clean; "a deep cinematic boom" z +3,4; p_real 0,54 |
| `cluster.split` (2) | letupan katalog -3 st + desis launch (high-pass 1,2 kHz) 9 dB di bawah, 0,36 dtk; true peak -3,5 dBTP; sekali per salvo | clean; "a punchy impact hit" z +3,7; p_real 0,61 / 0,85 |
| `cluster.bomblet` (3) | kedua ledakan take Missile Launcher (1,89 / 5,17 dtk, dipotong dari puncaknya) +2..+4 st, high-pass 90 Hz (tanpa itu terbaca kick drum), diperpendek (ring 0,27 dtk), letupan katalog 6 dB di bawah; -18,8..-19,3 LUFS, true peak ≤ -2,7 dBTP; paling banyak 4 dari 24 bom yang berbunyi per salvo | clean; "a small explosion" z +2,8 / +3,4 / +3,1; p_real 0,63 / 0,83 / 0,52 |
| `hyperion.fire` (3) | 0.6.3, `hyperion_sfx()` (`cut_sfx.py --only hyperion`): tiga tembakan Repeater dari take user (`plasma_gun.mp3` 3,08-3,82 dtk) -3..-4 st, gonggongan tembakan Plasma Cannon (`plasma_cannon_generated.wav`, high-pass 700 Hz, +3 st) 7 dB di bawah, high-pass 70 Hz (10 per detik: low end-nya menumpuk), 0,3 dtk; true peak ≤ -2,0 dBTP; didengar sampai 40 blok | clean (3/3); "a sci-fi plasma gun shot" z +4,0; p_real 0,22 (energi sintetis, wajar); jadwal game z +4,8 untuk "a rapid fire plasma minigun" |
| `hyperion.vent` | peluruhan ledakan Plasma Cannon jadi napas uap (`texture`, high-pass 900 Hz), charge udara katalog (`sfx/earshot/charge_air.wav`) dibalik, clank 15 dB di bawah; -20,5 LUFS; 2,4 dtk; didengar sampai 32 blok | clean; "steam venting" z +2,8; p_real 0,82 |
| `meltdown.burst` (3) | crack take Tesla (3,302 / 8,185 dtk) +1,5 st di atas ledakan Plasma Cannon (2,36 / 5,62 dtk) +3..+5 st yang dipotong pendek 3 dB di bawah, letupan katalog 9 dB di bawah; -17,9..-19,8 LUFS; paling banyak 4 bunyi per 10 tick | clean (3/3); "an electric energy burst" z +2,7..+2,8; p_real 0,65 |
| `plasma_cannon.implode` (2) | 0.6.3, `supernova_sfx()` (`cut_sfx.py --only supernova`): ledakan Plasma Cannon (2,36 / 5,62 dtk) +1,5 / +2,5 st diputar mundur, tarikan napas katalog 4 dB di bawah, membesar 0,42 dtk lalu berhenti tepat saat `plasma_cannon.hit` masuk; -16,4 / -16,8 LUFS, true peak ≤ -2,7 dBTP; didengar sampai 40 blok | 1 dari 2 clean, varian 0 "tail cut" (disengaja: ledakan menyambungnya); "a fast whoosh" z +3,3 |
| `supernova.charge` | charge Plasma Cannon satu oktaf turun dan dua kali lebih panjang (2 dtk = charge_ticks 40), whoosh dalam katalog dibalik 7 dB di bawah; -19,7 LUFS | clean; "a deep cinematic whoosh" z +3,1 |
| `supernova.fire` | tembakan Plasma Cannon -5 st, sub kick, boom, dan whoosh katalog; -15,1 LUFS; didengar sampai 72 blok | clean |
| `supernova.hold` | peluruhan Plasma Cannon -7 st yang berdenyut makin cepat (6 ke 22 kali per dtk), dengung Tesla, ledakan besar katalog dibalik di akhir; 1,5 dtk = pull_ticks 30; -21,1 LUFS, true peak -2,1 dBTP | clean; "a deep cinematic whoosh" z +3,2 |
| `supernova.burst` (2) | ledakan besar katalog (seed 3 dan 7) + ledakan Plasma Cannon -5 st + crack Tesla -4 st + sub punch + gema lapangan; -15,9 / -17,2 LUFS, true peak ≤ -1,1 dBTP; didengar sampai 112 blok | clean; "an explosion" z +4,3 |
| `reaper.fire` (2), `reaper.fire_tail` | 0.6.5, `reaper_sfx()` (`cut_sfx.py --only reaper`): tembakan 2 dan 3 dari take Sniper user diturunkan 4 st, letupan tembakan berat katalog di depannya, sub punch, pantulan lapangan `outdoor()`; 2,1 dtk; -15,3 LUFS, true peak ≤ -3,4 dBTP; versi jauh diredam 800 Hz, -17,1 LUFS, sampai 112 blok | clean; "an explosion" z +3,9, "a gunshot" z +3,4 |
| `reaper.turn` (3) | idem: `whoosh/pass` katalog dipotong di titik lewatnya dan dinaikkan 9 st, desis `swish/blade`, denging ride; 0,55 dtk; -16,4 LUFS; client menaikkan nadanya tiap belokan; sampai 64 blok | clean; "a whip pan transition" z +3,3, "a fast whoosh" z +3,0 |
| `reaper.mark` | idem: jepretan `shutter/snap`, `lock/latch`, dua nada bel meja (kedua naik kuart); 0,34 dtk; true peak -3,7 dBTP; paling banyak 2 per tick, sampai 48 blok | clean; "a triangle hit" z +2,8, "a crisp interface click" z +2,4 |
| `firestorm.charge` | 0.6.6, `firestorm_sfx()` (`cut_sfx.py --only firestorm`): take Flamethrower user -5 st yang membesar, selembar api menyambar (`fire/whoosh` katalog), dentang tutup cerobong; 1 dtk; -18,8 LUFS | berhenti tepat di tembakan; "a deep cinematic whoosh" z +2,6 |
| `firestorm.fire` (2), `firestorm.fire_tail` | idem: thoomp take Mortar user -6/-7 st, muka ledakan raksasa katalog, kick, embusan, pantulan lapangan; 3 dtk; -14,9 LUFS, true peak -0,8 dBTP; versi jauh diredam 700 Hz, -16,2 LUFS, sampai 160 blok | clean; "an explosion" z +4,1 |
| `firestorm.burst` (2) | idem: ledakan raksasa katalog, lembar api -3 st, raung take Flamethrower -6 st yang tumbuh darinya; 4 dtk; -17,1 LUFS; sampai 112 blok | "an explosion" z +3,6 |
| `firestorm.roar` (loop) | idem: `fire/large` katalog asli dan -5 st, `wind/gale`, gemuruh, sedikit take Flamethrower, membesar 3 kali per putaran; 4 dtk; -17,3 LUFS; ikut tornado, sampai 64 blok | "a gust of wind rushing past" z +2,5, "a crackling fire" z +2,1; klik = letikan api |
| `firestorm.throw` (3) | idem: `whoosh_big/gust` dan `whoosh/long` dipercepat, kibasan kain pelan; 0,95 dtk; -16,3 LUFS; sekali per mob, sampai 40 blok | clean; "a fast whoosh" z +2,7 |
| `ion_resonator.charge` | 0.6.8, `ion_sfx()` (`cut_sfx.py --only ion`): dua mangkuk bernyanyi katalog dengan nada sedikit berbeda, diputar mundur dan naik satu kuin sampai tembakan, getarnya merapat 6 → 26 kali per detik, dengung take Ion user; 1 dtk | clean; "a reverse cymbal swell" z +2,9 |
| `ion_resonator.fire` (2), `ion_resonator.fire_tail` | idem, diganti 12-25 (user: "masih ada ding saat peluru mengenai musuh"), tanpa mangkuk: petir take Tesla -3/-2 st, take Ion -5/-4 st, gust Repulsor Dome diredam di atas 1,5 kHz, sinar laser katalog, kick, crackle, pantulan; 2,4 dtk; versi jauh diredam 900 Hz | clean; "a cinematic hit with a long tail" z +3,6 / +3,8, "an electric zap" z +2,4 (yang lama: "a doorbell" z +2,4, Clang 0,23, Ding 0,16) |
| `ion_resonator.web` (2) | idem, diganti 12-25, tanpa mangkuk: desis take Ion ditahan (texture) dengan getar halus, crackle Tesla, dengung ruang mesin katalog; 2 dtk | clean; "an electric zap" z +2,7 / +1,8, "a singing bowl" tidak cocok (yang lama: z +3,3) |
| `ion_resonator.burst` (4) | idem, diganti 12-25 (user: yang lama "kaya dering ding ding", maunya zap petir + ledakan Repulsor Dome yang halus): gust take Repulsor Dome user (0,85 / 5,37 dtk) +1,5..+3,5 st, dipendekkan dan diredam di atas 2,2 kHz; petir dan crackle take Tesla; guntur katalog 14 dB di bawah; 1 dtk; paling banyak 2 per tick | clean; "an explosion" z +3,3..+3,8, "an electric zap" z +2,4..+3,1 (yang lama: AudioSet Clang 0,31, Ding 0,30) |
| `ion.jump` (2) | idem, diganti 12-25: take Ion ditarik mundur, lalu petir Tesla pendek dan embusan kecil Repulsor Dome di tempat medan mendarat; 0,65 dtk | clean; "a fast whoosh" z +4 |
| `oblivion.charge` | 0.6.7, `railhydra_sfx()` (`cut_sfx.py --only railhydra`): dengung take Railgun user diputar makin cepat dan makin rapat, nada gasing sintetis naik tiga oktaf, angin dan riser katalog; 6 dtk | berhenti di tembakan; earshot membacanya "tape stop" z +2,7: perlu telinga user |
| `oblivion.fire` (2), `oblivion.fire_tail` | idem: tembakan take Railgun -6/-7 st, retak petir dan muka ledakan raksasa katalog, kick, desis plasma, pantulan lapangan; 3,6 dtk; versi jauh diredam 750 Hz, sampai 128 blok | clean; "an explosion" z +4,4 |
| `oblivion.impact` (2) | idem: take hantaman Railgun user -5/-4 st, dentang, ledakan; 2 dtk | clean; "an explosion" z +4,0 |
| `fracture.crack` (3) | idem: `ice/crack` katalog, logam dan perisai dipukul, dipendekkan; 0,68 dtk; paling banyak 2 per tick, sampai 32 blok | "a triangle hit" z +3,8, "a metallic clang" z +3,1 |
| `harbinger.open` | idem: 12 bunyi katup (`shutter`, `latch` katalog -5 st) di atas servo; 0,95 dtk | clean; "a ratchet clicking" z +2,4 |
| `harbinger.launch` (2), `harbinger.launch_tail` | idem: 24 peluncuran dari take Missile Launcher user pada nada berbeda dalam 1,2 dtk, kick, pantulan; 3,2 dtk; versi jauh diredam 800 Hz | clean; "an explosion" z +3,6 |
| `repulsor.deflect` (3), `repulsor.deflect_tail` | 0.6.4, `deflector_sfx()` (`cut_sfx.py --only deflector`): bel meja katalog diturunkan 4 st dan digetarkan 70 kali per dtk, denting pedang dan perisai katalog, zap Ion dan embusan Repulsor (take user); 0,9 dtk; -18,4 / -17,0 / -17,1 LUFS, true peak ≤ -2,2 dBTP; didengar sampai 48 blok, versi jauh sampai 96; paling banyak 4 berbunyi per tick | clean; "a triangle hit" z +3,5; untuk "a sci-fi energy shield deflecting a shot" z +3,5 |
| field Static Field | memakai `tesla.crackle` yang sudah ada, pitch ~0,7, volume 0,35, dua kali per detik (ThunderEffects) | – |

Dengar dulu: `build/sfx-sheets/060_hybrid_schedule.wav` (Autocannon dekat 0,0 s / jauh 3,2 s, Flak 6,2 s, Anti-Air dekat
9,3 s / jauh 12,7 s; jadwal tembak game, pitch ±8%). Take user tetap boleh menggantinya nanti.

Dengar dulu (0.6.1): `build/sfx-sheets/061_thunderhead_schedule.wav` (charge 0-2 dtk, 5 sambaran berjeda 0,2 dtk, lalu crackle field 3 dtk): puncak -2,0 dBFS, -14,7 LUFS, tanpa clipping.

Dengar dulu (0.6.2): `build/sfx-sheets/062_cluster_schedule.wav` (salvo 0,2 dtk, pecah 2,2 dtk, empat bom mulai 2,65 dtk berjeda 0,2 dtk, salvo jauh 4,6 dtk): puncak -0,3 dBFS, -14,6 LUFS, tanpa clipping. Belum didengar user.

Dengar dulu (0.6.3): `build/sfx-sheets/063_hyperion_schedule.wav` (tembakan 0,2-3,2 dtk dengan enam Meltdown, vent 3,6 dtk, tiga Meltdown mulai 6,6 dtk, empat tembakan Repeater mulai 8,4 dtk sebagai pembanding).

Dengar dulu (0.6.3, Cannon): `build/sfx-sheets/064_supernova_schedule.wav` (dua tembakan Mk1 dengan sedotan dan ledakan mulai 0,2 dan 2,9 dtk; Supernova: charge 6,4 dtk, tembak 8,4, tahan 9,6, supernova 11,1): puncak -3,1 dBFS. Belum didengar user.

## Prompt MiniMax H3 per turret (untuk SFX berikutnya)

Untuk node **MiniMax H3 Audio Prompt** (`t22m003/ComfyUI-MiniMaxH3Audio`): tiga kolom, isi persis seperti blok di bawah.
Aturan dari panduan resmi MiniMax H3 dan README node itu (riset 2026-10-11):
- **Tanpa kalimat larangan** ("no music", "no wind"): H3 tidak punya negative prompt (BasicGuider tanpa CFG), jadi kata
  yang dilarang justru bisa muncul. Semua ditulis positif: ruang uji tertutup yang sunyi, bukan "tanpa ambience".
- `integrated_multimodal_description`: diawali `[Shot 1]`, gaya + komposisi, lalu kejadian berurutan dengan kata sambung
  (then, as, a moment later); timestamp hanya untuk pergantian shot, di sini satu shot saja. Suara ditempel pada aksinya.
- `overall_soundscape`: 1-4 kalimat, satu paragraf, suara fisik dan ambience (bukan musik). Kata kunci gaya game FPS ada di sini.
- `non_diegetic_music`: `N/A` (cara resmi untuk tanpa musik).
- `seconds`: 5-15 (rentang latihan model); angka per turret di bawah.
Hasilnya kirim apa adanya ke `sfx/` (2-3 take per prompt kalau bisa); aku yang memotong, memisah, membuat loop, merapikan,
menggabungkan, membuat varian dan versi jauh.

**Machine Gun** (berputar, tembak, wind down) · seconds `10.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal rotary minigun turret with glowing cyan lines is framed in a static close-up. Its six barrels start to rotate and quickly spin up to full speed, then it fires one long continuous burst for several seconds with a bright flickering muzzle flash and spent casings pouring onto the floor. Then the firing stops, and the barrels keep rotating and slowly wind down until they come to a complete stop.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: an electric motor whine rises as the barrels spin up, then bursts into a dense, ripping minigun roar that holds steady for several seconds while brass casings clink on concrete. The roar stops at once and the spinning barrels whir down in a long falling whine to silence. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Sniper: charge** · seconds `6.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal sniper turret with a long glowing cyan barrel is framed in a static close-up. The barrel lights up brighter and brighter as it charges with a rising electric whine for about a second and a half, then it fires one shot with a bright muzzle flash and a heavy recoil.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a thin electric whine climbs steadily in pitch, then a single huge, sharp supersonic rifle crack hits, followed by a long rolling echo that decays slowly. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Rocket Launcher** · seconds `8.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal rocket launcher turret with glowing cyan lines is framed in a static medium shot. It fires a rocket from its tube with a bright flash and a puff of smoke, the rocket streaks away down the long chamber trailing a smoke ribbon, and a moment later it slams into the far wall and explodes in a fireball.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a punchy launch thump and a sharp pressurized whoosh, then the rocket motor's harsh roar recedes into the distance. A deep, heavy explosion follows with debris rattling down and a long rumbling tail. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Missile Launcher** · seconds `8.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal missile pod turret with glowing cyan lines is framed in a static medium shot. It fires two small guided missiles one after another from its tubes, each launch with a flash, the missiles streak away and burst against the far wall a moment later, then the pod reloads with a heavy mechanical motion.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: two sharp hissing missile launches in quick succession, each missile screaming away, then two medium explosions a moment later. The pod finishes with a heavy mechanical clunk and a metallic latch. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Tesla Coil** · seconds `8.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a large futuristic gunmetal tesla coil turret with glowing cyan coils is framed in a static medium shot. It charges up as arcs crawl over its coils, discharges a bright bolt of lightning at a target, crackles with leftover sparks, then charges and discharges again.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a rising electric hum with buzzing arcs builds into a loud, sharp lightning crack, followed by fizzling sparks; then the hum rises again into a second crack. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Flamethrower** · seconds `10.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal flamethrower turret with glowing cyan lines is framed in a static medium shot. Its pilot light clicks and the nozzle ignites with a burst of flame, it sprays a steady roaring jet of fire across the chamber for several seconds, then shuts off, while the burning target in front of it keeps crackling.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: an igniter click and a deep whoomp of gas catching fire open into a steady, powerful roaring flame jet that holds for several seconds. The jet cuts off with a short hiss, and the burning target crackles and pops as it smoulders. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Laser Rifle** · seconds `6.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal laser rifle turret with glowing cyan lines is framed in a static close-up. Light gathers at its muzzle as it charges for about two seconds, then it fires one powerful bright beam across the chamber that fades out.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a bright electronic whine rises for two seconds into one powerful, sharp beam blast with a deep bass punch, followed by a sizzling, crackling decay. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Railgun** · seconds `8.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a huge futuristic gunmetal railgun turret with two long rails and glowing cyan lines is framed in a static medium shot. Its rails charge with crawling electric arcs for about three seconds, then it fires with a blinding flash and a shockwave, and the slug slams into a thick metal wall at the far end of the chamber.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a deep electromagnetic hum rises with crackling arcs, then a massive supersonic crack like a thunderclap. A heavy metallic impact boom follows from the far end, with a low rumbling tail. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Mortar** · seconds `8.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a heavy futuristic gunmetal mortar turret with glowing cyan lines is framed in a static medium shot. It fires a shell high into the air with a flash and a puff of smoke, and a few seconds later the shell lands at the far end of the long chamber and explodes.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a deep, hollow tube thump launches the shell, a descending whistle grows louder as it falls, then a heavy explosion with scattering debris. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Repulsor + Repulsor Dome** · seconds `8.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal force field emitter turret with glowing cyan lines is framed in a static medium shot, with a much larger dome emitter beside it. The small emitter charges with a glow and releases a pulse that pushes the air outward in a visible ripple; then the large dome emitter charges deeper and bursts outward in a huge spherical wave.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a short rising energy hum releases a deep whoomph of air pressure; then a deeper, longer charge builds into a powerful low boom with a rush of displaced air. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Ion Rifle** · seconds `6.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal ion rifle turret with glowing blue lines is framed in a static medium shot. It fires an electric blue bolt that lands on the floor ahead and bursts into crackling arcs, and a moment later it fires a second bolt.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a bright electric zap with a blue energy whoosh, then crackling arcs that fizzle out where the bolt lands; the zap and the crackle repeat once. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Plasma Repeater: vent** · seconds `8.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal plasma repeater turret with glowing green lines is framed in a static medium shot. It fires a long stream of green plasma balls, four per second, as its barrel glows hotter, until it overheats and vents hot gas from its sides in a long burst of steam.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: rapid punchy plasma shots, four per second, each a short wet energy thump, then a long pressurized steam hiss as the turret vents. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Plasma Cannon** · seconds `8.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a large futuristic gunmetal plasma cannon turret with glowing green lines is framed in a static medium shot. A green glow builds inside its barrel as it charges, it fires one huge slow plasma ball, and a moment later the ball explodes at the far end of the chamber in a big green blast.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a deep rising energy whine builds into one heavy, bassy plasma blast, then a big sizzling energy explosion with a long low tail. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Turret upgrade** · seconds `4.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal sci-fi turret with glowing cyan lines is framed in a static close-up while it is being upgraded: its armour plates slide, rotate and lock into a new shape, and its cyan lines flash brighter.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: mechanical parts whir, slide and lock into place with solid clunks, ending in a bright, clean confirmation chime. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Workstation** · seconds `12.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal sci-fi workshop machine with glowing cyan lines is framed in a static medium shot. It runs with humming motors, a robotic arm welds a metal part in a shower of sparks, a hydraulic press stamps the part, the machine keeps humming for a moment, then a status light turns green.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: steady humming motors run throughout, broken by a buzzing electric welding burst, then a heavy hydraulic press stamp with a short hiss, and finally a pleasant two-tone completion chime. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

**Turret Control Hub** · seconds `10.0`

integrated_multimodal_description:
```text
[Shot 1] Stylized AAA first-person shooter game cinematic, sharp detail, dark sci-fi lighting. In a dark, quiet indoor concrete test chamber, a futuristic gunmetal control console with a glowing cyan screen and a satellite dish on top is framed in a static medium shot. The console powers on and its screen lights up, the dish starts turning slowly, a hand presses a few buttons on the console, then the console powers down and the screen goes dark.
```
overall_soundscape:
```text
Punchy, crisp FPS game sound design with heavy low end and clean detail: a rising electronic power-on tone with a soft beep, then a soft steady servo hum with a faint radio hiss as the dish turns, a few soft button clicks, and a falling power-down tone. The chamber around it is dry and quiet, so every mechanical detail sounds close, punchy and clear.
```
non_diegetic_music:
```text
N/A
```

## Ringkasan

P1 = terdengar terus, ganti duluan · P2 = biasa · P3 = jarang atau versi jauh · Lewati = tidak dipakai

| # | SFX | Turret | Prioritas | Durasi | Varian | Loop |
|---|---|---|---|---|---|---|
| 2 | [`turret.deploy`](#2) | Turret base | P1 | 0,9 dtk | 1 |  |
| 3 | [`turret.idle_hum`](#3) | Turret base | P1 | 2 dtk | 1 | ya |
| 5 | [`impact.kinetic`](#5) | Turret base | P1 | 0,35 dtk | 3 |  |
| 6 | [`gun.fire`](#6) | Gun Turret | P1 | 0,7 dtk | 3 |  |
| 9 | [`machine_gun.fire`](#9) | Machine Gun | P1 | 0,25 dtk | 3 |  |
| 13 | [`machine_gun.spin_loop`](#13) | Machine Gun | P1 | 0,5 dtk | 1 | ya |
| 15 | [`shotgun.fire`](#15) | Shotgun | P1 | 1,3 dtk | 3 |  |
| 42 | [`workstation.loop`](#42) | Workstation | P1 | 2 dtk | 1 | ya |
| 8 | [`gun.lock`](#8) | Gun Turret | P2 | 0,3 dtk | 1 |  |
| 14 | [`machine_gun.overheat`](#14) | Machine Gun | P2 | 1,8 dtk | 1 |  |
| 17 | [`shotgun.pump`](#17) | Shotgun | P2 | 0,95 dtk | 1 |  |
| 18 | [`shotgun.shell`](#18) | Shotgun | P2 | 0,5 dtk | 2 |  |
| 22 | [`sniper.charge`](#22) | Sniper | P2 | 1,5 dtk | 1 |  |
| 23 | [`sniper.fire`](#23) | Sniper | P2 | 2,2 dtk | 2 |  |
| 25 | [`rocket.launch`](#25) | Rocket Launcher | P2 | 1,4 dtk | 2 |  |
| 27 | [`rocket.fly`](#27) | Rocket Launcher | P2 | 1 dtk | 1 | ya |
| 28 | [`rocket.explode`](#28) | Rocket Launcher | P2 | 2,8 dtk | 2 |  |
| 29 | [`missile.launch`](#29) | Missile Launcher | P2 | 0,9 dtk | 2 |  |
| 30 | [`missile.reload`](#30) | Missile Launcher | P2 | 0,5 dtk | 1 |  |
| 31 | [`missile.explode`](#31) | Missile Launcher | P2 | 1,6 dtk | 2 |  |
| 32 | [`tesla.charge`](#32) | Tesla Coil | P2 | 0,7 dtk | 1 |  |
| 33 | [`tesla.zap`](#33) | Tesla Coil | P2 | 0,9 dtk | 2 |  |
| 35 | [`tesla.crackle`](#35) | Tesla Coil | P2 | 0,35 dtk | 2 |  |
| 36 | [`flamethrower.ignite`](#36) | Flamethrower | P2 | 0,8 dtk | 1 |  |
| 37 | [`flamethrower.loop`](#37) | Flamethrower | P2 | 1 dtk | 1 | ya |
| 38 | [`flamethrower.burning`](#38) | Flamethrower | P2 | 0,9 dtk | 1 |  |
| 39 | [`laser.charge`](#39) | Laser Rifle | P2 | 2,5 dtk | 1 |  |
| 40 | [`laser.fire`](#40) | Laser Rifle | P2 | 1,2 dtk | 2 |  |
| 43 | [`workstation.weld`](#43) | Workstation | P2 | 0,5 dtk | 1 |  |
| 44 | [`workstation.press`](#44) | Workstation | P2 | 0,7 dtk | 1 |  |
| 45 | [`workstation.done`](#45) | Workstation | P2 | 0,9 dtk | 1 |  |
| 46 | [`railgun.charge`](#46) | Railgun | P2 | 3 dtk | 1 |  |
| 47 | [`railgun.fire`](#47) | Railgun | P2 | 1,8 dtk | 2 |  |
| 49 | [`railgun.impact`](#49) | Railgun | P2 | 1,5 dtk | 2 |  |
| 50 | [`mortar.fire`](#50) | Mortar | P2 | 1,4 dtk | 2 |  |
| 52 | ~~`mortar.whistle`~~ dihapus (user 10-17: peluru Mortar jatuh tanpa suara) | Mortar | - | - | - |  |
| 53 | [`repulsor.charge`](#53) | Repulsor | P2 | 0,6 dtk | 1 |  |
| 54 | [`repulsor.push`](#54) | Repulsor | P2 | 0,9 dtk | 2 |  |
| 56 | [`repulsor.dome_charge`](#56) | Repulsor Dome | P2 | 0,6 dtk | 1 |  |
| 57 | [`repulsor.dome_burst`](#57) | Repulsor Dome | P2 | 2 dtk | 2 |  |
| 59 | [`ion.fire`](#59) | Ion Rifle | P2 | 0,6 dtk | 2 |  |
| 60 | [`ion.hit`](#60) | Ion Rifle | P2 | 0,6 dtk | 2 |  |
| 61 | [`plasma_repeater.fire`](#61) | Plasma Repeater | P2 | 0,3 dtk | 3 |  |
| 62 | [`plasma.hit_small`](#62) | Plasma Repeater | P2 | 0,4 dtk | 2 |  |
| 63 | [`plasma.vent`](#63) | Plasma Repeater | P2 | 1,5 dtk | 1 |  |
| 64 | [`plasma_cannon.charge`](#64) | Plasma Cannon | P2 | 1 dtk | 1 |  |
| 65 | [`plasma_cannon.fire`](#65) | Plasma Cannon | P2 | 1,4 dtk | 2 |  |
| 66 | [`plasma_cannon.hit`](#66) | Plasma Cannon | P2 | 1,6 dtk | 2 |  |
| 67 | [`control_hub.online`](#67) | Control Hub | P2 | 1,2 dtk | 1 |  |
| 68 | [`control_hub.offline`](#68) | Control Hub | P2 | 1 dtk | 1 |  |
| 69 | [`control_hub.dish_loop`](#69) | Control Hub | P2 | 3 dtk | 1 | ya |
| 71 | [`cobblestone.fire`](#71) | Cobblestone Turret | P2 | 0,6 dtk | 2 |  |
| 72 | [`snowball.fire`](#72) | Snowball Repeater | P2 | 0,2 dtk | 3 |  |
| 73 | [`potato.fire`](#73) | Potato Shotgun | P2 | 0,8 dtk | 2 |  |
| 74 | [`arrow_launcher.fire`](#74) | Arrow Launcher | P2 | 0,9 dtk | 2 |  |
| 75 | [`makeshift_base.place`](#75) | Makeshift Turret Base | P2 | 0,8 dtk | 1 |  |
| 77 | [`javelin.launch`](#77) | Javelin Missile | P2 | 2,2 dtk | 2 |  |
| 78 | [`javelin.fly`](#78) | Javelin Missile | P2 | 1 dtk | 1 | ya |
| 79 | [`javelin.dive`](#79) | Javelin Missile | P2 | 1,1 dtk | 1 |  |
| 80 | [`javelin.explode`](#80) | Javelin Missile | P2 | 3,8 dtk | 2 |  |
| 81 | [`brood.fire`](#81) | Brood Cannon | P2 | 1,2 dtk | 2 |  |
| 82 | [`brood.capsule_land`](#82) | Brood Cannon | P2 | 0,7 dtk | 1 |  |
| 83 | [`brood.capsule_open`](#83) | Brood Cannon | P2 | 1 dtk | 2 |  |
| 84 | [`brood_spider.bite`](#84) | Brood Cannon | P2 | 0,3 dtk | 2 |  |
| 85 | [`brood_spider.burst`](#85) | Brood Cannon | P2 | 1 dtk | 2 |  |
| 86 | [`hive.launch`](#86) | Hive Carrier | P2 | 1,6 dtk | 1 |  |
| 87 | [`hive_drone.hum`](#87) | Hive Carrier | P2 | 1 dtk | 1 | ya |
| 88 | [`hive_drone.shot`](#88) | Hive Carrier | P2 | 0,25 dtk | 2 |  |
| 89 | [`hive_drone.kamikaze`](#89) | Hive Carrier | P2 | 1,6 dtk | 2 |  |
| 90 | [`research.complete`](#90) | Turret Codex | P2 | 0,8 dtk | 1 |  |
| 91 | [`brood_spider.leap`](#91) | Brood Cannon | P2 | 0,35 dtk | 1 |  |
| 92 | [`javelin.doors_open`](#92) | Javelin Missile | P2 | 1,8 dtk | 1 |  |
| 93 | [`javelin.doors_close`](#93) | Javelin Missile | P2 | 1,8 dtk | 1 |  |
| 94 | [`brood_spider.step`](#94) | Brood Cannon | P2 | 0,18 dtk | 4 |  |
| 7 | [`gun.fire_tail`](#7) | Gun Turret | P3 | 1,2 dtk | 2 |  |
| 10 | [`machine_gun.fire_tail`](#10) | Machine Gun | P3 | 1,2 dtk | 2 |  |
| 16 | [`shotgun.fire_tail`](#16) | Shotgun | P3 | 1,2 dtk | 2 |  |
| 19 | [`turret.destroyed`](#19) | Turret base | P3 | 2,6 dtk | 1 |  |
| 20 | [`turret.tier_up`](#20) | Turret base | P3 | 1,2 dtk | 1 |  |
| 21 | [`turret.repair`](#21) | Turret base | P3 | 0,8 dtk | 1 |  |
| 24 | [`sniper.fire_tail`](#24) | Sniper | P3 | 2,4 dtk | 1 |  |
| 26 | [`rocket.launch_tail`](#26) | Rocket Launcher | P3 | 1,8 dtk | 1 |  |
| 34 | [`tesla.zap_tail`](#34) | Tesla Coil | P3 | 1,4 dtk | 1 |  |
| 41 | [`laser.fire_tail`](#41) | Laser Rifle | P3 | 1,6 dtk | 1 |  |
| 48 | [`railgun.fire_tail`](#48) | Railgun | P3 | 2,2 dtk | 1 |  |
| 51 | [`mortar.fire_tail`](#51) | Mortar | P3 | 1,8 dtk | 1 |  |
| 55 | [`repulsor.push_tail`](#55) | Repulsor | P3 | 1,2 dtk | 1 |  |
| 58 | [`repulsor.dome_burst_tail`](#58) | Repulsor Dome | P3 | 2,4 dtk | 1 |  |
| 70 | [`control_hub.ui_select`](#70) | Control Hub | P3 | 0,12 dtk | 1 |  |
| 76 | [`makeshift_base.destroyed`](#76) | Makeshift Turret Base | P3 | 1,6 dtk | 1 |  |
| 1 | [`debug.ping`](#1) | Dev | Lewati | 0,6 dtk | 1 |  |
| 4 | [`turret.servo`](#4) | Turret base | Lewati | 1 dtk | 1 | ya |
| 11 | [`machine_gun.spin_up`](#11) | Machine Gun | Lewati | 1 dtk | 1 |  |
| 12 | [`machine_gun.spin_down`](#12) | Machine Gun | Lewati | 1,5 dtk | 1 |  |

---

## Dev

<a id="1"></a>
### 1. `debug.ping`

**Lewati** · 0,6 dtk · 1 varian · `debug/ping.ogg` · terdengar sampai 16 blok  
Bunyi tes pipeline Fase 0. *Hanya untuk development, tidak pernah diputar di game. Lewati.*

**Cari:** `ui ping` · `notification ping` · `short beep`

**Prompt AI:**

```text
A short descending synth ping with a soft click. 0.6 seconds. Dry, isolated UI sound, mono, no music, no voices.
```

---

## Turret base

<a id="2"></a>
### 2. `turret.deploy`

**P1** · 0,9 dtk · 1 varian · `turret/deploy.ogg` · terdengar sampai 16 blok  
Weapon module dipasang: laras keluar dari housing lalu terkunci.

**Cari:** `sci-fi turret deploy` · `servo extend lock` · `mechanical whir clunk`

**Prompt AI:**

```text
A compact futuristic sci-fi defense turret deploying: a short rising electric servo whir as the barrel slides out of its armored gunmetal housing, ending in a crisp heavy metallic lock clack. Precise, high-tech machinery. 0.9 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="3"></a>
### 3. `turret.idle_hum`

**P1** · 2 dtk · 1 varian · `turret/idle_hum.ogg` · terdengar sampai 16 blok  
Dengung pelan turret yang aktif; volume mengikuti status turret (loop).

**Cari:** `sci-fi machine hum loop` · `electric hum low loop` · `spaceship console idle`

**Prompt AI:**

```text
Quiet low electric hum of an idle, powered sci-fi turret: a soft 80 Hz transformer drone with gentle harmonics, a very slow subtle pulse and a faint electronic shimmer on top. Calm and unobtrusive, it sits under gameplay. 2 seconds. Perfectly seamless loop with no start or end transients. Dry, isolated, mono, no music, no voices.
```

<a id="4"></a>
### 4. `turret.servo`

**Lewati** · 1 dtk · 1 varian · `turret/servo_loop.ogg` · terdengar sampai 16 blok  
Motor servo saat turret berputar (loop). *Terdaftar tapi tidak pernah diputar di game. Lewati.*

**Cari:** `servo motor loop` · `robot servo whir` · `small motor rotate loop`

**Prompt AI:**

```text
Small precise servo motor rotating a sci-fi turret head: a smooth steady electric motor whine with a light gear whir. 1 second. Perfectly seamless loop with no start or end transients. Dry, isolated, mono, no music, no voices.
```

<a id="5"></a>
### 5. `impact.kinetic`

**P1** · 0,35 dtk · 3 varian · `impact/kinetic_0..2.ogg` · terdengar sampai 16 blok  
Peluru Gun, Machine Gun dan Shotgun kena mob atau block.

**Cari:** `bullet impact` · `bullet hit thud` · `projectile impact short`

**Prompt AI:**

```text
Short bullet impact: a crisp punchy thud of a high-velocity round hitting a body or stone surface, with a tiny bright metallic spark tick. Tight and very short so it can repeat many times per second without fatigue. No ricochet whine. 0.35 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Gun Turret

<a id="6"></a>
### 6. `gun.fire`

**P1** · 0,7 dtk · 3 varian · `gun/fire_0..2.ogg` · terdengar sampai 16 blok  
Tembakan Gun Turret (presisi, cyan).

**Cari:** `sci-fi rifle shot` · `futuristic gun single shot` · `energy rifle fire`

**Prompt AI:**

```text
Single shot from a precise futuristic sci-fi rifle turret: a sharp tight gunshot crack layered with a clean electric snap and a brief high-tech zing, solid low-mid punch, quick decay. Accurate and professional, not cartoonish. 0.7 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="7"></a>
### 7. `gun.fire_tail`

**P3** · 1,2 dtk · 2 varian · `gun/fire_tail_0..1.ogg` · terdengar sampai 16 blok  
Versi jauh tembakan Gun (di atas 32 blok).

**Cari:** `distant gunshot` · `gunshot echo far` · `rifle shot distant`

**Prompt AI:**

```text
A single sci-fi rifle shot heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 1.2 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

<a id="8"></a>
### 8. `gun.lock`

**P2** · 0,3 dtk · 1 varian · `gun/lock.ogg` · terdengar sampai 16 blok  
Precision Lock tercapai (bunyi hologram reticle).

**Cari:** `target lock beep` · `sci-fi hud lock on` · `electronic confirm beep`

**Prompt AI:**

```text
Sci-fi targeting system lock-on: a quick crisp two-tone electronic beep rising in pitch, a clean digital HUD confirmation. 0.3 seconds. Dry, isolated UI sound, mono, no music, no voices.
```

---

## Machine Gun

<a id="9"></a>
### 9. `machine_gun.fire`

**P1** · 0,25 dtk · 3 varian · `machine_gun/fire_0..2.ogg` · terdengar sampai 16 blok  
Satu tembakan Machine Gun (sampai 12 per detik).

**Cari:** `minigun single shot` · `rotary gun shot` · `machine gun one shot`

**Prompt AI:**

```text
One single shot of a futuristic rotary machine gun turret: a short punchy dry bang with a tight mechanical clack and a very fast decay, so it blends into a stream at 12 shots per second. No tail. 0.25 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="10"></a>
### 10. `machine_gun.fire_tail`

**P3** · 1,2 dtk · 2 varian · `gun/fire_tail_0..1.ogg` · terdengar sampai 16 blok  
Versi jauh tembakan Machine Gun. *Sudah diganti (10-11): `machine_gun_fire_trail.wav`.*

**Cari:** `distant machine gun` · `gunfire far echo` · `distant automatic fire`

**Prompt AI:**

```text
One single machine gun shot heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 1.2 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

<a id="11"></a>
### 11. `machine_gun.spin_up`

**Lewati** · 1 dtk · 1 varian · `machine_gun/spin_up.ogg` · terdengar sampai 16 blok  
Laras berputar makin cepat. *Tidak pernah diputar (spin_loop dengan pitch naik-turun sudah menggantikannya). Lewati.*

**Cari:** `minigun spin up` · `motor spin up whine` · `rotary barrel wind up`

**Prompt AI:**

```text
Sci-fi rotary machine gun barrels spinning up from rest: an electric motor whine rising in pitch with a mechanical whirr speeding up, no gunshots. 1 second. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="12"></a>
### 12. `machine_gun.spin_down`

**Lewati** · 1,5 dtk · 1 varian · `machine_gun/spin_down.ogg` · terdengar sampai 16 blok  
Laras berputar melambat. *Tidak pernah diputar. Lewati.*

**Cari:** `minigun spin down` · `motor wind down` · `rotary barrel slow down`

**Prompt AI:**

```text
Sci-fi rotary machine gun barrels spinning down: a motor whine falling in pitch with a mechanical whirr slowing to a stop and a soft final click. 1.5 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="13"></a>
### 13. `machine_gun.spin_loop`

**P1** · 0,5 dtk · 1 varian · `machine_gun/spin_loop.ogg` · terdengar sampai 16 blok  
Laras berputar penuh; pitch dan volume mengikuti kecepatan putar (loop).

**Cari:** `minigun spin loop` · `rotary barrel whir loop` · `electric motor loop`

**Prompt AI:**

```text
Sci-fi rotary machine gun barrels spinning at full speed: a steady electric motor whine with a smooth mechanical whirring rattle of rotating barrels, no gunshots. Keep it tonally steady, the game shifts its pitch with spin speed. 0.5 seconds. Perfectly seamless loop with no start or end transients. Dry, isolated, mono, no music, no voices.
```

<a id="14"></a>
### 14. `machine_gun.overheat`

**P2** · 1,8 dtk · 1 varian · `machine_gun/overheat.ogg` · terdengar sampai 16 blok  
Machine Gun overheat: vent terbuka, berhenti 3 dtk.

**Cari:** `steam vent hiss` · `overheat warning sci-fi` · `hot metal cooling ticks`

**Prompt AI:**

```text
Sci-fi machine gun overheating: a sharp pressurized steam vent hiss as cooling vents snap open, a short warning electronic buzz, then hot metal ticking and pinging as it cools. 1.8 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Shotgun

<a id="15"></a>
### 15. `shotgun.fire`

**P1** · 1,3 dtk · 3 varian · `shotgun/fire_0..2.ogg` · terdengar sampai 16 blok  
Tembakan Shotgun (kinetic blast, magenta).

**Cari:** `sci-fi shotgun blast` · `heavy shotgun shot` · `futuristic shotgun fire`

**Prompt AI:**

```text
Heavy futuristic shotgun turret blast: a wide booming low-end shot with a concussive air-pressure punch and a short energetic electric crack on top, quick decay. 1.3 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="16"></a>
### 16. `shotgun.fire_tail`

**P3** · 1,2 dtk · 2 varian · `gun/fire_tail_0..1.ogg` · terdengar sampai 16 blok  
Versi jauh tembakan Shotgun. *Saat ini memakai file `gun/fire_tail` dengan pitch 0,72. Buat file sendiri hanya kalau mau suara jauh yang khas.*

**Cari:** `distant shotgun` · `shotgun echo far` · `distant boom`

**Prompt AI:**

```text
A heavy shotgun blast, a deep boom, heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 1.2 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

<a id="17"></a>
### 17. `shotgun.pump`

**P2** · 0,95 dtk · 1 varian · `shotgun/pump.ogg` · terdengar sampai 16 blok  
Pump di antara tembakan.

**Cari:** `shotgun pump action` · `weapon slide rack` · `mechanical reload slide`

**Prompt AI:**

```text
Futuristic shotgun pump action: a firm mechanical slide pulled back and pushed forward, two solid metal clacks with a subtle servo-assist whir between them, precise and heavy. 0.95 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="18"></a>
### 18. `shotgun.shell`

**P2** · 0,5 dtk · 2 varian · `shotgun/shell_0..1.ogg` · terdengar sampai 16 blok  
Selongsong shell jatuh saat pump.

**Cari:** `shotgun shell drop` · `shell casing falling` · `shell bounce stone`

**Prompt AI:**

```text
A single spent shotgun shell dropping onto stone: two or three light hollow bounces with a small metallic rim tick. 0.5 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Turret base

<a id="19"></a>
### 19. `turret.destroyed`

**P3** · 2,6 dtk · 1 varian · `turret/destroyed.ogg` · terdengar sampai 16 blok  
Turret hancur.

**Cari:** `machine destroyed explosion` · `electric short circuit explosion` · `robot destroyed`

**Prompt AI:**

```text
A futuristic automated turret being destroyed: a sharp electrical short-circuit crackle and a dying power-down whine, then a compact metallic explosion with crunching gunmetal plates and small debris clattering down. Dramatic but short, not a huge blast. 2.6 seconds. Isolated sound effect, mono, no music, no voices.
```

<a id="20"></a>
### 20. `turret.tier_up`

**P3** · 1,2 dtk · 1 varian · `turret/tier_up.ogg` · terdengar sampai 16 blok  
Base naik tier: pelat armor terkunci.

**Cari:** `upgrade sound sci-fi` · `armor lock clunk chime` · `power up success`

**Prompt AI:**

```text
Sci-fi upgrade: heavy armor plates sliding and locking into place with two firm mechanical clunks, followed by a bright rising energy chime that resolves upward, rewarding and satisfying. 1.2 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="21"></a>
### 21. `turret.repair`

**P3** · 0,8 dtk · 1 varian · `turret/repair.ogg` · terdengar sampai 16 blok  
Repair Kit dipakai ke turret.

**Cari:** `ratchet wrench repair` · `repair sound sci-fi` · `electric reconnect zap`

**Prompt AI:**

```text
Quick repair of a sci-fi machine: a few fast ratchet wrench clicks, a small electric zap of a circuit reconnecting, and a short positive two-note electronic chirp. 0.8 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Sniper

<a id="22"></a>
### 22. `sniper.charge`

**P2** · 1,5 dtk · 1 varian · `sniper/charge.ogg` · terdengar sampai 32 blok  
Sniper mengisi tembakan berat.

**Cari:** `sci-fi charge up` · `energy weapon charging` · `rising whine charge`

**Prompt AI:**

```text
A sci-fi sniper turret charging a heavy round: a rising electric whine that climbs smoothly in pitch, a faint capacitor hum and tiny clicks, building tension and stopping just before the shot. 1.5 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="23"></a>
### 23. `sniper.fire`

**P2** · 2,2 dtk · 2 varian · `sniper/fire_0..1.ogg` · terdengar sampai 32 blok  
Tembakan Sniper.

**Cari:** `sniper rifle shot heavy` · `anti-material rifle shot` · `high caliber gunshot`

**Prompt AI:**

```text
A heavy high-caliber sci-fi sniper rifle shot: an extremely sharp supersonic crack with a deep chest-thumping boom and a brief electric discharge zing, then a short metallic ring-out. Big and decisive. 2.2 seconds. Isolated sound effect, mono, no music, no voices.
```

<a id="24"></a>
### 24. `sniper.fire_tail`

**P3** · 2,4 dtk · 1 varian · `sniper/fire_tail.ogg` · terdengar sampai 96 blok  
Versi jauh tembakan Sniper (sampai 96 blok).

**Cari:** `distant sniper shot` · `far gunshot echo` · `rifle shot distant valley`

**Prompt AI:**

```text
A heavy sniper rifle shot heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 2.4 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

---

## Rocket Launcher

<a id="25"></a>
### 25. `rocket.launch`

**P2** · 1,4 dtk · 2 varian · `rocket/launch_0..1.ogg` · terdengar sampai 32 blok  
Roket ditembakkan.

**Cari:** `rocket launch whoosh` · `rpg fire` · `rocket launcher shot`

**Prompt AI:**

```text
A sci-fi rocket launcher turret firing one dumb-fire rocket: a hard ignition thump and pop from the tube, then a fierce rushing rocket-motor whoosh moving away. No explosion. 1.4 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="26"></a>
### 26. `rocket.launch_tail`

**P3** · 1,8 dtk · 1 varian · `rocket/launch_tail.ogg` · terdengar sampai 96 blok  
Versi jauh peluncuran roket.

**Cari:** `distant rocket launch` · `far rocket whoosh` · `distant launch boom`

**Prompt AI:**

```text
A rocket launch, a thump and a whoosh, heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 1.8 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

<a id="27"></a>
### 27. `rocket.fly`

**P2** · 1 dtk · 1 varian · `rocket/fly.ogg` · terdengar sampai 32 blok  
Mesin roket selama terbang; suara ikut bergerak bersama roket (loop).

**Cari:** `rocket engine loop` · `rocket thrust loop` · `missile flyby loop`

**Prompt AI:**

```text
A small rocket motor in flight: a steady roaring hiss of thrust with a slight crackle, constant intensity (the game moves the sound with the rocket). 1 second. Perfectly seamless loop with no start or end transients. Dry, isolated, mono, no music, no voices.
```

<a id="28"></a>
### 28. `rocket.explode`

**P2** · 2,8 dtk · 2 varian · `rocket/explode_0..1.ogg` · terdengar sampai 32 blok  
Ledakan roket. Juga ledakan peluru Mortar (pitch sedikit naik).

**Cari:** `explosion medium` · `rocket explosion` · `grenade explosion`

**Prompt AI:**

```text
A medium rocket explosion: a punchy concussive blast with a deep low-end boom, a bright crack on the attack and a short rumbling tail with light debris, no glass breaking. Powerful but not cinematic-huge. 2.8 seconds. Isolated sound effect, mono, natural outdoor tail, no music, no voices.
```

---

## Missile Launcher

<a id="29"></a>
### 29. `missile.launch`

**P2** · 0,9 dtk · 2 varian · `missile/launch_0..1.ogg` · terdengar sampai 32 blok  
Satu misil diluncurkan (salvo sampai 12 berurutan).

**Cari:** `missile launch short` · `micro missile fire` · `small rocket launch`

**Prompt AI:**

```text
A small homing micro-missile launching from a tube in a rapid salvo: a short sharp pneumatic pop followed by a quick fizzing whoosh that decays fast, so twelve can fire in a row without turning to mud. No explosion. 0.9 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="30"></a>
### 30. `missile.reload`

**P2** · 0,5 dtk · 1 varian · `missile/reload.ogg` · terdengar sampai 16 blok  
Tabung misil diisi ulang.

**Cari:** `weapon reload click` · `mechanical latch clunk` · `magazine insert`

**Prompt AI:**

```text
A missile tube being reloaded: a short mechanical slide and a solid latch clunk as a new missile locks in. 0.5 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="31"></a>
### 31. `missile.explode`

**P2** · 1,6 dtk · 2 varian · `missile/explode_0..1.ogg` · terdengar sampai 48 blok  
Ledakan misil kecil (banyak sekaligus).

**Cari:** `small explosion` · `grenade pop explosion` · `short blast`

**Prompt AI:**

```text
A small missile explosion, part of a rapid salvo: a tight punchy blast with a quick crack and a short low thump, fast decay so many overlapping hits stay clear. 1.6 seconds. Isolated sound effect, mono, short natural tail, no music, no voices.
```

---

## Tesla Coil

<a id="32"></a>
### 32. `tesla.charge`

**P2** · 0,7 dtk · 1 varian · `tesla/charge.ogg` · terdengar sampai 24 blok  
Coil mengisi sebelum menyambar.

**Cari:** `tesla coil charge` · `high voltage buzz rising` · `electric charge up`

**Prompt AI:**

```text
A large Tesla coil charging up: a rising high-voltage electric buzz with crackling static building quickly to a peak. 0.7 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="33"></a>
### 33. `tesla.zap`

**P2** · 0,9 dtk · 2 varian · `tesla/zap_0..1.ogg` · terdengar sampai 48 blok  
Sambaran petir Tesla.

**Cari:** `tesla coil zap` · `electric arc discharge` · `lightning zap`

**Prompt AI:**

```text
A powerful Tesla coil lightning discharge: a violent sharp electric crack with buzzing arc sizzle and a snapping zap, like a contained lightning bolt striking a target. No thunder rumble. 0.9 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="34"></a>
### 34. `tesla.zap_tail`

**P3** · 1,4 dtk · 1 varian · `tesla/zap_tail.ogg` · terdengar sampai 96 blok  
Versi jauh sambaran Tesla.

**Cari:** `distant lightning crack` · `far electric discharge` · `distant thunder short`

**Prompt AI:**

```text
An electric lightning discharge, a crack with a short thunder-like rumble, heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 1.4 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

<a id="35"></a>
### 35. `tesla.crackle`

**P2** · 0,35 dtk · 2 varian · `tesla/crackle_0..1.ogg` · terdengar sampai 12 blok  
Percikan listrik kecil di sekitar coil. Juga charge Railgun dan Charging Station.

**Cari:** `electric crackle short` · `static sparks` · `electricity arcing`

**Prompt AI:**

```text
A short burst of quiet electric crackle: a few tiny static sparks snapping randomly, like electricity arcing across metal. No hum. 0.35 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Flamethrower

<a id="36"></a>
### 36. `flamethrower.ignite`

**P2** · 0,8 dtk · 1 varian · `flamethrower/ignite.ogg` · terdengar sampai 24 blok  
Flamethrower menyala. Juga api dari peluru Mortar.

**Cari:** `flamethrower ignite` · `gas burner ignition` · `fire whoosh ignite`

**Prompt AI:**

```text
A sci-fi flamethrower igniting: a sharp piezo igniter click followed by a fast gas whoosh as the flame bursts out. 0.8 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="37"></a>
### 37. `flamethrower.loop`

**P2** · 1 dtk · 1 varian · `flamethrower/loop.ogg` · terdengar sampai 24 blok  
Semburan api terus-menerus (loop).

**Cari:** `flamethrower loop` · `fire jet roar loop` · `gas torch loop`

**Prompt AI:**

```text
A flamethrower firing continuously: a steady roaring jet of burning fuel with turbulent flame rumble and hiss, constant intensity. 1 second. Perfectly seamless loop with no start or end transients. Dry, isolated, mono, no music, no voices.
```

<a id="38"></a>
### 38. `flamethrower.burning`

**P2** · 0,9 dtk · 1 varian · `flamethrower/burning.ogg` · terdengar sampai 12 blok  
Mob terbakar (burn custom). Juga di area api Mortar.

**Cari:** `fire sizzle` · `burning crackle small` · `flesh sizzle`

**Prompt AI:**

```text
A creature catching fire: a short crackling sizzle with small licking flames, quiet. No screams. 0.9 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Laser Rifle

<a id="39"></a>
### 39. `laser.charge`

**P2** · 2,5 dtk · 1 varian · `laser/charge.ogg` · terdengar sampai 24 blok  
Cahaya berkumpul di emitter (charge 2,5 dtk).

**Cari:** `laser charge up` · `sci-fi energy charge` · `power up whine`

**Prompt AI:**

```text
A sci-fi laser rifle turret charging: light gathering at the emitter, a smooth rising crystalline whine with a shimmering glassy resonance and a soft electric hum, accelerating toward the end. 2.5 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="40"></a>
### 40. `laser.fire`

**P2** · 1,2 dtk · 2 varian · `laser/fire_0..1.ogg` · terdengar sampai 48 blok  
Beam laser ditembakkan.

**Cari:** `laser beam shot` · `heavy laser blast` · `sci-fi laser fire`

**Prompt AI:**

```text
A heavy sci-fi laser beam discharge: an intense searing blast with a sharp bright attack, a sizzling hot electric burn and a deep resonant thump, decaying into a shimmering tail. Serious and powerful, not a toy pew. 1.2 seconds. Isolated sound effect, mono, no music, no voices.
```

<a id="41"></a>
### 41. `laser.fire_tail`

**P3** · 1,6 dtk · 1 varian · `laser/fire_tail.ogg` · terdengar sampai 96 blok  
Versi jauh tembakan laser.

**Cari:** `distant laser shot` · `far energy blast` · `laser echo`

**Prompt AI:**

```text
A heavy laser blast, a bright zap and thump, heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 1.6 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

---

## Workstation

<a id="42"></a>
### 42. `workstation.loop`

**P1** · 2 dtk · 1 varian · `workstation/loop.ogg` · terdengar sampai 16 blok  
Workstation sedang bekerja (loop).

**Cari:** `factory machine loop` · `sci-fi machinery loop` · `fabricator working loop`

**Prompt AI:**

```text
A compact sci-fi fabrication workstation at work: a steady low motor hum, a soft cooling fan and light rhythmic servo movements, clean high-tech industry, quiet ambient level. 2 seconds. Perfectly seamless loop with no start or end transients. Dry, isolated, mono, no music, no voices.
```

<a id="43"></a>
### 43. `workstation.weld`

**P2** · 0,5 dtk · 1 varian · `workstation/weld.ogg` · terdengar sampai 16 blok  
Percikan las saat merakit.

**Cari:** `welding spark short` · `arc welder burst` · `electric weld sizzle`

**Prompt AI:**

```text
A short burst of electric arc welding: crackling buzzing sizzle with tiny spark spatter. 0.5 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="44"></a>
### 44. `workstation.press`

**P2** · 0,7 dtk · 1 varian · `workstation/press.ogg` · terdengar sampai 16 blok  
Hentakan press saat merakit.

**Cari:** `hydraulic press stamp` · `metal stamping press` · `pneumatic press thump`

**Prompt AI:**

```text
A hydraulic press stamping a metal part: a short pneumatic hiss, then a heavy solid metallic thunk. 0.7 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="45"></a>
### 45. `workstation.done`

**P2** · 0,9 dtk · 1 varian · `workstation/done.ogg` · terdengar sampai 16 blok  
Kerajinan selesai.

**Cari:** `craft complete chime` · `machine finished ding` · `sci-fi success notification`

**Prompt AI:**

```text
A sci-fi machine finishing a job: a soft mechanical release clunk followed by a pleasant bright two-note completion chime. 0.9 seconds. Clean, isolated sound effect, mono, no music bed, no voices.
```

---

## Railgun

<a id="46"></a>
### 46. `railgun.charge`

**P2** · 3 dtk · 1 varian · `railgun/charge.ogg` · terdengar sampai 32 blok  
Railgun mengisi 3 dtk; kumparan menyala satu per satu.

**Cari:** `railgun charge` · `capacitor charging whine` · `electromagnetic charge up`

**Prompt AI:**

```text
A massive railgun turret charging: a deep electrical hum that swells into a rising high-pitched capacitor whine, a series of heavy relay clicks as coils energize one by one along the rails, and growing electric crackle near the end. Tense and powerful. 3 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="47"></a>
### 47. `railgun.fire`

**P2** · 1,8 dtk · 2 varian · `railgun/fire_0..1.ogg` · terdengar sampai 64 blok  
Tembakan Railgun.

**Cari:** `railgun shot` · `electromagnetic cannon fire` · `heavy sci-fi cannon blast`

**Prompt AI:**

```text
A railgun firing a metal slug: an enormous electromagnetic discharge with a violent supersonic crack, a deep bass thump that hits the chest and a sizzling electric whip tearing through the air. The heaviest weapon in the arsenal. 1.8 seconds. Isolated sound effect, mono, short natural tail, no music, no voices.
```

<a id="48"></a>
### 48. `railgun.fire_tail`

**P3** · 2,2 dtk · 1 varian · `railgun/fire_tail.ogg` · terdengar sampai 128 blok  
Versi jauh tembakan Railgun (sampai 128 blok).

**Cari:** `distant cannon shot` · `far artillery boom` · `distant sonic crack`

**Prompt AI:**

```text
A railgun shot, a supersonic crack and deep boom, heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 2.2 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

<a id="49"></a>
### 49. `railgun.impact`

**P2** · 1,5 dtk · 2 varian · `railgun/impact_0..1.ogg` · terdengar sampai 48 blok  
Slug Railgun kena target + shockwave.

**Cari:** `heavy impact shockwave` · `metal slug impact` · `heavy hit boom`

**Prompt AI:**

```text
A hypersonic railgun slug hitting its target: a heavy concussive impact slam with a shockwave whoomp, a brief electric crackle and scattering debris. 1.5 seconds. Isolated sound effect, mono, short natural tail, no music, no voices.
```

---

## Mortar

<a id="50"></a>
### 50. `mortar.fire`

**P2** · 1,4 dtk · 2 varian · `mortar/fire_0..1.ogg` · terdengar sampai 48 blok  
Mortar menembakkan peluru.

**Cari:** `mortar fire` · `mortar tube launch` · `artillery thump`

**Prompt AI:**

```text
A mortar turret firing a shell: a deep hollow tube 'thoonk' with a strong low-end punch and a short whoosh of the shell leaving the barrel. No explosion. 1.4 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="51"></a>
### 51. `mortar.fire_tail`

**P3** · 1,8 dtk · 1 varian · `mortar/fire_tail.ogg` · terdengar sampai 128 blok  
Versi jauh tembakan Mortar (sampai 128 blok).

**Cari:** `distant mortar` · `far artillery thump` · `distant cannon`

**Prompt AI:**

```text
A mortar shot, a deep hollow thump, heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 1.8 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

<a id="52"></a>
### 52. `mortar.whistle` (dihapus 10-17)

Tidak dipakai lagi: user memutuskan peluru Mortar jatuh tanpa suara. Event, file, subtitle dan generatornya dihapus. Catatan lama di bawah hanya arsip.

**P2** · 1,6 dtk · 1 varian · `mortar/whistle.ogg` · terdengar sampai 40 blok  
Siulan peluru Mortar yang sedang jatuh.

**Cari:** `incoming shell whistle` · `artillery whistle falling` · `bomb drop whistle`

**Prompt AI:**

```text
An incoming mortar shell: a descending airy whistle that falls in pitch as the shell drops, ending abruptly before impact. No explosion. 1.6 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Repulsor

<a id="53"></a>
### 53. `repulsor.charge`

**P2** · 0,6 dtk · 1 varian · `repulsor/charge.ogg` · terdengar sampai 24 blok  
Repulsor mengisi sebelum mendorong.

**Cari:** `force field charge` · `air pressure build up` · `energy charge short`

**Prompt AI:**

```text
A sci-fi force repulsor charging: a short rising hum with air being drawn in, a soft pressurized swell. 0.6 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="54"></a>
### 54. `repulsor.push`

**P2** · 0,9 dtk · 2 varian · `repulsor/push_0..1.ogg` · terdengar sampai 48 blok  
Dorongan kerucut Repulsor (tanpa damage).

**Cari:** `force push whoosh` · `air blast` · `sci-fi force wave`

**Prompt AI:**

```text
A sci-fi force repulsor blast: a powerful focused air-pressure whoomp with a cone-shaped rushing wind burst and a soft low thump. No explosion, no fire. 0.9 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="55"></a>
### 55. `repulsor.push_tail`

**P3** · 1,2 dtk · 1 varian · `repulsor/push_tail.ogg` · terdengar sampai 128 blok  
Versi jauh dorongan Repulsor.

**Cari:** `distant whoosh` · `far air blast` · `distant thump`

**Prompt AI:**

```text
A focused air-pressure blast, a whoomp, heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 1.2 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

---

## Repulsor Dome

<a id="56"></a>
### 56. `repulsor.dome_charge`

**P2** · 0,6 dtk · 1 varian · `repulsor/dome_charge.ogg` · terdengar sampai 24 blok  
Repulsor Dome mengisi sebelum meledakkan kubah.

**Cari:** `force field generator charge` · `deep hum rising` · `pressure build up`

**Prompt AI:**

```text
A large force-field generator charging: a deep rising hum with swirling air, building pressure for a big burst. 0.6 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="57"></a>
### 57. `repulsor.dome_burst`

**P2** · 2 dtk · 2 varian · `repulsor/dome_burst_0..1.ogg` · terdengar sampai 48 blok  
Kubah dorong ke segala arah (tanpa damage).

**Cari:** `shockwave blast` · `force field burst` · `sonic boom wave`

**Prompt AI:**

```text
A huge omnidirectional force-field burst: a deep powerful shockwave whoomp expanding outward, a rush of wind and rolling dust, with a soft electric shimmer. Pure force, no explosion, no fire. 2 seconds. Isolated sound effect, mono, natural tail, no music, no voices.
```

<a id="58"></a>
### 58. `repulsor.dome_burst_tail`

**P3** · 2,4 dtk · 1 varian · `repulsor/dome_burst_tail.ogg` · terdengar sampai 128 blok  
Versi jauh kubah Repulsor Dome (sampai 128 blok).

**Cari:** `distant shockwave` · `far boom wave` · `distant whoomp`

**Prompt AI:**

```text
A huge shockwave whoomp heard from far away: muffled and low-passed, no sharp close transient, followed by a soft rolling outdoor echo. 2.4 seconds. Isolated sound effect, mono, natural reverb tail, no music, no voices.
```

---

## Ion Rifle

<a id="59"></a>
### 59. `ion.fire`

**P2** · 0,6 dtk · 2 varian · `ion/fire_0..1.ogg` · terdengar sampai 48 blok  
Ion Rifle menembakkan peluru ion.

**Cari:** `ion cannon shot` · `sci-fi energy bolt fire` · `electric blaster shot`

**Prompt AI:**

```text
An ion rifle turret firing a fast ion bolt: a bright electric zap-thump with a crisp crackling snap and a short airy electric whoosh, cold blue energy feel, punchy and clean. 0.6 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="60"></a>
### 60. `ion.hit`

**P2** · 0,6 dtk · 2 varian · `ion/hit_0..1.ogg` · terdengar sampai 32 blok  
Inti ion terbentuk dan menyambar semua musuh di sekitarnya.

**Cari:** `electric discharge burst` · `electric arcs zap` · `ion impact crackle`

**Prompt AI:**

```text
An ion bolt hitting and releasing a burst of electric arcs to several nearby enemies at once: a sharp crackling electric discharge with quick buzzing zaps radiating outward, fading fast. 0.6 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Plasma Repeater

<a id="61"></a>
### 61. `plasma_repeater.fire`

**P2** · 0,3 dtk · 3 varian · `plasma/repeater_fire_0..2.ogg` · terdengar sampai 32 blok  
Satu tembakan bola plasma (4 per detik).

**Cari:** `plasma gun shot` · `sci-fi blaster pew heavy` · `plasma rifle fire`

**Prompt AI:**

```text
One shot of a plasma repeater turret: a short thick 'thoom' of a glowing plasma ball being launched, warm bubbling energy with a soft electric edge, punchy with a quick decay so it repeats cleanly at four shots per second. 0.3 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="62"></a>
### 62. `plasma.hit_small`

**P2** · 0,4 dtk · 2 varian · `plasma/hit_small_0..1.ogg` · terdengar sampai 16 blok  
Bola plasma Repeater kena dan memercik.

**Cari:** `plasma impact` · `energy splat sizzle` · `small energy explosion`

**Prompt AI:**

```text
A small plasma ball impact: a hot wet sizzling splat with a tiny energy pop. 0.4 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="63"></a>
### 63. `plasma.vent`

**P2** · 1,5 dtk · 1 varian · `plasma/vent.ogg` · terdengar sampai 16 blok  
Plasma Repeater overheat dan vent.

**Cari:** `steam vent hiss` · `overheat vent sci-fi` · `pressure release hiss`

**Prompt AI:**

```text
A plasma weapon venting excess heat: a long pressurized steam hiss with a hot electric hum fading out and hot metal ticking. 1.5 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Plasma Cannon

<a id="64"></a>
### 64. `plasma_cannon.charge`

**P2** · 1 dtk · 1 varian · `plasma/cannon_charge.ogg` · terdengar sampai 24 blok  
Bola plasma besar tumbuh di moncong (charge 1 dtk).

**Cari:** `energy charge up deep` · `plasma charge` · `power build up rumble`

**Prompt AI:**

```text
A plasma cannon charging a large plasma ball: a rising bubbling roar of contained energy with a deep throbbing hum and swirling intake, building to a peak. 1 second. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="65"></a>
### 65. `plasma_cannon.fire`

**P2** · 1,4 dtk · 2 varian · `plasma/cannon_fire_0..1.ogg` · terdengar sampai 64 blok  
Plasma Cannon menembakkan bola besar yang lambat.

**Cari:** `plasma cannon shot` · `heavy energy cannon fire` · `sci-fi cannon whoomp`

**Prompt AI:**

```text
A plasma cannon firing a huge slow plasma ball: a heavy deep 'whumm' launch with a thick warm energy roar and a pulsing hum as the ball leaves the barrel. 1.4 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="66"></a>
### 66. `plasma_cannon.hit`

**P2** · 1,6 dtk · 2 varian · `plasma/cannon_hit_0..1.ogg` · terdengar sampai 48 blok  
Bola besar meledak (gaya BFG 9000): awan plasma hijau radius 4 blok.

**Cari:** `plasma explosion` · `energy blast big` · `bfg explosion`

**Prompt AI:**

```text
A huge plasma explosion like a sci-fi BFG blast: a deep concussive whoomp with a bright energetic crackle on the attack, a roaring wash of searing plasma that swells and rolls outward, then a fizzing, sizzling fade. Massive and satisfying, not a fiery chemical explosion. 1.6 seconds. Isolated sound effect, mono, short natural tail, no music, no voices.
```

---

## Turret Control Hub

<a id="67"></a>
### 67. `control_hub.online`

**P2** · 1,2 dtk · 1 varian · `control_hub/online.ogg` · terdengar sampai 24 blok  
Hub jadi atau FE kembali: hub menyala.

**Cari:** `sci-fi system online` · `power up chime` · `servo startup`

**Prompt AI:**

```text
A sci-fi command station coming online: a short servo whirr under two rising clean electronic chimes, confident and bright. 1.2 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="68"></a>
### 68. `control_hub.offline`

**P2** · 1 dtk · 1 varian · `control_hub/offline.ogg` · terdengar sampai 24 blok  
FE habis: hub mati.

**Cari:** `power down sci-fi` · `system shutdown` · `relay click power off`

**Prompt AI:**

```text
A sci-fi console losing power: a falling electronic tone sliding down with a soft relay click at the start, short and clear. 1 second. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="69"></a>
### 69. `control_hub.dish_loop`

**P2** · 3 dtk · 1 varian · `control_hub/dish_loop.ogg` · terdengar sampai 12 blok  
Dish satelit berputar saat hub online.

**Cari:** `radar dish motor loop` · `servo hum loop` · `antenna rotator`

**Prompt AI:**

```text
A satellite dish slowly rotating on a motorized mount: a low steady electrical hum with a soft rhythmic servo whirr, seamless loop. 3 seconds. Close-mic, dry, isolated sound effect, mono, seamless loop, no music, no voices.
```

<a id="70"></a>
### 70. `control_hub.ui_select`

**P3** · 0,12 dtk · 1 varian · `control_hub/ui_select.ogg` · GUI (tanpa jarak)  
Klik/pilih turret di layar hub.

**Cari:** `ui beep short` · `sci-fi interface click`

**Prompt AI:**

```text
A tiny clean sci-fi interface beep for selecting an item on a tactical map, very short. 0.12 seconds. Dry, isolated UI sound, mono, no music, no voices.
```

---

## Turret early game

Rustik: kayu, pegas, tali, udara; bukan senjata api atau energi. Tanpa hum idle dan tanpa suara proyektil kena (keputusan
user), kecuali panah Arrow Launcher: bunyi kena/menancap/cebur vanilla (user 10-27). Tanpa versi jauh (`_tail`): pemain di atas 32 blok mendengar suara tembakan yang sama, lebih pelan.

<a id="71"></a>
### 71. `cobblestone.fire`

**P2** · 0,6 dtk · 2 varian · `cobblestone/fire_0..1.ogg` · terdengar sampai 16 blok  
Cobblestone Turret melontar batu: meriam pegas pendek di pivot kayu, pegas tertekan lalu lepas (tiap 0,75 dtk). *Sudah diganti (10-27): `cobblestone_fire.wav` (SFX generator, prompt di bawah); take Omni sebelumnya terdengar seperti gerbang didobrak.*

**Cari:** `catapult release wood` · `spring launch thunk` · `rock throw whoosh`

**Prompt AI:**

```text
A small spring catapult releasing: a sharp springy metallic twang and a light, quick wooden clack of the release arm, then a short airy whoosh of a fist-sized stone flying away. Light, snappy and tight, a small mechanism, not heavy: no boom, no thud, no impact, no gunpowder. Realistic Foley, close-mic, dry, isolated sound effect, mono, no music, no voices, no reverb.
```

<a id="72"></a>
### 72. `snowball.fire`

**P2** · 0,2 dtk · 3 varian · `snowball/fire_0..2.ogg` · terdengar sampai 16 blok  
Snowball Repeater: drum 4 laras diputar engkol, satu bola salju tiap tembakan (5 per detik). *Sudah diganti (10-27): `snowball_generated.wav` (Gemini Omni).*

**Cari:** `snowball throw` · `soft thump pop` · `ratchet click`

**Prompt AI:**

```text
One shot of a hand-cranked snowball repeater: a soft muffled 'fwump' of packed snow pushed out of a wooden barrel with a quick ratchet click of the crank. Light and short so it repeats cleanly five times a second. 0.2 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="73"></a>
### 73. `potato.fire`

**P2** · 0,8 dtk · 2 varian · `potato/fire_0..1.ogg` · terdengar sampai 16 blok  
Potato Shotgun (spud gun): pipa besi gemuk melepas tekanan, 5 potongan kentang keluar sekaligus (tiap 1,5 dtk). *Sudah diganti (10-27): `potato_generated.wav` (Gemini Omni).*

**Cari:** `potato cannon` · `air cannon pop` · `pneumatic release`

**Prompt AI:**

```text
A homemade potato cannon firing: a hollow, deep pneumatic 'foomp' out of a thick iron pipe, a bassy pop with a short ringing pipe resonance, followed by a hiss of escaping air. Crude and mechanical, no gunpowder. 0.8 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="74"></a>
### 74. `arrow_launcher.fire`

**P2** · 0,9 dtk · 2 varian · `arrow_launcher/fire_0..1.ogg` · terdengar sampai 16 blok  
Arrow Launcher: rak balista 6 panah, enam tali menyentak bersamaan dan melepas satu volley (tiap 2,5 dtk). *Sudah diganti (10-27): `arrow_generated.wav` (Gemini Omni, volley 3 dan 4).*

**Cari:** `ballista release` · `crossbow shot` · `bow string twang`

**Prompt AI:**

```text
A small wooden ballista rack loosing six arrows at once: several taut bowstrings snapping together into one deep thrumming twang, a hard wooden thunk of the frame, and a quick rush of arrows leaving. 0.9 seconds. Close-mic, dry, isolated sound effect, mono, no music, no voices.
```

<a id="75"></a>
### 75. `makeshift_base.place`

**P2** · 0,8 dtk · 1 varian · `makeshift_base/place.ogg` · terdengar sampai 16 blok  
Makeshift Turret Base dipasang, atau modul senjata dipasang di atasnya: papan kayu berderit (pengganti `turret.deploy` di base ini). *Sudah diganti (10-27): `makeshift_base_place.wav` (SFX generator, prompt di bawah).*

**Cari:** `wood creak` · `wooden crate set down` · `plank creak`

**Prompt AI:**

```text
A heavy wooden crate reinforced with iron straps set down firmly on a stone floor: one dull, solid wooden knock with a faint rattle of the iron straps, then a short creak of planks and joints settling under the weight. Realistic Foley, close-mic, dry, isolated sound effect, mono, no music, no voices, no reverb.
```

<a id="76"></a>
### 76. `makeshift_base.destroyed`

**P3** · 1,6 dtk · 1 varian · `makeshift_base/destroyed.ogg` · terdengar sampai 16 blok  
Makeshift Turret Base hancur (HP 0): kayu remuk dan pecah jadi rongsokan, tanpa ledakan energi. *Sudah diganti (10-27): `makeshift_base_destroyed.wav` (SFX generator, prompt di bawah).*

**Cari:** `wood break crash` · `crate smash` · `wood splinter`

**Prompt AI:**

```text
A wooden crate platform with iron straps smashed apart: a heavy crunching thud, planks cracking and splintering, then loose boards and bits of scrap iron clattering and settling on a stone floor. No explosion, no fire, no glass. Realistic Foley, close-mic, dry, isolated sound effect, mono, no music, no voices.
```

---

## Javelin Missile

Turret 3x3 di Fortress Turret Base (0.5.0): satu rudal besar tiap 8 detik, naik tegak lurus dari silo sampai hilang dari
pandangan lalu menukik tegak lurus ke kerumunan musuh. Suara besar dan berat; tanpa versi jauh sendiri (`launch` memakai
`rocket.launch_tail` di atas 32 blok).

<a id="77"></a>
### 77. `javelin.launch`

**P2** · 2,2 dtk · 2 varian · `javelin/launch_0..1.ogg` · terdengar sampai 64 blok  
Peluncuran dingin dari silo vertikal: gas mendorong rudal keluar, lalu mesin menyala di atas silo. *Sudah diganti (10-27): SFX generator, `javeline_launch.wav` + `javelin_launch_2.wav`.*

**Cari:** `missile launch` · `vertical launch system` · `rocket ignition roar`

**Prompt AI:**

```text
A large missile cold-launched from a vertical steel silo: a deep pneumatic boom of gas punching it out of the tube, a short rushing hiss, then the rocket motor igniting into a ragged, crackling roar that climbs away. Powerful, modern military sci-fi. Realistic, close and clear, isolated sound effect, no music, no voices.
```

<a id="78"></a>
### 78. `javelin.fly`

**P2** · 1 dtk · 1 varian · loop · `javelin/fly.ogg` · terdengar sampai 96 blok  
Raungan mesin rudal yang naik tegak lurus; suaranya ikut rudal ke atas sampai hilang dari pandangan (~2 dtk), lalu terus naik dan memudar 2 dtk (user 10-27: dulu terpotong). *Sudah diganti (10-27): SFX generator, `javelin_fly.wav`, loop 3,65 dtk.*

**Cari:** `rocket engine loop` · `missile motor roar` · `jet thrust loop`

**Prompt AI:**

```text
A steady roar of a big rocket motor in flight, heard from below: deep rumbling thrust with a crackling, fluttering edge. Constant from start to end: no ignition, no fade, no pass-by. Realistic, isolated sound effect, no music, no voices.
```

<a id="79"></a>
### 79. `javelin.dive`

**P2** · 1,1 dtk · 1 varian · `javelin/dive.ogg` · terdengar sampai 96 blok  
Rudal menukik tegak lurus ke target (~1 dtk): siulan jatuh yang meninggi dan makin keras; game menaikkan pitch-nya juga. *Sudah diganti (10-27): SFX generator, `javeline_dive.wav`.*

**Cari:** `falling bomb whistle` · `incoming missile` · `shell whistle`

**Prompt AI:**

```text
An incoming missile diving straight down from high above: a falling shriek of rushing air that rises in pitch and swells louder, cut off abruptly at the end. No explosion. Realistic, isolated sound effect, no music, no voices.
```

<a id="80"></a>
### 80. `javelin.explode`

**P2** · 3,8 dtk · 2 varian · `javelin/explode_0..1.ogg` · terdengar sampai 96 blok  
Tumbukan rudal Javelin: ledakan besar (radius 6 blok) dengan gemuruh panjang. *Sudah diganti (10-27): SFX generator, `javelin_explode_1.wav` + `javeline_explode_2.wav`.*

**Cari:** `big explosion` · `missile impact` · `artillery explosion rumble`

**Prompt AI:**

```text
A huge missile warhead exploding on the ground: a sharp crack and a massive deep boom, a blast of dirt and debris raining down, then a long rolling rumble fading out. Bigger and deeper than a rocket explosion. Realistic, cinematic, isolated sound effect, no music, no voices.
```

<a id="92"></a>
### 92. `javelin.doors_open`

**P2** · 1,8 dtk · 1 varian · `javelin/doors_open.ogg` · terdengar sampai 32 blok  
Pintu silo (blast doors) mulai membuka saat turret mendapat target (ayunan 0,4 dtk); tetap terbuka di antara tembakan. *Sudah diganti (10-27): SFX generator, `javelin_door_open.wav`.*

**Cari:** `blast door open` · `hydraulic hatch` · `silo door`

**Prompt AI:**

```text
Heavy armoured blast doors on top of a missile silo swinging open: a sharp hydraulic hiss, a short mechanical servo whine and a deep metallic clunk as they lock fully open. Heavy military sci-fi. Realistic, isolated sound effect, no music, no voices.
```

<a id="93"></a>
### 93. `javelin.doors_close`

**P2** · 1,8 dtk · 1 varian · `javelin/doors_close.ogg` · terdengar sampai 32 blok  
Pintu silo mulai menutup saat turret kembali idle. *Sudah diganti (10-27): SFX generator, `javeline_door_close.wav`.*

**Cari:** `blast door close` · `heavy hatch slam` · `metal door slam`

**Prompt AI:**

```text
Heavy armoured blast doors of a missile silo swinging shut: a short hydraulic hiss and servo whine, ending in a heavy, deep metallic slam as they seal. Realistic, isolated sound effect, no music, no voices.
```

---

## Brood Cannon

Turret 3x3 di Fortress Turret Base (0.5.0): meriam pendek gemuk melontar kapsul tiap 6 detik; kapsul mendarat, kelopaknya
membuka, dan tiga laba-laba robot keluar. Mekanis dan pneumatik, bukan api. Tanpa versi jauh sendiri (`fire` memakai
`mortar.fire_tail` di atas 32 blok).

<a id="81"></a>
### 81. `brood.fire`

**P2** · 1,2 dtk · 2 varian · `brood/fire_0..1.ogg` · terdengar sampai 48 blok  
Meriam Induk menembakkan kapsul: hentakan pneumatik dalam dari laras gemuk, desis gas singkat. *Sudah diganti (10-27): SFX generator, `brood_fire_1.wav` + `brood_fire_2.wav`.*

**Cari:** `pneumatic cannon` · `air cannon thump` · `compressed air launch`

**Prompt AI:**

```text
A short, fat pneumatic cannon launching a heavy metal canister: a deep hollow 'thoomp' of compressed gas, a brief metallic ring of the thick barrel and a short hiss of venting air. No gunpowder, no explosion. Realistic sci-fi, isolated sound effect, no music, no voices.
```

<a id="82"></a>
### 82. `brood.capsule_land`

**P2** · 0,7 dtk · 1 varian · `brood/capsule_land.ogg` · terdengar sampai 32 blok  
Kapsul lapis baja jatuh ke tanah: dentum tumpul lalu denting logam pendek. *Sudah diganti (10-27): SFX generator, `brood_capsule_land.wav`.*

**Cari:** `metal canister drop` · `heavy object land` · `metal thud`

**Prompt AI:**

```text
A heavy armoured metal pod slamming into dirt: a dull solid impact, a short metallic clank of its shell and a little rattle. No explosion. Realistic, isolated sound effect, no music, no voices.
```

<a id="83"></a>
### 83. `brood.capsule_open`

**P2** · 1 dtk · 2 varian · `brood/capsule_open_0..1.ogg` · terdengar sampai 32 blok  
Kelopak kapsul membuka: desis hidrolik, lalu tiga klik saat kelopak terkunci. *Sudah diganti (10-27): SFX generator, `brood_capsule_open.wav`. Sejak 0.6.8 (12-25, cangkangnya pecah) lewat `pod_sfx()` (`cut_sfx.py --only pod`): tiga retakan es katalog yang diturunkan 5–9 st, letupan, dentum pelan, dan desis take user 11 dB di bawah; clean, "a squishy wet squelch" z +3,3, -17,5 LUFS.*

**Cari:** `hydraulic hiss` · `pod opening` · `mechanical latch click`

**Prompt AI:**

```text
A small armoured metal pod opening like a flower: a sharp hiss of hydraulic gas, then three quick metallic clicks as its petals lock open. Clean sci-fi mechanism. Realistic, isolated sound effect, no music, no voices.
```

<a id="84"></a>
### 84. `brood_spider.bite`

**P2** · 0,3 dtk · 2 varian · `brood/spider_bite_0..1.ogg` · terdengar sampai 16 blok  
Laba-laba robot menggigit: tusukan jarum, klik logam cepat dan bunyi tumpul. *Sudah diganti (10-27): SFX generator, `brood_spider_bite_1.wav` + `_2`.*

**Cari:** `robot bite` · `needle stab` · `mechanical snap`

**Prompt AI:**

```text
A small robot spider stabbing with metal needle fangs: one quick sharp metallic snap and a short dull thunk, very short. Not organic: no growl, no hiss. Isolated sound effect, no music, no voices.
```

<a id="85"></a>
### 85. `brood_spider.burst`

**P2** · 1 dtk · 2 varian · `brood/spider_burst_0..1.ogg` · terdengar sampai 32 blok  
Laba-laba robot mati dan meledak kecil: letupan tajam dan kepingan logam berdenting. *Sudah diganti (10-27): SFX generator, `brood_spider_burst.wav` + `_2`.*

**Cari:** `small explosion` · `robot destroyed` · `metal debris`

**Prompt AI:**

```text
A small robot spider blowing apart: a sharp compact pop of a small charge, then a short rattle of tiny metal parts scattering on the ground. Small, not a big explosion. Realistic, isolated sound effect, no music, no voices.
```

---

## Hive Carrier

Turret 3x3 di Fortress Turret Base (0.5.0): hanggar segi enam yang mengirim gelombang tiga drone tempur tiap 30 detik.
Drone kecil bertenaga kipas: dengung ringan, tembakan kecil yang cepat (10 per detik, jadi harus pendek dan tidak
melelahkan), dan ledakan saat menukik kamikaze.

<a id="86"></a>
### 86. `hive.launch`

**P2** · 1,6 dtk · 1 varian · `hive/launch.ogg` · terdengar sampai 32 blok  
Pintu ruang luncur bergeser dan tiga drone lepas landas: gesekan hidrolik, lalu desing kipas yang naik. *Sudah diganti (10-27): SFX generator, `hive_launch.wav`.*

**Cari:** `drone takeoff` · `hangar door slide` · `quadcopter spin up`

**Prompt AI:**

```text
Three small combat drones lifting off from a hexagonal hangar: a short hydraulic hiss of sliding bay doors, then several small ducted fans spinning up into a rising whir. Realistic sci-fi, isolated sound effect, no music, no voices.
```

<a id="87"></a>
### 87. `hive_drone.hum`

**P2** · 1 dtk · 1 varian · loop · `hive/drone_hum.ogg` · terdengar sampai 16 blok  
Dengung kipas satu drone yang melayang; game memutar paling banyak tiga sekaligus. *Sudah diganti (10-27): SFX generator, `hive_drone_hum.wav`, loop 3,65 dtk.*

**Cari:** `quadcopter loop` · `drone hover loop` · `small fan hum`

**Prompt AI:**

```text
A small quadcopter combat drone hovering in place: a steady buzzing whir of four small ducted fans with a gentle beat. Constant from start to end: no spin-up, no fade, no pass-by. Isolated sound effect, no music, no voices.
```

<a id="88"></a>
### 88. `hive_drone.shot`

**P2** · 0,09 dtk · 2 varian · `hive/drone_shot_0..1.ogg` · terdengar sampai 24 blok  
Satu tembakan senapan kecil di dagu drone (10 per detik sejak 10-27, dulu 4). *Sudah diganti (10-27): SFX generator, `hive_drone_shot.wav` (senapan mesin 11,7/dtk, dua tembakan).*

**Cari:** `small gun shot` · `drone gun` · `light rifle shot`

**Prompt AI:**

```text
One single shot of a small light machine gun on a drone: a short sharp crack with a tiny punch, dry and very quick, no echo, no tail. Only one shot. Isolated sound effect, no music, no voices.
```

<a id="89"></a>
### 89. `hive_drone.kamikaze`

**P2** · 1,6 dtk · 2 varian · `hive/drone_kamikaze_0..1.ogg` · terdengar sampai 48 blok  
Drone menukik ke musuh: desing yang meninggi, lalu ledakan tajam. *Sudah diganti (10-27): SFX generator, `hive_drone_kamikaze_1.wav` + `_2`.*

**Cari:** `drone dive explosion` · `kamikaze drone` · `small explosion`

**Prompt AI:**

```text
A small drone diving into its target: a short rising whine of its fans, then a sharp compact explosion with a rattle of metal debris. Realistic, isolated sound effect, no music, no voices.
```

<a id="90"></a>
### 90. `research.complete`

**P2** · 0,8 dtk · 1 varian · `research/complete.ogg` · hanya untuk pemain yang meriset (tanpa jarak)  
Riset selesai di Turret Codex: denting naik dua nada yang lembut.

**Cari:** `ui unlock chime` · `tech unlocked` · `research complete`

**Prompt AI:**

```text
A soft futuristic interface chime for unlocking a new technology: two quick rising notes with a light digital shimmer, clean and satisfying, not loud. 0.8 seconds. Dry, isolated sound effect, mono, no music, no voices.
```

<a id="91"></a>
### 91. `brood_spider.leap`

**P2** · 0,35 dtk · 1 varian · `brood/spider_leap.ogg` · terdengar sampai 16 blok  
Laba-laba robot melompat ke mangsanya (juga lompatan terakhir saat HP habis): tendangan hidrolik tajam lalu desing pendek. *Sudah diganti (10-27): SFX generator, `brood_spider_leap.wav`.*

**Cari:** `robot jump` · `servo leap` · `mechanical spring jump`

**Prompt AI:**

```text
A small robot spider leaping: a sharp hydraulic kick of its metal legs and a short rising whoosh through the air, quick and light. Isolated sound effect, no music, no voices.
```

<a id="94"></a>
### 94. `brood_spider.step`

**P2** · 0,18 dtk · 4 varian · `brood/spider_step_0..3.ogg` · terdengar sampai 12 blok  
Kaki laba-laba robot berderap, satu per langkah saat berjalan atau memanjat; pelan (volume 0,35) karena belasan bisa jalan bersamaan. *Sudah diganti (10-27): SFX generator, `brood_spider_step.wav`, 4 potong.*

**Cari:** `robot spider walk` · `metal legs skitter` · `mechanical footsteps`

**Prompt AI:**

```text
A small robot spider scuttling across a stone floor: rapid light metallic taps of six thin steel legs in a quick skittering rhythm, with a faint servo whir under it. Light and quiet, a small machine, not organic: no hissing, no squeaks. Steady from start to end. Realistic, close-mic, isolated sound effect, no music, no voices.
```

