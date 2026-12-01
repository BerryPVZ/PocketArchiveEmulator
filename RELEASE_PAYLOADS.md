# Release payloads

Files excluded from Git are restored from the hash-verified release assets by
`python3 tools/bootstrap_release.py`. The matching source archive includes the
complete pinned AppleJuiceHLE Git bundle and other preserved engine payloads.

Source ZIP SHA-256: `cc8c0b990643e57b035c551a0f9ba598324d6f024eb9af15bf504d74f66600e9`

See `.gitignore` for the exact omitted file list.
