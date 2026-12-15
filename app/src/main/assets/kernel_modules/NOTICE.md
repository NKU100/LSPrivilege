# Bundled kernel module notices

This directory contains firmware-specific loadable kernel modules for PICO 4
Ultra China running PICO OS 5.15.8.U.

## KernelSU UAPI 6 module

### Artifact

- File: `kernelsu/android12-5.10-pico-ab176-uapi6.ko`
- SHA-256: `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`
- Size: `422208` bytes
- Vermagic: `5.10.198-perf-g49587cd7a509-ab176 SMP preempt mod_unload modversions aarch64`

### Source and build inputs

- KernelSU source: `https://github.com/NKU100/KernelSU`
- Upstream project: `https://github.com/tiann/KernelSU`
- Source commit: `24d0b541c6dad8b412ddedc0cea7c7138213cef9`
- PICO firmware: `5.15.8.U`, release `5.10.198-perf-g49587cd7a509-ab176`
- Kernel headers: `kheaders.tar.xz`, SHA-256
  `e882f836d522c3d9c494146e484b914d92cbe4120012e1695d0e7d4490705d57`
- Kernel configuration: `kernel.config.gz`, SHA-256
  `e581591f6bb945b5115ed11381e2643e409ec02e47b217fb4b54f767b8afd97e`
- Compiler: Ubuntu Clang 18.1.3 (`1ubuntu1`)
- KernelSU UAPI: `6`
- Manager certificate pin: DER size `790`, SHA-256
  `483fce18e3981356fe579f2f01ba7ac084239cd2426deafb4859eeca5f88a551`

The module was built from the PICO device's exported kernel headers and
configuration. It is loaded explicitly through `ksud late-load --module`.

## KernelSU UAPI 7 module

### Artifact

- File: `kernelsu/android12-5.10-pico-ab176-uapi7.ko`
- SHA-256: `60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227`
- Size: `447584` bytes
- Vermagic: `5.10.198-perf-g49587cd7a509-ab176 SMP preempt mod_unload modversions aarch64`

### Source and build inputs

- KernelSU source: `https://github.com/NKU100/KernelSU`
- Upstream project: `https://github.com/tiann/KernelSU`
- Source commit: `45deccab55a5658c11156a186b459b1954b2c194`
- PICO firmware: `5.15.8.U`, release `5.10.198-perf-g49587cd7a509-ab176`
- Kernel headers: `kheaders.tar.xz`, SHA-256
  `e882f836d522c3d9c494146e484b914d92cbe4120012e1695d0e7d4490705d57`
- Kernel configuration: `kernel.config.gz`, SHA-256
  `e581591f6bb945b5115ed11381e2643e409ec02e47b217fb4b54f767b8afd97e`
- Compiler: Ubuntu Clang 18.1.3 (`1ubuntu1`)
- KernelSU UAPI: `7`
- Manager certificate pin: DER size `790`, SHA-256
  `483fce18e3981356fe579f2f01ba7ac084239cd2426deafb4859eeca5f88a551`

The module was built from the PICO device's exported kernel headers and
configuration. It is loaded explicitly through `ksud late-load --module`.

### License

KernelSU kernel sources are distributed under GPL-2.0. Both KernelSU modules
declare `MODULE_LICENSE("GPL")`. A copy of the KernelSU license is included as
`LICENSE-KERNELSU-GPL-2.0.txt`.

## KernelPatch module for APatch

### Artifact

- File: `apatch/android12-5.10-pico-ab176.ko`
- SHA-256: `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`
- Size: `178496` bytes
- Vermagic: `5.10.198-perf-g49587cd7a509-ab176 SMP preempt mod_unload modversions aarch64`

### Source and build inputs

- KernelPatch source: `https://github.com/bmax121/KernelPatch`
- Source tag: `0.14.0`
- Source commit: `48c21d793958d9f026c85ef815283718fc5cacdd`
- PICO firmware: `5.15.8.U`, release `5.10.198-perf-g49587cd7a509-ab176`
- Kernel headers: `kheaders.tar.xz`, SHA-256
  `e882f836d522c3d9c494146e484b914d92cbe4120012e1695d0e7d4490705d57`
- Kernel configuration: `kernel.config.gz`, SHA-256
  `e581591f6bb945b5115ed11381e2643e409ec02e47b217fb4b54f767b8afd97e`
- Compiler: Ubuntu Clang 18.1.3 (`1ubuntu1`)
- Build target: `CONFIG_KP_LKM=m`

The module was built directly from the tagged KernelPatch source against the
PICO device's exported kernel headers and configuration, with no KernelPatch
source modifications. It is loaded explicitly through
`apd late-load --module`.

The APatch Manager and `libapd.so` are separate applications and are not
bundled in LSPrivilege.

### License

KernelPatch kernel-module sources use SPDX `GPL-2.0-or-later`. The module
declares `license=GPL`. A copy of the GPL-2.0 license text is included as
`LICENSE-KERNELPATCH-GPL-2.0.txt`.

The containing LSPrivilege project is licensed separately under its own
repository license.
