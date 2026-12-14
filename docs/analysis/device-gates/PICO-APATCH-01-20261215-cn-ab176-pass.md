# PICO-APATCH-01 device gate: APatch KernelPatch KO and reboot persistence, PASS

## Scope

This record covers PICO 4 Ultra China running PICO OS `5.15.8.U` and kernel
`5.10.198-perf-g49587cd7a509-ab176`.

It verifies:

- official APatch `11307` behavior with its bundled KernelPatch KO;
- a PICO-specific KernelPatch `0.14.0` KO loaded through
  `apd late-load --module`;
- one-tap LSPrivilege root via APatch;
- first-time AndroidPatch installation in the official APatch Manager;
- reboot persistence of AndroidPatch userspace files and one-tap KernelPatch
  reload through LSPrivilege.

The device bootloader remains locked. KernelPatch is loaded per boot by
LSPrivilege and does not become persistent root.

## Official APatch 11307 observation

- APatch Manager: official `11307` (`6ccd02f`), package `me.bmax.apatch`,
  package UID `10125`.
- Manager APK SHA-256:
  `ebe74d0c404d438bae4a3195708463ec70e9e4e54450b51a991cc9e735e57be5`.
- Bundled daemon: `libapd.so`, 3,557,608 bytes, SHA-256
  `0dda7b5297cdfdaf99c633fb1968845370b09302d2145bd5bc075e57ea676a63`.
- The bundled KernelPatch KO loads through `apd late-load --module`, but it was
  built for the standard 5.10.252 GKI layout and reads `task_struct.cred` at
  `0x780`. PICO ab176 stores `cred` at `0x880`, so the module reads
  `thread_group.prev` instead.
- Result: supercall authentication fails, `SUPERCALL_HELLO` returns `ENOENT`,
  and APatch Manager reports `nativeKernelPatchModuleNum error: -1` and
  `Created process is not a shell`.

The APatch Manager and installed `libapd.so` remain official. LSPrivilege
supplies only the firmware-specific KernelPatch KO through the supported
`--module` option.

## Custom KernelPatch KO

- Source: KernelPatch `0.14.0`, commit
  `48c21d793958d9f026c85ef815283718fc5cacdd`, clean upstream tree with no
  KernelPatch source modifications.
- Kernel headers: PICO `kheaders.tar.xz`, SHA-256
  `e882f836d522c3d9c494146e484b914d92cbe4120012e1695d0e7d4490705d57`.
- Kernel configuration: PICO `kernel.config.gz`, SHA-256
  `e581591f6bb945b5115ed11381e2643e409ec02e47b217fb4b54f767b8afd97e`.
- Compiler: Ubuntu Clang 18.1.3 (`1ubuntu1`), build target `CONFIG_KP_LKM=m`.
- Output: `178496` bytes, SHA-256
  `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`.
- Vermagic:
  `5.10.198-perf-g49587cd7a509-ab176 SMP preempt mod_unload modversions aarch64`.
- Disassembly of `kp_supercall_handler` reads `task_struct.cred` at `0x880`.
- Module license: `license=GPL`. KernelPatch kernel-module sources use SPDX
  `GPL-2.0-or-later`. A copy of the GPL-2.0 license text is packaged as
  `LICENSE-KERNELPATCH-GPL-2.0.txt`.

## APatch validation APK cold boot

The initial validation used
`LSPrivilege-apatch-custom-ko-test-627.apk`, SHA-256
`ca34c931de26e67224a48f1d5628cccd31bdff81de08156209ce02285cd3140e`,
with an APatch-only validation profile. Both KernelSU Manager and APatch
Manager were installed, and the validation profile selected APatch explicitly.

- Boot ID: `905982d9-66c5-470a-bd98-9a3a3aa0e01d`.
- Before the run: no `kernelpatch` or `kernelsu` module, SELinux `Enforcing`.
- One exact `执行` activation completed W1/W2 with `clean=1/1`, used the
  Zygote handoff, and ran the root script with `Seccomp: 0`.
- The root script staged the `178496`-byte KO with SHA-256 `9c05d1dc...` and
  executed `apd late-load --module`; the command exited 0.
- KernelPatch LKM reported version `e00`, kernel `50ac6`, hooked syscalls 45
  and 221, and installed the supercall.
- APatch Manager was crowned as trusted manager (`uid=10125`).
- `SUPERCALL_HELLO` returned `0x11581158`, `magic=YES`.
- `/system/bin/kp -c id` returned uid 0 with context `u:r:magisk:s0`.
- APatch Manager started without the previous dex or shell crashes.
- SELinux returned to `Enforcing`, boot ID stayed unchanged, pstore was empty,
  and no panic, Oops, BUG, or unexpected reboot occurred.

## AndroidPatch installation

With the custom KernelPatch loaded, the official APatch Manager's
`系统补丁 -> 安装` button was activated in the PICO virtual display. The
Manager logged `APatch installed...` and persisted the AndroidPatch userspace
files under `/data/adb/ap`.

Installed files:

- `/data/adb/apd`
- `/data/adb/ap/bin/apd`, `busybox`, `kptools`, `magiskpolicy`, `resetprop`
- `/data/adb/ap/version` set to `11307`
- `/data/adb/ap/su_path` set to `/system/bin/su`
- `/data/adb/ap/package_config` and `/data/adb/ap/jailbreak`

Verification:

- `/system/bin/su -c id` returned uid 0 with context `u:r:magisk:s0`.
- `/data/adb/apd -V` reported `apd 11307`.
- `apd module list`, `busybox`, `kptools`, `magiskpolicy`, and `resetprop`
  launched successfully.
- After restarting APatch Manager, it recognized KernelPatch `0.14.0` and
  installed APatch `11307`.

Official APatch `11307` has a packaging quirk: `installApatch()` invokes
`${nativeDir}/libmagiskpolicy.so --magisk --live`, but that APK does not contain
`libmagiskpolicy.so`. The installed `/data/adb/ap/bin/magiskpolicy` symlink to
`/data/adb/apd` works, and `apd late-load` already applied the live SELinux
policy. This did not affect installation or root.

The Manager's debug log can print `ap state: ANDROIDPATCH_NOT_INSTALLED` before
its asynchronous `postValue(ANDROIDPATCH_INSTALLED)` is delivered, even though
`installed apd version: 11307` is logged in the same block. The installed
files, executable `su`, and restarted Manager UI confirm the installed state.

## Reboot persistence

- Pre-reboot boot ID: `905982d9-66c5-470a-bd98-9a3a3aa0e01d`.
- Rebooted to boot ID: `5d13bc44-2987-4016-bd35-d797ca58e5e0`.
- After reboot: no `kernelpatch` or `kernelsu` module, `/system/bin/su` absent,
  SELinux `Enforcing`.
- AndroidPatch files under `/data/adb/ap` and `/data/adb/apd` remained present.
- Starting LSPrivilege and activating one exact `执行` completed W1/W2 with
  `clean=1/1`, used the Zygote handoff, and ran the root script with
  `Seccomp: 0`.
- `apd late-load --module` exited 0 and reloaded KernelPatch.
- `/system/bin/su -c id` returned uid 0, `/data/adb/apd -V` returned
  `apd 11307`, and APatch Manager recognized the loaded KernelPatch and
  installed AndroidPatch version.
- SELinux remained `Enforcing`, pstore was empty, the temporary root-owned KO
  was removed, and boot ID stayed unchanged after the run.

This confirms AndroidPatch persists across reboot and becomes usable again once
LSPrivilege reloads KernelPatch for the new boot.

## Final signed release gate

- APK: `LSPrivilege-v1.2(629)-arm64-v8a-release.apk`
- APK SHA-256:
  `8046113ded886267094d0d447f692420778d2fb2d7fb4b8dd36627f700da53a8`
- Installed base APK SHA-256: same as the built APK
- Signer:
  `CN=LSPrivilege PICO Local Release`
- Signer certificate SHA-256:
  `9bda5db9bd7a7353fb8bf8a1e0595e2a390ae6500d93b533f5be33d34108e7e8`
- APK signature scheme: V3
- Packaged kernel modules, both `Stored` entries:
  - `kernelsu/android12-5.10-pico-ab176.ko`, 422,208 bytes, SHA-256
    `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`
  - `apatch/android12-5.10-pico-ab176.ko`, 178,496 bytes, SHA-256
    `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`
- The APK was built from commit
  `e7bc9078593afb5f57a3a0128f884d653b4bc355`. Adding this gate record is a
  docs-only amend that keeps the packaged code, assets, and Git-derived
  versionCode 629 unchanged.

Both clean runs cleared the app-private `kernel_modules` staging directory
before reboot and created a root-owned
`/data/local/tmp/.lsprivilege_module.final629-stale` placeholder. Each run
started from a cold boot with no loaded kernel module, no `/system/bin/su`, and
SELinux `Enforcing`. The installed APK hash was read back from the device and
matched the built APK.

### Explicit APatch cold boot

- Cold-boot ID: `b5fb9cf6-822d-4790-a85c-f3068dffd322`
- A temporary `manager_package=me.bmax.apatch` preference simulated an explicit
  Manager selection while both KernelSU Manager and APatch Manager were
  installed.
- UI verification showed `受支持`, `配置已就绪`, and a single exact `执行`
  activation.
- Native selected the profile's APatch candidate:
  `runtime kernel module sha256=9c05d1dc... size=178496`.
- W1 and W2 both reported `clean=1/1`, W3 was skipped through the Zygote
  handoff, and the root script reported `Seccomp: 0`.
- The root script recorded `manager source=selected ... libapd.so mod=kernelpatch`,
  verified the 178,496-byte KO, ran `apd late-load --module`, and exited 0.
- `kernelpatch` became Live. `/system/bin/su -c id` returned uid 0 with context
  `u:r:magisk:s0`, and `/data/adb/apd -V` returned `apd 11307`.
- The AndroidPatch files under `/data/adb/ap` remained in place from the
  earlier installation. `apd module list` and `magiskpolicy` worked.
- APatch Manager started without crashes, logged `KERNELPATCH_INSTALLED` and
  `manager version: 11307, installed apd version: 11307`, and its UI showed
  KernelPatch `0.14.0`, `/system/bin/su`, and APatch `11307`.
- The stale placeholder and the run's root-owned temporary KO were removed.
  App staging was `0700` and contained only the 178,496-byte APatch KO at
  `0600` plus `kernel-module.json`.
- SELinux returned to `Enforcing`, boot ID stayed unchanged, pstore was empty,
  and no panic, Oops, BUG, or unexpected reboot occurred.

### Automatic KernelSU cold boot

- Cold-boot ID: `9ac68023-369a-4779-8233-a950ef6f1392`
- The temporary Manager preference was removed before reboot. Both Manager
  packages remained installed, so automatic selection exercised the
  `ManagerScanner` priority order.
- UI verification again passed.
- Native selected the KernelSU candidate:
  `runtime kernel module sha256=1b6c1970... size=422208`.
- W1 and W2 reported `clean=1/1`, W3 was skipped through the Zygote handoff,
  and the root script reported `Seccomp: 0`.
- The root script recorded `manager source=selected ... libksud.so mod=kernelsu`,
  verified the 422,208-byte KO, ran `ksud late-load --module`, and exited 0.
- `kernelsu` became Live. `su` returned uid 0 with context `u:r:ksu:s0`.
  Kernel logs recorded `is_manager: 1` and `Crowning manager: uid=10137`.
- The stale placeholder and the run's temporary KO were removed. App staging
  was `0700` and contained only the 422,208-byte KernelSU KO at `0600` plus
  `kernel-module.json`.
- SELinux returned to `Enforcing`, boot ID stayed unchanged, pstore was empty,
  and no panic, Oops, BUG, or unexpected reboot occurred. The only boot-time
  `Call trace` came from the vendor `byted_locking_sched_opt` futex hook before
  the run and was not a panic or Oops.

## Static checks

- `make -C src native-host-tests host-attack-dataflow-test`: pass
- `ANDROID_NDK_HOME=... make -C src lsprivilege zygote-exec lint-tidy`: pass
- `./gradlew :profile-core:test`: pass
- Targeted App tests (`BuiltinProfilesTest`, `KernelModuleStagerTest`,
  `RootLoadPlanResolverTest`, `ControllerKernelModuleIsolationTest`,
  `ControllerOverrideTest`, `ManagerScannerTest`, `ManagerScannerScanTest`,
  `KernelModuleLoaderCapabilityTest`): pass
- `./gradlew exportKernelProfiles --rerun-tasks --no-daemon`: 84 profiles
- `./gradlew :app:assembleRelease --no-daemon`: pass
- Full `./gradlew :app:testDebugUnitTest`: `149 tests completed, 2 failed`.
  The failures are the known unrelated baseline cases
  `ExporterAgreementTest` and `ProfileMigrationEquivalenceTest`.
- `git diff --check`: pass

## Evidence

Private artifact directories:

- `$HOME/.codex/artifacts/apatch-official-11307-pico-20261214`
- `$HOME/.codex/artifacts/apatch-pico-custom-ko-20261215`
- `$HOME/.codex/artifacts/apatch-pico-custom-ko-validation-20261215`
- `$HOME/.codex/artifacts/apatch-androidpatch-install-20261215`
- `$HOME/.codex/artifacts/apatch-pico-persistence-20261215`
- `$HOME/.codex/artifacts/lsprivilege-release-final-629-20261215`
