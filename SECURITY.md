# Security

## Reporting a problem

Found a security hole in Aqualis Client? Please message the team on the Aqualis Discord:
https://discord.gg/stuVdXYj6

Send it to the team directly. Don't post the details in a public channel, so it can be fixed before anyone uses it.

## Checking your download

- Official builds are published only on this repository's Releases page.
- Each release lists the APK's SHA-256, the signing certificate's SHA-256 and a `SHA256SUMS.txt`.
- Official APKs are signed with this certificate (SHA-256):
  `5d5c4f8d647596d104e6d968d814287b353b1c3700f78eaec233b336f2d1794d`
- From build 123 on, each APK has a GitHub build attestation:
  `gh attestation verify <file>.apk --repo XenoORIGIN/xenion-launcher`
- In the app: Settings → About → Check this copy.
- On the website: https://xenoorigin.github.io/xe-launcher/verify/

What the app does on your phone (permissions, servers, data):
https://xenoorigin.github.io/xe-launcher/safety/
