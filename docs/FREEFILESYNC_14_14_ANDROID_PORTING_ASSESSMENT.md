# FreeFileSync 14.14 — Android porting assessment

## Source identity

- Archive: `FreeFileSync_14.14_Source.zip`
- SHA-256: `0d091e5638d847006f7921c86066ec063af5120e515d116b71eae8a20ba73a78`
- ZIP integrity: verified (282 entries; no corrupt entry reported)
- Intended platform: Android 13 / API 33 and newer
- Application scope: personal use

The archive is the reference source snapshot for this port. Keep the original archive unchanged and retain its license and third-party notices.

## Findings from source inspection

### Desktop build is not an Android build

`FreeFileSync/Source/Makefile` builds a desktop executable and explicitly requires:

- C++26 (`-std=c++26`)
- wxWidgets libraries (`std, aui, richtext`)
- GTK 3
- OpenSSL, libcurl, libidn2 and libssh2
- Linux/POSIX system interfaces in parts of the source tree

The desktop UI files and the RealTimeSync desktop application are not suitable for direct inclusion in an Android app. The Android app must use a native Android UI and Android lifecycle/background APIs.

### Reusable engine concepts

The source has a useful separation between filesystem operations and synchronization logic:

- `afs/abstract.h`: abstract filesystem interface
- `afs/concrete.cpp`: registration and selection of filesystem implementations
- `base/comparison.cpp`: folder comparison
- `base/synchronization.cpp`: synchronization operations
- `base/path_filter.*`: include/exclude filtering
- `base/versioning.*`: versioning support
- `base/structures.h`: comparison and synchronization data structures

These modules are candidates for reuse after dependency and platform adaptation. This assessment does not claim that they already compile with the Android NDK.

### Filesystem backends

The inspected `initAfs()` registers FTP, SFTP and Google Drive and uses the native filesystem implementation. SMB is not registered there. An Android-compatible SMB backend therefore needs to be added and integrated separately.

### Android-specific constraints

- Phone storage access must be mediated by Android's Storage Access Framework and persisted URI permissions where supported.
- Android document providers do not necessarily expose POSIX semantics such as symlinks, inode identity, ownership, permissions or atomic rename in the same way as a desktop filesystem.
- Background execution and continuous monitoring must follow Android's lifecycle and battery restrictions. Periodic/scheduled work can be reliable within Android's guarantees, but cannot promise unrestricted always-on desktop-style monitoring.
- The C++ core can only be adopted after its language-standard, library and platform dependencies are verified against the selected Android NDK toolchain.

## Recommended implementation sequence

1. **Build foundation:** keep the Android Gradle/Compose app and a reproducible CI build.
2. **Local SAF access:** request folder access, persist permissions, enumerate files and directories, and report provider errors clearly.
3. **Comparison and preview:** implement deterministic comparison results and a complete preview before any writes.
4. **Local synchronization:** implement and test two-way, mirror and update behavior with cancellation, conflict handling and logs.
5. **NAS/SMB:** add a dedicated SMB backend, credentials stored only on-device, configurable SMB dialect/port, and network error handling.
6. **Advanced behavior:** filters, versioning, schedules, task management, widgets and import/export.
7. **Native engine reuse:** integrate original C++ modules incrementally only where Android NDK compatibility and behavioral tests demonstrate a benefit.

## Verification policy

Do not describe a feature as implemented until it has working code and tests. Do not describe a build as successful until the corresponding GitHub Actions run completes successfully and the APK artifact is present. Desktop feature parity must be assessed feature by feature rather than assumed.
