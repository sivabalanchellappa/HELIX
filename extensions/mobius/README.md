Mobius Browser Bridge (Chrome / Edge)

This Manifest V3 extension adds a visible Aqua Splash cursor and live-job indicator to websites that the user explicitly authorizes. HELIX sends commands through a content-script bridge; the extension operates only on a separately opened tab for which the user granted host access.

Install for development:
1. Open chrome://extensions or edge://extensions.
2. Enable Developer mode.
3. Choose Load unpacked and select this extensions/mobius directory.
4. Open a target website such as YouTube, WhatsApp Web or Instagram.
5. Open the Mobius extension menu and choose Enable Mobius on this site.
6. Return to HELIX, keep the target site open in another tab and issue a Mobius command.

Supported commands: open-url, move, scroll, click-text, type-text. Text entry never submits a form.

Security: optional host permissions are requested one site at a time; HELIX bridge messages are accepted only from the configured production and local development origins; commands are validated; click targets are limited to visible buttons and links; high-impact labels are blocked; passwords, cookies, page contents and form values are never read or transmitted. Browser-only automation cannot control native desktop or Android apps. Existing native/Accessibility and Freefall bridges remain responsible for those platforms. This is an initial Chrome/Edge implementation; Firefox and Safari need their own packaging and permission adapters.