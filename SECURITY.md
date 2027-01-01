# Security Policy

## Supported versions

Security fixes are made against the latest `main` branch and the latest published release. Older builds may not receive fixes; please reproduce an issue with the latest version before reporting it.

## Reporting a vulnerability

Please do not open a public issue for a security vulnerability. Use GitHub's private security advisory form:

<https://github.com/mohanli1/QuickGesturePlus/security/advisories/new>

If private advisories are not available for your account or repository view, contact the maintainer through the GitHub profile and ask for a private reporting channel. Do not include credentials, API tokens, private URLs, or personal data in a public issue.

Please include, when safe to share:

- the affected version or commit;
- the device model, Android version, and vendor ROM (e.g. HyperOS, stock Android, other OEM skins);
- a concise description of the impact;
- reproducible steps or a minimal proof of concept;
- relevant logs with secrets and personal data removed.

## Security scope

Reports are especially useful for problems involving:

- unintended disclosure or persistence of configured URL schemes, jump targets, or the local diagnostic log;
- unexpected external triggers through `hycustomjump://` or launcher shortcuts;
- unsafe handling of accessibility-service, foreground-service, or Root / Shizuku keep-alive scripts;
- build or dependency vulnerabilities that affect distributed APKs, including an unexpected signing certificate.

## Verifying releases

Release APKs are signed with the maintainer's own key. The public certificate is committed as [`quickgesture-cert.pem`](quickgesture-cert.pem) and its SHA-256 fingerprint is listed in the README. Check any downloaded APK with:

```bash
apksigner verify --print-certs QuickGesturePlus-<version>-release.apk
```

The signer certificate SHA-256 must match `a511d458487825b9daa9185720ce8a9478fb2ec6dace61519e0f0aeb6ce2b23d`. Private signing keys are never stored in this repository.

This project requests the `INTERNET` permission only to check for updates and download release APKs from Gitee / GitHub Releases; it uploads no user data, operates no cloud service, and has no bug-bounty program.
