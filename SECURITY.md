# Security Policy

## Supported Versions

| Version | Supported |
| :--- | :--- |
| `1.0.x` | Yes |

## Security Architecture

`buzzit` applies defense-in-depth practices for offline Android software:

* **Zero Network Attack Surface:** No `INTERNET` permission, `usesCleartextTraffic="false"`, and strict `network_security_config.xml`.
* **Minimal Privilege Model:** No `BLUETOOTH`, `LOCATION`, or external storage permissions. Package visibility is strictly limited to known Gadgetbridge packages and intent actions via `<queries>`.
* **Safe Local Storage:** Native Android SQLite with Write-Ahead Logging (WAL), `PRAGMA secure_delete = ON`, parameterized queries, `CHECK` constraints, and `allowBackup="false"` with explicit backup/data-extraction exclusions.
* **Input Validation & XSS Hardening:** Two-pass sanitization and rejection of HTML tags, `<script>`/`<iframe>`/`<svg>` blocks, dangerous URI schemes (`javascript:`, `data:text/html`), inline event handlers, CSS expressions, BiDi override characters, and null/control characters across UI forms, database writes, and backup imports.
* **Backup Integrity:** Exported backups are verified with a canonical **SHA-256** checksum using constant-time comparison (`MessageDigest.isEqual`) and capped at 2 MB / 3,000 items to prevent memory exhaustion.
* **Release Hardening:** R8 full-mode minification, resource shrinking, and ProGuard stripping of `android.util.Log` calls in release builds.
* **Scope boundary:** Local SQLite data is not encrypted with a PIN or Keystore lock, which is standard for reminder titles — just avoid storing sensitive personal secrets inside alert text.

## Reporting a Vulnerability

If you discover a security issue in `buzzit`, please report it responsibly rather than opening a public issue:

1. Use GitHub's private vulnerability reporting at **[https://github.com/mskian/buzzit/security/advisories/new](https://github.com/mskian/buzzit/security/advisories/new)**.
2. Include clear reproduction steps, affected Android version, and expected vs. actual behavior.

Reports are reviewed promptly and patched in the next release.
