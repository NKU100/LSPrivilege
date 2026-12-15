# PICO 4 Ultra device gate index

These records document the China PICO 4 Ultra adaptation for PICO OS 5.15.8.U
and kernel `5.10.198-perf-g49587cd7a509-ab176`.

The records preserve the state observed at each gate. References to a working
tree or uncommitted changes describe that run, not the current checkout.

## Gate records

| Gate | Scope | Result |
| --- | --- | --- |
| [PICO-ZYGOTE-01](PICO-ZYGOTE-01-20261203-cn-ab176-pass.md) | Flat waiter, dynamic CPU selection, Zygote handoff | PASS |
| [PICO-KERNEL-MODULES-01](PICO-KERNEL-MODULES-01-20261211-cn-ab176-pass.md) | Direct path with a profile-selected KO | PASS |
| [PICO-I1-01](PICO-I1-01-20261211-cn-ab176-pass.md) | Multi-loader resolution and selection | PASS |
| [PICO-I2-01](PICO-I2-01-20261211-cn-ab176-pass.md) | Explicit-module loader capability check | PASS |
| [PICO-I3-01](PICO-I3-01-20261211-cn-ab176-pass.md) | Kotlin-selected Manager authority | PASS |
| [PICO-I4-01](PICO-I4-01-20261211-cn-ab176-pass.md) | Shizuku AIDL/PFD module transfer | PASS |
| [PICO-I4-02](PICO-I4-02-20261211-cn-ab176-pass.md) | Second cold boot and fail-closed transfer | PASS |
| [PICO-I5-01](PICO-I5-01-20261211-cn-ab176-pass.md) | Raw KO asset streaming | PASS |
| [PICO-FINAL-01](PICO-FINAL-01-20261211-cn-ab176-pass.md) | Pre-CR one-tap cold boot | PASS |
| [PICO-CR-01](PICO-CR-01-20261212-cn-ab176-pass.md) | CR-hardened one-tap cold boot | PASS |
| [PICO-RELEASE-01](PICO-RELEASE-01-20261214-cn-ab176-pass.md) | Clean signed release APK 627, recommendation propagation, and invalid-override recovery | PASS |
| [PICO-APATCH-01](PICO-APATCH-01-20261215-cn-ab176-pass.md) | APatch KernelPatch KO, AndroidPatch installation, reboot persistence, and signed release 629 dual-loader cold boots | PASS |
| [PICO-DUAL-UAPI-01](PICO-DUAL-UAPI-01-20261215-cn-ab176-pass.md) | KernelSU UAPI 6 and UAPI 7 candidate selection across two clean cold boots | PASS |
| [PICO-DUAL-UAPI-02](PICO-DUAL-UAPI-02-20261215-cn-ab176-pass.md) | Signed release 632 UAPI 6 and UAPI 7 cold boots | PASS |

## Evidence handling

Repository evidence is sanitized. Device serial numbers, email addresses,
network addresses, and local user paths use stable placeholders. Full-system
logcat and dmesg captures were reduced to LSPrivilege, Zygote, KernelSU,
module-loading, SELinux, seccomp, and fault-related context. Unredacted source
captures remain in private artifact storage.

Each evidence group has a `SHA256SUMS` file. Validate an archived group from
this directory with:

```sh
sha256sum -c PICO-I5-01-20261211-cold.SHA256SUMS
```

The records retain the device model, firmware/build, kernel release, package
UIDs, SELinux/seccomp state, handoff result, module size, and public SHA-256
values used for verification.
