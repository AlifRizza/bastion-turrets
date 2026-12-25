# Daftar turret (2026-12-25, 0.6.9)

Nama baru sejak 0.6.0 (naming overhaul, user 2026-12-12): Mk1/Mk2 = nama senjata singkat + Mk, Mk3 = [codename] [tipe], tanpa kata "Turret"; sama di en_us dan id_id. ID item tidak berubah; di 0.6.x tooltip menulis "Formerly: <nama lama>".

| # | Nama | Nama lama (s/d 0.5.x) | ID item | Base | Serangan | Efek |
|---|---|---|---|---|---|---|
| 1 | Cobble Slinger | Cobblestone Turret | `cobblestone_turret` | Makeshift | lemparan batu, 3 dmg tiap 0,75 dtk, 16 blok | – |
| 2 | Snow Repeater | Snowball Repeater | `snowball_repeater` | Makeshift | bola salju beruntun, 1,5 dmg, 5 per dtk, 14 blok | – |
| 3 | Spud Blaster | Potato Shotgun | `potato_shotgun` | Makeshift | 5 potongan kentang menyebar, 2 dmg masing-masing, tiap 1,5 dtk, 10 blok | – |
| 4 | Volley Launcher | Arrow Launcher | `arrow_launcher` | Makeshift | 6 panah dilontarkan melengkung (lewat tembok), satu di kaki target dan sisanya melingkar 1,5 blok di sekitarnya, 3 dmg, tiap 2,5 dtk, 32 blok, hanya target darat | efek jenis panah yang dipakai (panah spectral: Glowing 10 dtk) |
| 5 | Sentry Mk1 | Gun Turret | `gun_turret` | 1x1 | satu peluru akurat, 7 dmg tiap 0,6 dtk, 32 blok | Precision Lock: tembakan pertama setelah 1 dtk membidik target yang sama ×1,5, headshot ×1,5 lagi |
| 6 | Gatling Mk1 | Machine Gun Turret | `machine_gun_turret` | 1x1 | laras putar dengan spin-up, 2,5 dmg, 12 per dtk, 24 blok | Slowness; sebaran melebar saat panas |
| 7 | Gatling Mk2 | Machine Gun Turret Mk2 | `machine_gun_turret_mk2` | 1x1 | seperti Gatling Mk1, 3,5 dmg | Slowness; sebaran melebar saat panas |
| 8 | Scattergun Mk1 | Shotgun Turret | `shotgun_turret` | 1x1 | 8 pelet, 5 dmg masing-masing (turun sampai 40% di 6–12 blok), tiap 1,2 dtk, 12 blok | knockback |
| 9 | Scattergun Mk2 | Shotgun Turret Mk2 | `shotgun_turret_mk2` | 1x1 | seperti Scattergun Mk1, 7 dmg per pelet | knockback |
| 10 | Longshot Mk1 | Sniper Turret | `sniper_turret` | 1x1 | charge 1,5 dtk, satu peluru berat 24 dmg, 64 blok | tembus 1 target tambahan |
| 11 | Salvo Pod Mk1 | Rocket Launcher Turret | `rocket_launcher_turret` | 1x1 | roket lurus 8 dmg + ledakan 12 dmg radius 3,5, tiap 1,8 dtk, 40 blok; mode tunggal atau salvo 4 roket | knockback; ledakan hanya melukai target sah |
| 12 | Incinerator Mk1 | Flamethrower Turret | `flamethrower_turret` | 1x1 | kerucut api ±16°, 8 blok, 1,2 dmg tiap 0,1 dtk | terbakar 3 dmg/dtk selama 4 dtk |
| 13 | Beam Lance Mk1 | Laser Rifle Turret | `laser_rifle_turret` | 1x1 | charge 2,5 dtk, satu sinar 28 dmg, 40 blok | tembus semua target di satu garis, berhenti di blok |
| 14 | Repulsor Mk1 | Repulsor | `repulsor_turret` | 1x1 | gelombang dorong kerucut ±35°, 5 blok, tanpa damage, pakai FE | knockback 4 blok di tepi, tambah 1 tiap blok lebih dekat; terangkat |
| 15 | Ion Projector Mk1 | Ion Rifle Turret | `ion_rifle_turret` | 1x1 | bolt ion 8 dmg tiap 0,8 dtk, 32 blok, pakai FE | medan ion: target lain dalam 3 blok kena 5 dmg (tembus tembok) |
| 16 | Plasma Repeater Mk1 | Plasma Repeater Turret | `plasma_repeater_turret` | 1x1 | bola plasma beruntun 5 dmg, 4 per dtk, 24 blok | splash 3 dmg radius 1,2; panas; Superheated maks 5 stack: tiap stack armor −8% dan semua damage ke target +5%, hilang 5 dtk setelah hit terakhir |
| 17 | Hellfire Mortar Mk1 | Mortar Turret | `mortar_turret` | Large 2x2 | peluru melengkung tinggi 20 dmg radius 1,5, tiap 3 dtk, 40 blok, hanya target darat, tanpa lead | api bundar radius 2 selama 5 dtk yang membakar siapa pun di dalamnya (3 dmg/dtk, 3 dtk) |
| 18 | Railgun Mk1 | Railgun Turret | `railgun_turret` | Large 2x2 | charge 3 dtk, slug 60 dmg, 80 blok, pakai Rail Slug + FE, selalu memilih target terbesar | abaikan armor, ×2 ke boss, gelombang kejut melempar target dalam 4 blok |
| 19 | Tesla Coil Mk1 | Tesla Coil Turret | `tesla_turret` | Large 2x2 | charge 0,6 dtk, 5 petir 10 dmg ke target acak dalam 16 blok (maks 2 per target), tidak berputar, pakai FE | – |
| 20 | Plasma Cannon Mk1 | Plasma Cannon Turret | `plasma_cannon_turret` | Large 2x2 | charge 1 dtk, bola plasma lambat 18 dmg, tiap 2,5 dtk, 40 blok (min 4) | di titik kena medannya runtuh: semua target sah dalam 4 blok disedot jadi satu selama 0,4 dtk, lalu ledakan 14 dmg radius 4 (7 di tepi); Ionized Searing: 3 dmg/dtk menembus armor 3 dtk, gerak −30%; boss tidak ditarik |
| 21 | Hydra Missile Pod Mk1 | Missile Launcher Turret | `missile_launcher_turret` | Large 2x2 | 12 rudal pelacak dari 2 pod, 7 dmg + splash 6 radius 2,2, 48 blok; mode tunggal atau salvo 12 yang dibagi ke semua target | homing; knockback |
| 22 | Repulsor Dome *(Mk3 Repulsor)* | – | `repulsor_dome_turret` | Large 2x2 | kubah dorong ke segala arah, 9 blok, tanpa damage, pakai FE, maks 64 target | knockback 6 blok di tepi, makin dekat makin kuat; tembus tembok; memantulkan proyektil musuh dalam 9 blok (8 muatan, 8 per dtk, 200 FE) |
| 23 | Vulcan Autocannon *(Mk3 Gatling)* | Autocannon Turret | `autocannon_turret` | Large 2x2 | 3 laras putar berat, 8 dmg, 8,5 per dtk, 32 blok | Slowness II; panas |
| 24 | Hellstorm Flak Cannon *(Mk3 Scattergun)* | Flak Cannon Turret | `flak_cannon_turret` | Large 2x2 | 12 pelet 5 dmg, tiap 1,5 dtk, 20 blok | tiap pelet meledak kecil 6 dmg radius 1,5 (hanya target sah) |
| 25 | Interceptor Mk1 | Anti-Air Turret | `anti_air_turret` | Large 2x2 | 4 laras bergantian, 12 dmg, 3,5 per dtk, 40 blok, hanya mob terbang | – |
| 26 | Javelin | Javelin Missile Turret | `javelin_turret` | Fortress 3x3 | satu rudal naik tinggi lalu menukik ke kerumunan darat terpadat, 40 dmg, tiap 8 dtk, 48 blok, pakai FE, butuh langit terbuka | ledakan radius 6 (15 dmg di tepi) |
| 27 | Broodmother Cannon | Brood Cannon Turret | `brood_cannon_turret` | Fortress 3x3 | melontarkan kapsul berisi 3 laba-laba robot (maks 12 aktif), kapsul 10 dmg, tiap 6 dtk, pakai FE | laba-laba menggigit 8 dmg dan meledak saat mati (15 dmg radius 4) |
| 28 | Hive Carrier | Hive Carrier Turret | `hive_carrier_turret` | Fortress 3x3 | gelombang 3 drone (maks 9) tiap 15 dtk, patroli 64 blok, menembak 3,5 dmg | drone yang hampir hancur menabrak: 15 dmg radius 4,5 |
| 29 | Incinerator Mk2 | Flamethrower Turret Mk2 | `flamethrower_turret_mk2` | 1x1 | kerucut api ±22°, 11 blok, 1,2 dmg tiap 0,1 dtk | terbakar 3 dmg/dtk selama 4 dtk |
| 30 | Blue Inferno *(Mk3 Incinerator)* | – | `blue_inferno_turret` | Large 2x2 | api biru, kerucut ±28°, 14 blok, 2,0 dmg tiap 0,1 dtk | terbakar api biru 5 dmg/dtk selama 4 dtk |
| 31 | Beam Lance Mk2 | Laser Rifle Turret Mk2 | `laser_rifle_turret_mk2` | 1x1 | seperti Beam Lance Mk1, 39 dmg | tembus semua target di satu garis, berhenti di blok |
| 32 | Laser Scythe *(Mk3 Beam Lance)* | – | `laser_scythe_turret` | Large 2x2 | charge 2 dtk, lalu sinar menyapu dari target ke satu sisi lalu ke sisi lain (±40°) selama 1 dtk, 20 dmg tiap tick sinar menyentuh target, maks 6 kali per target per sapuan (mob lebar atau dekat kena lebih sering), tiap 5 dtk, 40 blok | tembus semua target, berhenti di blok |
| 33 | Sentry Mk2 | Gun Turret Mk2 | `gun_turret_mk2` | 1x1 | seperti Sentry Mk1, 10 dmg | Precision Lock ×1,5, headshot ×1,5 lagi |
| 34 | Executioner Rifle *(Mk3 Sentry)* | Executioner | `executioner_turret` | Large 2x2 | satu peluru akurat, 14 dmg tiap 0,6 dtk, 40 blok, peluru 8 blok/tick | Execute: target dengan darah di bawah 30% kena ×3 per hit (termasuk boss), ditumpuk dengan Precision Lock dan headshot (maks 94,5) |
| 35 | Interceptor Mk2 | Anti-Air Turret Mk2 | `anti_air_turret_mk2` | Large 2x2 | seperti Interceptor Mk1, 16 dmg | hanya mob terbang (dummy hanya bila ≥ 10 blok di atas) |
| 36 | Aegis Skyguard *(Mk3 Interceptor)* | Skyguard | `skyguard_turret` | Fortress 3x3 | 3 pod yang membidik dan menembak sendiri-sendiri, tiap pod 16 dmg tiap 0,4 dtk dari 2 laras bergantian, 48 blok, peluru 7 blok/tick; sampai 3 target terbang sekaligus, pod sisa ikut menembak target yang sama (satu target: maks 120 dmg/dtk) | tiap pod berputar penuh (laras lewat di atas radar); hanya mob terbang (dummy hanya bila ≥ 10 blok di atas) |
| 37 | Tesla Coil Mk2 | – | `tesla_turret_mk2` | Large 2x2 | seperti Tesla Coil Mk1, 8 petir 10 dmg dalam 20 blok (maks 3 per target), 4.800 FE | Static Shock: tiap petir yang kena men-stun 0,3 dtk (boss kebal; kebal 1 dtk setelah stun) |
| 38 | Thunderhead Obelisk *(Mk3 Tesla Coil)* | – | `thunderhead_turret` | Fortress 3x3 | charge 2 dtk, sinyal ion ke langit, lalu 5 petir dari langit berjeda 0,2 dtk ke target darat acak di bawah langit terbuka dalam 32 blok (bisa menumpuk), 24 dmg + ledakan radius 3 (12 di tepi), tiap 6 dtk, 15.000 FE; tidak berputar | stun 0,3 dtk; musuh terbang di jalur petir menerima sambarannya (tanpa field); sambaran di tanah meninggalkan Static Field 5 dtk radius 5: 2 dmg + stun 0,3 dtk tiap 0,5 dtk, hanya target sah; field yang bertumpuk menumpuk damage penuh |
| 39 | Salvo Pod Mk2 | – | `rocket_launcher_turret_mk2` | 1x1 | seperti Salvo Pod Mk1, 12 dmg langsung + ledakan 16 dmg radius 4,5; tunggal tiap 1,8 dtk, salvo 4 roket tiap 5,4 dtk (Mk1 7,2) | shrapnel: tiap ledakan meninggalkan serpihan di tanah 1,5 dtk seluas ledakannya, 2 dmg tiap 0,5 dtk ke target sah; yang bertumpuk dijumlahkan |
| 40 | Devastator Cluster Battery *(Mk3 Salvo Pod)* | – | `cluster_battery_turret` | Large 2x2 | 4 roket induk sekaligus ke kerumunan darat terpadat dalam 56 blok (min 8), pecah 12 blok di atasnya jadi 24 bom merata di radius 10; tiap bom 80 dmg di pusat, radius 3,5; tiap 8 dtk, 4 Rockets | lewat atas tembok; di bawah atap pecah tepat di bawahnya dan areanya mengecil (ruang minimal 5 blok); tanpa batas damage per mob |
| 41 | Plasma Repeater Mk2 | – | `plasma_repeater_turret_mk2` | 1x1 | seperti Plasma Repeater Mk1, 7 dmg + splash 4 | Superheated maks 8 stack (armor −60%, damage +40%); Slowness mulai 3 stack (−15%) dan 6 stack (−30%) |
| 42 | Hyperion Plasma Array *(Mk3 Plasma Repeater)* | – | `hyperion_array_turret` | Large 2x2 | 6 laras berputar, 10 bola plasma per dtk, 7 dmg + splash 4, 32 blok; panas (±8 dtk menembak, vent 4 dtk); pindah dari target yang meleleh | Superheated seperti Mk2; di 8 stack, atau mati dengan ≥ 3 stack: Plasma Meltdown 8 dmg radius 2,5 dan 3 stack ke 2 target terdekat (berantai); target lalu meleleh 2 dtk dengan efek penuh |
| 43 | Plasma Cannon Mk2 | – | `plasma_cannon_turret_mk2` | Large 2x2 | seperti Plasma Cannon Mk1, 25 dmg langsung + ledakan 20 dmg radius 5; tarikan 5,5 blok selama 0,3 dtk | yang bertubrukan saat ditarik kena 8 dmg; Ionized Searing 4 dmg/dtk 4 dtk |
| 44 | Supernova Cannon *(Mk3 Plasma Cannon)* | – | `supernova_cannon_turret` | Fortress 3x3 | bola plasma raksasa ke kerumunan terpadat dalam 48 blok (min 8), yang terbang juga, runtuh pada anggota kerumunan pertama yang disentuhnya (40 dmg; penyendiri jauh di depannya ditembus): 9 blok disedot, diangkat, dan ditahan 1,5 dtk, lalu supernova 80 dmg radius 8 (40 di tepi); tiap 10 dtk, 4 Plasma Cell | tubrukan 12 dmg; Searing 5 dmg/dtk 5 dtk dan armor hilang seluruhnya; 8 pecahan 10 dmg jatuh ke tanah dari ketinggian berapa pun dan meninggalkan cincin plasma 5 dtk (3 dmg tiap 0,5 dtk, hanya target sah); boss tidak ditarik |
| 45 | Repulsor Mk2 | – | `repulsor_turret_mk2` | 1x1 | seperti Repulsor Mk1: kerucut ±45°, 7 blok; tiap 1,5 dtk, 500 FE | knockback 6 blok di tepi, tambah 1 tiap blok lebih dekat, mob berat 20%; memantulkan proyektil musuh dalam 5 blok dari arah mana pun ke penembaknya, satu tiap 0,5 dtk, 200 FE |
| 46 | Longshot Mk2 | – | `sniper_turret_mk2` | 1x1 | seperti Longshot Mk1: charge 1,3 dtk, 36 dmg, 72 blok, tiap 2,8 dtk | tembus 3 target; abaikan 50% armor; Hunter's Mark: yang selamat menerima +25% damage dari semua turret lain selama 5 dtk, tandanya terlihat menembus tembok |
| 47 | Reaper Marksman *(Mk3 Longshot)* | – | `reaper_turret` | Large 2x2 | satu peluru 40 dmg, 80 blok, tiap 3 dtk, berbelok ke target paling sehat dalam 12 blok, sampai 8 target: +15 dmg tiap kena (55, 70, ... 145; Penetrator: +1 target per tingkat, paling tinggi 150) | abaikan 50% armor dan Hunter's Mark di tiap target; target sendirian kena sekali |
| 48 | Hellfire Mortar Mk2 | – | `mortar_turret_mk2` | Large 2x2 | salvo 3 peluru melengkung tinggi, 28 dmg radius 2 masing-masing, tiap 3 dtk, 40 blok; tiap peluru ke mob lain di kerumunan | api bundar radius 3 selama 7 dtk yang membakar siapa pun di dalamnya (4 dmg/dtk); api bertumpuk tidak menambah damage |
| 49 | Cataclysm Firestorm *(Mk3 Hellfire Mortar)* | – | `firestorm_turret` | Fortress 3x3 | charge 1 dtk, satu peluru raksasa ke kerumunan terpadat, 50 dmg radius 5 (25 di tepi), tiap 10 dtk, 56 blok (min 8), 4 Mortar Shell | tornado api 6 dtk yang berjalan dari mob ke mob: 8 dmg tiap 0,5 dtk dalam 2,5 blok (mob kebal api juga), mob ringan terlempar sampai 7 blok, yang berat terhuyung, golem dan boss tetap di tempat; jejak apinya hanya membakar target sah |
| 50 | Railgun Mk2 | – | `railgun_turret_mk2` | Large 2x2 | seperti Railgun Mk1: charge 2,4 dtk, 85 dmg, 100 blok, tiap 4,4 dtk, 1 Rail Slug + 10.000 FE | abaikan armor, ×2,2 ke giant (boss atau max HP di atas 150); Fractured: yang selamat menerima +20% damage dari semua serangan, juga pemain, selama 6 dtk |
| 51 | Oblivion Rail-Cannon *(Mk3 Railgun)* | – | `oblivion_turret` | Fortress 3x3 | charge 6 dtk, garis instan 120 dmg menembus semua target dan sampai 8 blok tembok, 120 blok (min 7), tiap 6,5 dtk, 4 Rail Slug + 30.000 FE; giant dibidik juga dari balik tembok | abaikan armor; bagian tubuh yang kena ikut rusak dan badan tetap menerima damage penuh; giant ×2,5 + 0,1 tiap 400 max HP (maks ×10); ×2 di bawah 25% darah; musuh lain dalam 6 blok dari target kena 50% base damage; menghapus buff dan absorption; giant berhenti 2,5 dtk (lalu kebal 8 dtk); Fractured 12 dtk; gelombang kejut 6 blok |
| 52 | Hydra Missile Pod Mk2 | – | `missile_launcher_turret_mk2` | Large 2x2 | seperti Hydra Missile Pod Mk1: 16 rudal pelacak, 10 dmg + splash 8 radius 2,8, 56 blok, satu tabung terisi tiap 1,1 dtk | homing; rudal yang targetnya mati mencari target baru dalam 16 blok |
| 53 | Harbinger Swarm Array *(Mk3 Hydra Missile Pod)* | – | `harbinger_turret` | Fortress 3x3 | 48 misil mikro tiap 12 dtk, 8 dmg + splash 6 radius 2,2, 64 blok (min 6), darat dan udara, 16 Missiles; sampai 24 target, masing-masing 2; satu target mendapat semuanya | menaranya diam, tidak pernah berputar; misil meliuk lewat atas tembok; kalau ada giant, minimal separuhnya ke dia; targetnya mati: berbalik ke yang terdekat dalam 24 blok; butuh 5 blok kosong di atasnya |
| 54 | Ion Projector Mk2 | – | `ion_rifle_turret_mk2` | 1x1 | seperti Ion Projector Mk1: bolt 11 dmg tiap 0,8 dtk, 36 blok, 1.600 FE | medan ion 4 blok, 7 dmg (tembus tembok), lalu melompat sekali ke target yang belum kena di sekitar salah satu yang tersambar |
| 55 | Phased Ion Resonator *(Mk3 Ion Projector)* | – | `ion_resonator_turret` | Large 2x2 | tiap 5 dtk sinar instan 28 dmg ke satu target yang terlihat, 16 dmg ke sampai 7 lain dalam 8 blok yang paling berjauhan (tembus tembok), 40 blok, 12.000 FE; menaranya diam | jaring ion 4 dtk: 40% damage ke satu target ikut diterima yang lain, gerak −50%; target lain di antara benang kena 4 dmg tiap 0,5 dtk; yang mati meledak (12 dmg radius 2,5, stun 1 dtk, boss kebal), sisanya beruntun di akhir |

Angka = nilai bawaan JSON (`data/bastion/turret_weapons/*.json`); server bisa mengubahnya lewat `config/bastion-turrets.toml`.

## Jumlah per base (55)

| Base | Jumlah | Turret |
|---|---|---|
| Makeshift | 4 | #1–4 |
| 1x1 | 20 | #5–16, #29, #31, #33, #39, #41, #45, #46, #54 |
| Large 2x2 | 22 | #17–25, #30, #32, #34, #35, #37, #40, #42, #43, #47, #48, #50, #52, #55 |
| Fortress 3x3 | 9 | #26–28, #36, #38, #44, #49, #51, #53 |

## Jalur upgrade (Mk1 → Mk2 → Mk3)

Mk2 dibuat di Module Workstation dari Mk1; Mk3 dirakit di Part Assembler dari Mk2 + Augment Core Mk3 + dua part baru.

| Mk1 | Mk2 | Mk3 |
|---|---|---|
| Sentry Mk1 (#5) | Sentry Mk2 (#33) | Executioner Rifle (#34, Large) |
| Gatling Mk1 (#6) | Gatling Mk2 (#7) | Vulcan Autocannon (#23, Large) |
| Scattergun Mk1 (#8) | Scattergun Mk2 (#9) | Hellstorm Flak Cannon (#24, Large) |
| Longshot Mk1 (#10) | Longshot Mk2 (#46) | Reaper Marksman (#47, Large) |
| Incinerator Mk1 (#12) | Incinerator Mk2 (#29) | Blue Inferno (#30, Large) |
| Beam Lance Mk1 (#13) | Beam Lance Mk2 (#31) | Laser Scythe (#32, Large) |
| Interceptor Mk1 (#25, Large) | Interceptor Mk2 (#35, Large) | Aegis Skyguard (#36, Fortress) |
| Salvo Pod Mk1 (#11) | Salvo Pod Mk2 (#39) | Devastator Cluster Battery (#40, Large) |
| Plasma Repeater Mk1 (#16) | Plasma Repeater Mk2 (#41) | Hyperion Plasma Array (#42, Large) |
| Plasma Cannon Mk1 (#20, Large) | Plasma Cannon Mk2 (#43, Large) | Supernova Cannon (#44, Fortress) |
| Repulsor Mk1 (#14) | Repulsor Mk2 (#45) | Repulsor Dome (#22, Large) |
| Ion Projector Mk1 (#15) | Ion Projector Mk2 (#54) | Phased Ion Resonator (#55, Large) |
| Railgun Mk1 (#18, Large) | Railgun Mk2 (#50, Large) | Oblivion Rail-Cannon (#51, Fortress) |
| Hydra Missile Pod Mk1 (#21, Large) | Hydra Missile Pod Mk2 (#52, Large) | Harbinger Swarm Array (#53, Fortress) |
| Hellfire Mortar Mk1 (#17, Large) | Hellfire Mortar Mk2 (#48, Large) | Cataclysm Firestorm (#49, Fortress) |
| Tesla Coil Mk1 (#19, Large) | Tesla Coil Mk2 (#37, Large) | Thunderhead Obelisk (#38, Fortress) |