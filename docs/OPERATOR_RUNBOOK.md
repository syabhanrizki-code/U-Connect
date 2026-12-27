# U-Connect Operator Runbook (WP-16)

Per 26 Des 2026. Lingkungan: Supabase dev `vchjgfvjtbmfdbkdxwvu` (label dashboard “PRODUCTION”, tetap dev).

## Aturan dasar
- Operator terdaftar: `pm-saban`, `be1-zaki`. Pakai ID milik sendiri.
- Jalankan hanya lewat SQL Editor atau connector. Jangan edit tabel langsung; audit hanya tercatat lewat fungsi.
- Alasan/keputusan wajib 1–900 karakter. Jangan isi NPM, email, atau isi konten.
- Cek UUID target sebelum menjalankan. Belum ada fungsi untuk membatalkan tindakan.

## Status deploy
| Fungsi | Status |
|---|---|
| `admin_verify`, `admin_authorize`, `admin_restrict` | Live di dev |
| `admin_moderate` (006c, PR #49) | Live di dev |
| `admin_review_report` (006d, PR #53) | Live di dev |

## Cari target
```sql
-- Akun
SELECT a.user_id, p.name, a.status, a.role
FROM private.account_private a
JOIN public.profiles p ON p.id = a.user_id
ORDER BY a.status, p.name;

-- Laporan yang belum selesai
SELECT id, post_id, comment_id, reason, status, created_at
FROM private.reports
WHERE status <> 'resolved'
ORDER BY created_at;
```

## Tindakan
Ganti `<...>` sebelum dijalankan.

### 1. Verifikasi akun (ADM-01)
Sejak `002e` (26 Des), akun `pending` otomatis jadi `active` begitu email confirmed dan profil + NPM tersimpan lewat `save_profile`, tanpa persetujuan admin. Beda dengan PRD v1.2 (ADM-01). `admin_verify` hanya untuk akun yang masih `pending`, misalnya untuk menolak sebelum profilnya lengkap; akun yang sudah `active` dibatasi lewat `admin_restrict`.

Syarat: status `pending`. Untuk `active`, email sudah confirmed serta profil dan NPM lengkap. Periksa bukti mahasiswa secara manual, jangan disimpan.
```sql
SELECT private.admin_verify('<user_uuid>', 'active', '<operator>', '<alasan>');   -- atau 'rejected'
```

### 2. Atur role (ADM-02)
Syarat: status `active`. Nilai: `student` atau `organizer`.
```sql
SELECT private.admin_authorize('<user_uuid>', 'organizer', '<operator>', '<alasan>');
```

### 3. Batasi akun (ADM-05)
Syarat: status `active`. Berlaku juga untuk sesi yang masih aktif. Tidak ada fungsi untuk memulihkan.
```sql
SELECT private.admin_restrict('<user_uuid>', '<operator>', '<alasan>');
```

### 4. Sembunyikan konten (ADM-03)
Tipe: `activity`, `post`, `comment`. Konten `deleted` ditolak. Mengulang pada konten hidden tetap sukses dan diaudit.
```sql
SELECT private.admin_moderate('post', '<target_uuid>', '<operator>', '<alasan>');
```

### 5. Tinjau laporan (ADM-04)
Transisi: `pending` → `reviewed`/`resolved`, `reviewed` → `resolved`. Urutan argumen berbeda: operator di akhir. Fungsi ini tidak menyembunyikan konten; jalankan `admin_moderate` terpisah bila perlu.
```sql
SELECT private.admin_review_report('<report_uuid>', 'resolved', '<keputusan>', '<operator>');
```

## Cek hasil
```sql
SELECT occurred_at, operator_ref, db_actor, action, target_type, target_id, decision
FROM private.admin_audit
ORDER BY occurred_at DESC
LIMIT 10;
```

## Arti error
| Error | Arti | Tindakan |
|---|---|---|
| `OPERATOR_NOT_REGISTERED` | ID operator salah atau nonaktif | Periksa ejaan ID |
| `INVALID_INPUT` | Nilai kosong, di luar pilihan, atau teks > 900 | Perbaiki argumen |
| `NOT_AVAILABLE` | Target tidak ditemukan | Cek UUID dan tipe |
| `INVALID_STATUS_TRANSITION` | Status sekarang tidak mengizinkan | Cek status target |
| `EMAIL_NOT_CONFIRMED` | Email belum dikonfirmasi | Minta user konfirmasi |
| `PROFILE_INCOMPLETE` | Profil atau NPM belum lengkap | Minta user melengkapi |

## Keterbatasan
- `admin_verify`, `admin_authorize`, `admin_restrict` memakai `btrim`, jadi alasan berisi Tab/Enter saja masih lolos. Isi alasan yang jelas.
- Hasil uji di dev (26 Des, lewat SQL; akun disimulasikan dengan klaim JWT):
  - TC-ADM-03 dan TC-ADM-04: PASS.
  - TC-ADM-01, 02, 05: PASS, dijalankan dalam transaksi yang di-rollback.
  - SEC-10: PASS untuk `admin_restrict`, `admin_moderate`, `admin_review_report`.
  - TC-ADM-01 setelah `002e`: akun `pending` ber-NPM jadi `active` lewat `save_profile`; email belum confirmed ditolak `ACCOUNT_NOT_ACTIVE` (di-rollback).
  - Belum diuji: TC-ADM-05 dengan token login asli (Postman/app).
