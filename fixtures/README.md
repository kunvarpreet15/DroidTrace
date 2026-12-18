# Device fixtures

Store sanitized command output under `fixtures/<api-level>/<device-label>/`.
Use a short device label such as `emulator`. Include the command and Android
version alongside each capture. Start with meminfo, gfxinfo and batterystats.

Review every file for personal data, serial numbers, tokens and unrelated app
identifiers. Replace sensitive values consistently while preserving whitespace
and section boundaries. Keep unreviewed captures outside version control.
