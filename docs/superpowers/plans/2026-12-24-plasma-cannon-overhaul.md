# Overhaul plasma bagian 2 (jalur Plasma Cannon) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (native, sama dengan bagian 1; user 2026-12-24 01:49).

**Goal:** Cannon Mk1–Mk3 menyedot target ke titik impak, meledak, dan meninggalkan Ionized Searing; Mk2 menambah tubrukan; Mk3 = Supernova Cannon (Fortress).
**Spec:** `docs/superpowers/specs/2026-12-24-plasma-cannon-overhaul-design.md`
**Architecture:** `weapon/Implosion` (daftar sumur per dimensi, pola `Meltdown`), `turret/Searing` + `network/SearSync` (pola `TurretBurn`), `StaticFields.Kind.PLASMA`, `PlasmaCannonWeapon` untuk ketiganya, `SupernovaCannonWeapon` = subclass yang memilih kerumunan.

## Global Constraints

- Sama dengan plan bagian 1: tanpa commit, tanpa menaikkan versi, NO-VANILLA, kode client di package `client`, angka di JSON + `TurretStatsConfig`, jangan `.set()` config di GameTest, dua run Gradle tidak bersamaan.
- `PROTOCOL` tetap "18" (belum pernah dirilis): tambah SearSync dan impact kind `IMPLOSION`, `PLASMA_BLAST`, `PLASMA_POOL`.
- Angka persis: tabel spec §3.5. Bagian 1 tidak berubah.

## Review Focus

1. Cramming dan lag saat ratusan mob ditarik (`implosionPacksWithoutCramming`).
2. Mob mati, hilang, pindah dimensi, atau turret dibongkar saat sumur terbuka (`implosionOutlivesItsTurret`).
3. Modifier speed/armor tersisa setelah Searing (`searingLeavesNothingBehind`).
4. Impak di dinding, langit-langit, atau udara: titik tengah tidak di dalam blok.
5. Pemain PvP yang ditarik; penunggang.

### Task 1: Server Mk1 dan Mk2 — Implosion, Searing, tubrukan, data, resep. Test `PlasmaCannonUpgradeTests`.
### Task 2: Server Mk3 — weapon, hold, supernova, anak plasma, tanah plasma, resep, riset, lang.
### Task 3: Model Mk2 dan Mk3, efek, suara (QC earshot), showcase.
### Task 4: Uji beban, dokumen, review Opus 5.6 xhigh, perbaiki semua temuan, build + suite.
