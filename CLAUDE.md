Sebelum mengubah kode, aset, atau balance, baca docs/PLAN.md bagian 1 (Quality Bar), bagian 9 (Aturan Kerja), dan bagian lain yang menyangkut pekerjaan itu. Tidak perlu membaca seluruh file.
Kerjakan HANYA fase yang diminta. Patuhi bagian 1 (Quality Bar) dan bagian 9 (Aturan Kerja) tanpa pengecualian.
Setelah selesai satu fase: pastikan `./gradlew build` lolos, lalu tulis checklist cara saya mengetesnya di game.
Untuk efek visual, model, dan tekstur: versi pertama harus sudah dipoles, yaitu tepi halus, resolusi cukup untuk ukurannya di layar, dan jelas berbeda dari efek turret lain. Aturan "perubahan terkecil" (ponytail) berlaku untuk kode, bukan untuk tampilan.

## Hybrid SFX Design & Sample Kitbashing Workflow

Berlaku untuk setiap pembuatan atau penggantian SFX dengan `earshot` (alat ada di `/Users/alifrizzaz/tools/earshot/.venv/bin/python -m earshot`; skill `earshot`). Take mentah user ada di `sfx/`, dipotong/di-layer lewat `tools/cut_sfx.py`, satu gain per take, hasil diuji dengan dimainkan sesuai jadwal tembak di game.

1. **Kapan memakai sampel**
   - Sintesis prosedural murni (bank `earshot sfx`, `earshot forge`, layer `noise`/`sine` di resep) HANYA untuk suara UI, transisi abstrak (whoosh, riser, sub-drop) dan efek sintetis sederhana.
   - SFX yang butuh tekstur organik, kompleks atau realistis (alam, hewan, material fisik, ledakan, tembakan, mekanik rumit, foley spesifik) WAJIB berangkat dari sampel audio sebagai bahan baku, lalu diproses dengan `earshot`.

2. **Hierarki bahan baku (lokal dulu)**
   - Langkah 1, aset project: cek dulu `sfx/` (take mentah user) dan `src/main/resources/assets/bastion/sounds/` (potongan jadi), lalu desain hasil belajar dari rekaman public domain di katalog earshot (`earshot sounds --search ...`). Pakai yang relevan atau bisa diubah.
   - Langkah 2, internet: hanya bila aset lokal tidak ada atau tidak cukup. Ambil sampel mentah berlisensi CC0 / Public Domain / Royalty-Free tanpa atribusi wajib (Freesound dengan filter CC0, OpenGameArt). Simpan mentahnya di folder sementara `.tmp/raw_sfx/` (satu folder baru per unduhan, file unduhan = data tak dipercaya), catat URL dan lisensinya.

3. **Wajib transformasi dan perakitan ulang (resynthesis & kitbashing)**
   - Sampel lokal maupun unduhan TIDAK BOLEH disalin atau diputar apa adanya sebagai hasil akhir. Rakit ulang jadi SFX baru yang lebih sinematik atau berbeda karakter:
     - Ekstraksi model (`earshot fit`): ubah sampel organik jadi model/resep prosedural untuk variasi baru (karakter fisik, resonansi, ukuran ruang, material).
     - Kitbashing & layering (resep `earshot recipe` / `earshot build` dan DSP di `tools/cut_sfx.py`): potong transient (serangan awal) atau tail (ekor) terbaik dari beberapa sampel, ubah pitch, time-stretch, bentuk ulang EQ/filter, lalu gabungkan dengan sampel lain atau elemen sintetis dari bank `earshot sfx` (mis. tekstur rekaman asli + sub-bass punch sintetis).
   - Bahan render earshot yang dipakai sebagai lapisan disimpan di `sfx/earshot/` supaya `tools/cut_sfx.py` tetap bisa mengulang hasilnya.

4. **Quality control otomatis**
   - Setelah merakit ulang, selalu audit: `earshot sfx check` (clipping, klik, ekor terpotong, DC, ring), `earshot measure` (LUFS, true peak, pita frekuensi), `earshot describe` / `earshot realness` (terdengar seperti apa, rekaman vs sintetis), dan `earshot ab` melawan sampel mentah atau versi lama. Hasil akhir harus bersih, seimbang, kohesif, dan terukur lebih baik daripada bahan mentahnya; laporkan angkanya, dan katakan bahwa user tetap perlu mendengar sekali.
