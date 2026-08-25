# Security Policy

## Supported versions

Security fixes are made against the latest `main` branch and the latest published release. Older builds may not receive fixes; please reproduce an issue with the latest version before reporting it.

## Reporting a vulnerability

Please do not open a public issue for a security vulnerability. Use GitHub's private security advisory form:

<https://github.com/JiXiangKing80/XiaoMiBackTapHTTP/security/advisories/new>

If private advisories are not available for your account or repository view, contact the maintainer through the GitHub profile and ask for a private reporting channel. Do not include credentials, API tokens, private URLs, or personal data in a public issue.

Please include, when safe to share:

- the affected version or commit;
- the device model and Android / MIUI / HyperOS version;
- a concise description of the impact;
- reproducible steps or a minimal proof of concept;
- relevant logs with secrets and personal data removed.

## Security scope

Reports are especially useful for problems involving:

- unintended disclosure or persistence of configured URLs, headers, request bodies, or logs;
- unauthorized or unexpected network requests;
- unsafe handling of accessibility-service or foreground-service permissions;
- build or dependency vulnerabilities that affect distributed APKs.

BackTapHTTP sends requests only to destinations configured by the user. Users should use HTTPS and only configure endpoints they own or are authorized to call. This project does not operate a cloud service or a bug-bounty program.
