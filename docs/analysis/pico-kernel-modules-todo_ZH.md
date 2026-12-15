# PICO kernel_modules 阻塞问题 TODO（2026-12-11）

状态：原始问题项、CR 修复批次和 2026-12-14 clean signed release APK 冷启动
门禁均已完成。运行时缺陷已通过本地提交 `3da59d0c`、`4d07d2f` 修复，并由干净
`4d07d2fa` 构建的 627 release 完成最终门禁。2026-12-15 新增 PICO APatch
候选、固件专用 KernelPatch KO、AndroidPatch 安装和重启持久化门禁，并完成
双候选 signed release 629 的两轮冷启动门禁。2026-12-15 新增同一 PICO
profile 内的 KernelSU UAPI 6/7 双 KO 选择，`kernelsu` 候选按 `ksud --version`
报告的 UAPI 精确匹配，不再用 `kernelsu` 代表下游兼容分支。

来源：MiniMax-M4 子代理只读审查，以及本地对相关文件和调用链的复核。

目标：逐项实现 profile 驱动的 PICO 内核模块加载，完成 fail-closed、编辑隔离、Zygote 路径和后续 loader 兼容门禁。

## 当前工作流

- 逐个阻塞问题处理，每一步只保留一个问题对应的代码差异。
- 每一步修改后，构建独立 APK，在 PICO 4 Ultra 国行真机上跑完整门禁。
- 当前步骤：阻塞项、主要项、待决策项、次要项和 CR R1-R7 均已完成；
  干净 627 signed release APK 的静态门禁、冷启动门禁和非法 override
  恢复门禁均通过。
- CR R1-R7 是同一轮只读审查后的安全加固批次。各修改有独立单元测试或
  负向断言，但真机验证以最终集成 APK 的一次冷启动门禁为准，没有为
  R1-R7 分别构建七个 APK。

## 回滚基线

- 2026-12-11：已把未验证的 B1-B5 批次保存为本地快照。
- `tracked.patch` SHA-256：`2c0922fea7f584e4eaa29bb1cccab7aee3089d275d080a6f709448667401d56e`
- `untracked.tar.gz` SHA-256：`70ec34bb0da96717623340962d9a33075115de50ac20fc18407372fe752c57a6`
- 快照目录：`$HOME/.codex/artifacts/lsprivilege-blocker-batch-20261211`
- 批次代码已回滚。保留 TODO 文档、计划文本和原有 PICO 分支未提交改动。

## 阻塞问题

- [x] **B1 删除全局 KMI 推断**
  - 文件：`src/core/attack/ops.cpp`
  - 问题：5.10/5.15/6.1/6.6/6.12 按版本推断 `androidNN`，把厂商内核从显式失败改成猜测默认 KMI。该行为会影响所有设备，而且通用 `android12-5.10` KO 已在 PICO 上触发过重启。
  - 验收：无 `androidNN` 时恢复 `cannot parse KMI from uname -r`，继续使用显式 `--module` 或明确失败。

### B1 验收记录

- [x] 只修改 `src/core/attack/ops.cpp` 中的 KMI 推断块，没有混入 B2-B5 代码。
- [x] APK SHA-256：`895c3c07db7504fcd27f1db33dc85d488bac5db1bbf0b03d2fa907d37384ec3c`
- [x] APK 内 `liblsprivilege.so` 不再包含 `KMI inferred`，仍包含 `cannot parse KMI from uname -r`。
- [x] PICO 冷启动前 `kernelsu` 未加载，boot ID 为 `b4082bdc-3bd2-4698-9e1c-38638697cb63`。
- [x] 一次“执行”后约 14 秒内内核中出现 `kernelsu`，boot ID 未变化。
- [x] W1/W2、zygote handoff、`Seccomp: 0`、`late-load --module` 退出码 0 全部成功。
- [x] root script 记录 `late-load --module <path>`，退出码 0，没有走 KMI 推断。
- [x] `su -c id` 返回 uid 0、`u:r:ksu:s0`。
- [x] SELinux 最终为 `Enforcing`，`/sys/fs/pstore` 为空。
- [x] Manager `is_manager: 1`，`Crowning manager: uid=10137`。
- [x] 证据目录：`$HOME/.codex/artifacts/lsprivilege-b1-gate-20261211`

- [x] **B2 root script 原子写入和 handoff 校验**
  - 文件：`src/core/attack/ops.cpp`、`src/core/session/victim_process.cpp`
  - 问题：脚本写入失败时保留旧脚本，handoff 不检查 `probe.valid()`，可能执行上一次运行的旧 `--kmi` 路径。
  - 验收：临时文件写入、fsync、原子 rename。写入失败不进入 handoff。handoff 前确认脚本是本次写入的普通文件，打开失败立即终止。

### B2 验收记录

- [x] 只修改 root script 原子写入、失败传播和 handoff 文件检查，没有混入 B3-B5 代码。
- [x] APK SHA-256：`9a2862012a4d6b12b2e35e45bfad419f119beb808c1fc3452de61ac7fe3fa210`
- [x] `make -C src native-host-tests` 通过，包括新增 `atomic_file_test`。
- [x] `make -C src host-attack-dataflow-test` 通过。
- [x] NDK `lsprivilege zygote-exec` 构建通过。
- [x] `lint-tidy` 通过，`git diff --check` 通过。
- [x] 负向故障注入：把 `.lsprivilege_root.sh` 临时替换成不可覆盖的目录，强制原子 rename 失败。
- [x] 负向 boot ID：`238fbb7b-2715-4cd7-b640-58e2c42ee9a1`
- [x] 负向日志出现 `write root script failed ... errno=21` 和 `root script preparation failed; aborting before the attack`。
- [x] 负向运行没有进入 W1/W2，`run_state` 全部为 `not_start`。
- [x] 负向运行后 `kernelsu` 未加载，`su` 不可用，SELinux 为 `Enforcing`，没有临时文件，boot ID 未变化。
- [x] 负向证据目录：`$HOME/.codex/artifacts/lsprivilege-b2-negative-gate-20261211`
- [x] 正常冷启动 boot ID：`76b865a9-6c47-4f2b-80f0-8165877d4200`
- [x] 原子写入成功，root script 为普通文件、权限 `0755`、大小 7490 字节。
- [x] W1/W2 完成，zygote handoff 成功，root script 报告 `Seccomp: 0`。
- [x] `late-load --module` 退出码 0，`su -c id` 返回 uid 0、`u:r:ksu:s0`。
- [x] SELinux 最终为 `Enforcing`，`/sys/fs/pstore` 为空，dmesg 无 panic/Oops/BUG，boot ID 未变化。
- [x] Manager `is_manager: 1`，`Crowning manager: uid=10137`。
- [x] 正常路径证据目录：`$HOME/.codex/artifacts/lsprivilege-b2-positive-gate-20261211`

- [x] **B3 重新设计 zygote 路径的模块传输**
  - 文件：`docs/analysis/pico-bundled-kernel-module-plan.md`、`docs/analysis/pico-bundled-kernel-module-plan_ZH.md`、`src/core/session/ptrace_zygote_exec.c`
  - 问题：zygote root child 不继承 LSPrivilege 进程的 fd。当前计划中的 `Native -> root child inherits fd` 在 PICO 上不可实现。`remote_exec()` 也没有 argv/env 总长度上限。
  - 验收：由 W2 后的 uid=0 victim 创建并写完 root-owned 临时模块，只把路径传给远程 `execve`。为 scratch 区增加明确长度检查。补充该 seccomp 过滤下文件创建能力的真机门禁。
  - [x] **B3a scratch 长度检查**
  - [x] **B3b uid=0 victim 模块 staging**

### B3a 验收记录

- [x] `remote_exec()` 要求 `1 <= argc <= 15`。
- [x] argv 和 env 字符串写入前检查是否超出 `scratch + 0x100` 到 `scratch + 0x1000`。
- [x] APK SHA-256：`28a666c242b0e02835d64cdc2c886bf6836b43dfdab30845a11680d240e7e35a`
- [x] APK 内 `libzygote_exec.so` 与本地构建后 `llvm-strip --strip-all` 的 SHA-256 一致。
- [x] 反汇编确认包含 `argc > 15` 分支和末尾地址减法的下溢检查。
- [x] `make -C src zygote-exec`、`native-host-tests`、`host-attack-dataflow-test`、`lint-tidy`、`assembleDebug` 和 `git diff --check` 通过。
- [x] 正常冷启动 boot ID：`6843ab2f-b42c-48c5-9aca-7bbb10efb242`
- [x] W1/W2 完成，zygote handoff 成功，root script 报告 `Seccomp: 0`。
- [x] `late-load --module` 退出码 0，`su` 返回 uid 0，SELinux `Enforcing`。
- [x] Manager `is_manager: 1`，`Crowning manager: uid=10137`。
- [x] `/sys/fs/pstore` 为空，boot ID 未变化。
- [x] 证据目录：`$HOME/.codex/artifacts/lsprivilege-b3a-gate-20261211`

### B3b 验收记录

- [x] Kotlin 在启动 native 前读取 APK 内 `kernel_modules` 候选，校验 422208 字节和 SHA-256 `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`。
- [x] direct 路径通过 `--kernel-module`、`--kernel-module-sha256` 和 `--kernel-module-size` 把 staged 路径传给 native。
- [x] native 在 W1 前以 `O_RDONLY | O_CLOEXEC | O_NOFOLLOW` 打开普通文件，并确认大小与声明一致。
- [x] 模块请求保存在独立进程级 transfer 单元中，没有扩大 `RuntimeConfig` 或改变 `g_exploit_session` 大小。
- [x] W2 后的 uid=0 victim 使用 `mkstemp` 创建 `/data/local/tmp/.lsprivilege_module.XXXXXX`，权限为 `0600`，流式复制并 `fsync`。
- [x] victim 只把临时路径、摘要和大小传给 zygote remote exec，不传 fd 或模块字节。
- [x] root script 使用 `sha256sum -b` 复核摘要，成功后执行 `ksud late-load --module <victim path>`。
- [x] 首次门禁暴露 shell 摘要提取 bug：C 格式串中的 `%%` 生成单个 `%`，导致实际脚本执行 `${ACTUAL_SHA% *}` 并保留一个空格。改为 `sha256sum -b` 后通过，不再依赖 shell 百分号展开。
- [x] `kernel_module_transfer_test` 覆盖 `open_verified_fd()`、大小不符、目录、缺失文件、symlink 拒绝、`O_CLOEXEC`、`pread` 不改变源偏移、staged fd 复制和状态清理。
- [x] `native-host-tests`、`host-attack-dataflow-test`、NDK `lsprivilege zygote-exec`、`lint-tidy`、`assembleDebug` 和 `git diff --check` 通过。
- [x] 全量 Kotlin 为 `108 tests completed, 2 failed`；干净 `adfd2d84` 基线为 `99 tests completed, 2 failed`，失败项同为既有 `ExporterAgreementTest` 和 `ProfileMigrationEquivalenceTest`。
- [x] 最终 APK：`LSPrivilege-v1.2(616)-arm64-v8a-debug.apk`，SHA-256 `5d3c20ab1651fcaa6bdc88d20bbcbcc842ef3f908d5582cb583b22f77d153802`。
- [x] 最终冷启动 boot ID：`11096ce3-ef4b-403d-a653-7fb8268ecd2f`。
- [x] 冷启动前 `kernelsu` 未加载，`su` 不存在，SELinux 为 `Enforcing`。
- [x] 两次 `route_done status=0 clean=1/1 step=0 errno=0 calls=1 success=1`，`child is root!`，`zygote handoff selected; skipping W3`。
- [x] native 日志记录 victim 临时文件 `/data/local/tmp/.lsprivilege_module.Vo1Pr4`、摘要和 422208 字节。
- [x] root script 记录 `module source=victim`，文件属主为 `root:root`、权限 `0600`、大小 422208 字节。
- [x] `late-load --module` 退出码 0，随后记录 `KernelSU module loaded`。
- [x] `/proc/modules` 中 `kernelsu` 状态为 `Live`，`su -c id` 返回 uid 0、`u:r:ksu:s0`。
- [x] SELinux 最终为 `Enforcing`，`/sys/fs/pstore` 为空，临时 KO 已删除，boot ID 未变化。
- [x] Manager 包 UID 为 10137，dmesg 记录 `is_manager: 1` 和 `Crowning manager: uid=10137`。
- [x] `ksud 3.3.1-70-g24d0b541 (uapi: 6)`；`debug info` 返回 `uapi_version: 6`、`lkm: true`、`late_load: true`。
- [x] 证据目录：`$HOME/.codex/artifacts/lsprivilege-b3b-gate-20261211`
- [x] Shizuku AIDL/PFD 路径由后续 I4 独立门禁完成；B3b 记录本身只证明 direct/Zygote 路径。

- [x] **B4 export/save/debug 剥离内置模块字段**
  - 文件：`app/src/main/kotlin/org/lsposed/lsprivilege/data/AndroidProfileConfigController.kt`
  - 问题：`persistSnapshot()`、`renderResolved()` 和 `renderResolvedForDebug()` 会保留 `kernel_modules` 和 `fallback_to_loader_default`。导出或 save-modified 后再次导入会触发 merger 拒绝。
  - 验收：普通 export、save-modified、用户 profile 和 debug dump 均移除两个字段。模块计划改走独立的 `kernel-module.json`。

### B4 验收记录

- [x] PICO profile 已加入真实 `kernel_modules`，指向 APK 内 `kernelsu/android12-5.10-pico-ab176.ko`。
- [x] KO asset SHA-256：`1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`，大小 422208 字节。
- [x] 新增 KernelSU GPL-2.0 许可证、`NOTICE.md` 和 `SHA256SUMS`。
- [x] 最终 APK SHA-256：`595598bd7623b2d194644f66acdf446c9b8e6b9adda42c6a35d124f5214089ef`
- [x] 最终 APK 内 KO asset 摘要与源码 asset 一致。
- [x] 最终 APK 中不包含临时诊断字符串 `profile.moduleCandidates`。
- [x] PICO 设备最终构建显示“受支持”和“配置已就绪”。
- [x] 通过系统导出按钮写出的 profile 为 2201 字节，SHA-256 `f117caf412f25a17238869dc063fc11ca129b4dea3a7cdb0d7153b0967ba8710`。
- [x] 导出文件不包含 `kernel_modules` 或 `fallback_to_loader_default`。
- [x] 导出文件仍保留 `release`、`task_struct.tasks` 和 `offset.selinux_enforcing` 等普通字段。
- [x] 证据目录：`$HOME/.codex/artifacts/lsprivilege-b4-b5-gate-20261211`
- [x] 最终冷启动 root 回归 boot ID：`6ad51b35-650f-4e7a-a180-40a68ad4096e`
- [x] W1/W2、zygote handoff、`Seccomp: 0`、`late-load --module` 退出码 0、`su`、SELinux 和 Manager 识别全部通过。
- [x] `/sys/fs/pstore` 为空，boot ID 未变化。
- [x] 最终 root 回归证据目录：`$HOME/.codex/artifacts/lsprivilege-b4-b5-final-root-gate-20261211`
- 说明：本次运行仍使用 Manager 同目录 KO。APK 内 `kernel_modules` asset 的选择和 staging 属于 B3b/runtime 下一阶段。

- [x] **B5 禁止 invalidPaths 破坏数组**
  - 文件：`app/src/main/kotlin/org/lsposed/lsprivilege/data/AndroidProfileConfigController.kt`、`profile-core/src/main/kotlin/org/lsposed/lsprivilege/data/ValueModel.kt`
  - 问题：`kernel_modules.0.sha256` 会被 `materializeInvalidPaths()` 当作嵌套对象处理，把 `kernel_modules` 数组替换成空 map。
  - 验收：数组下标路径和两个内置模块字段不生成编辑占位行，原始候选数组保持不变。

### B5 验收记录

- [x] 新增 `ProfileProjectionSupportTest`，直接验证嵌套模块错误路径不会替换候选数组。
- [x] 临时无效构建把 `size` 设为 `0`，设备日志显示 `profile.moduleCandidates=1 invalidPaths=[kernel_modules.0.size]`。
- [x] 无效构建 UI 显示“配置需要修正”，应用没有崩溃。
- [x] 有效构建设备日志显示 `profile.moduleCandidates=1 invalidPaths=[]`。
- [x] 有效构建 UI 显示“受支持”和“配置已就绪”。
- [x] 临时诊断日志已从最终代码和最终 APK 中移除。
- [x] 证据目录：`$HOME/.codex/artifacts/lsprivilege-b4-b5-gate-20261211`

## kernel_modules 计划与 staging

- [x] `KernelModuleModels.kt` 定义候选、计划和 staged 结果。
- [x] `BuiltinProfileCatalog` 从 HOCON 解析类型化 loader 候选和 fallback 布尔值。
- [x] `KernelModuleStager` 直接使用 `assets.open()` 读取二进制，不复用文本 loader。
- [x] 流式校验声明大小和 SHA-256，超限或摘要不符时 fail closed。
- [x] 通过临时文件、`fsync` 和原子 rename 写入应用私有目录。
- [x] staged KO 和 metadata 权限为 `0600`。
- [x] direct 和 Shizuku 启动前都调用同一 staging 入口。
- [x] fallback 为 `false` 且没有匹配 loader 时在 native 启动前失败。
- [x] `KernelModuleStagerTest` 覆盖成功 staging、复用、摘要失败、fallback 和元数据。
- [x] PICO 冷启动门禁确认 staged KO 为 422208 字节、SHA-256 正确、权限 `600`、没有临时文件。
- [x] 证据目录：`$HOME/.codex/artifacts/lsprivilege-kernel-module-staging-gate-20261211`
- [x] native 读取 staged 路径，W2 后 uid=0 victim 复制为 root-owned 临时文件，并通过 zygote handoff 加载该 KO。
- [x] Shizuku UserService 通过 AIDL/PFD 接收同一模块计划，并完成 PFD 到 shell-owned staging 的校验和原子写入。

## 重要问题

- [x] **I1 loader 策略位置**
  - `KernelModuleLoaders` 统一登记当前实现的 `kernelsu` 和 `apatch`，ProfileResolver 不再维护单独的 kernelsu 白名单。
  - 新增 `RootLoadPlanResolver`，在 W1 前一次性选择 Manager、daemon、loader 和候选。
  - 自动模式跳过没有匹配候选的 Manager，选择第一个有匹配候选的已安装 Manager。
  - 显式 Manager 只检查所选包，不会逃逸到其他 Manager。
  - `fallback_to_loader_default` 只处理候选缺失，候选文件或摘要错误仍 fail closed。
  - 定向测试、完整 Kotlin 测试、native host/dataflow、NDK、lint-tidy、84 profiles 导出和 APK 构建已执行。
  - 全量 Kotlin 为 `119 tests completed, 2 failed`，仍是既有 `ExporterAgreementTest` 和 `ProfileMigrationEquivalenceTest`。
  - 正向多 loader 冷启动：APatch 候选排第一时仍由已安装 KernelSU Manager 正确选择 KernelSU 候选，完整 root 成功。
  - 负向冷启动：只有 APatch 候选且设备只有 KernelSU 时，在 native 启动前以无匹配候选失败，native 日志为 0 字节，KSU 日志数量不变。
  - 最终发布 APK SHA-256：`1c054e7e79397031f9334a8c0231d3fe9a447c4bdfb3f6826c0f3ba8c8e57315`。
  - 最终发布版冷启动 boot ID：`1905af99-a89b-4b71-99ce-6b46058dc897`。
  - 门禁文档：`docs/analysis/device-gates/PICO-I1-01-20261211-cn-ab176-pass.md`。
  - 证据目录：`$HOME/.codex/artifacts/lsprivilege-i1-multiloader-positive-20261211`、`$HOME/.codex/artifacts/lsprivilege-i1-apatch-only-negative-20261211`、`$HOME/.codex/artifacts/lsprivilege-i1-final-release-20261211`。

- [x] **I2 ksud 能力探测**
  - 仅在 profile 选中显式模块时，于 W1 前执行 `<daemon> late-load --help`。
  - `kernelsu` 和 `apatch` 都通过同一 preflight 检查 `--module` option；没有候选并走 loader 默认路径时不探测。
  - probe 启动失败、超时、非零退出或 help 缺少 `--module` 时 fail closed。
  - `KernelModuleLoaderCapabilityTest` 覆盖命令形状、parser、缺失能力、非零退出和默认路径跳过。
  - 负向冷启动使用 clean upstream `ksud 3.3.1-68-g3435170b`。预检以 `ksud does not support late-load --module` 失败，native 日志保持 0 字节，KSU 日志计数保持 38，未加载模块或获得 root。
  - 负向 boot ID：`3a3819c2-daae-4efd-8251-e1e9cd6702a6`。
  - 正向冷启动使用配套 `ksud 3.3.1-70-g24d0b541`。App 记录能力验证成功，随后 W1/W2、Zygote、`late-load --module`、uid 0 和 SELinux 全部通过。
  - 正向 boot ID：`ef51ce41-85ae-43a4-a899-0f0bf4fc6796`。
  - APK SHA-256：`09a015140eba01ad96b4f3c8a819cdb468775511b6768f1ec49103b97fb3996c`。
  - 门禁文档：`docs/analysis/device-gates/PICO-I2-01-20261211-cn-ab176-pass.md`。
  - 证据目录：`$HOME/.codex/artifacts/lsprivilege-i2-loader-capability-negative-20261211`、`$HOME/.codex/artifacts/lsprivilege-i2-loader-capability-positive-20261211`。

- [x] **I3 root script 禁止自行搜索 Manager**
  - 当 Kotlin 已选择 daemon 和 loader 时，脚本必须使用同一个结果，不能重新 `find /data/app` 或自行切换 `MOD_NAME`。
  - `LSPRIVILEGE_KSUD` 非空时，root script 只验证并分类该路径。路径不可执行立即失败，不进入 Manager 扫描或固定路径回退。
  - `LSPRIVILEGE_KSUD` 为空时保留旧发现顺序，避免改变没有 Manager 解析结果的 GKI/CLI 路径。
  - `root_script_policy_test` 断言显式分支不含 `find /data/app`、`/data/local/tmp/ksud`、`/data/adb/ksu/bin/ksud` 或 `/data/adb/apd`。
  - APK SHA-256：`1b6b64d1d354354c2aae40684443f63ed50b759cfebde519268173c12b7ccd11`。
  - APK 内 `liblsprivilege.so` SHA-256：`d06817d49fea85443ff53bf97896906ad3482a5d0443c1c0e690300f0fa6fe2b`。
  - 冷启动 boot ID：`11a4d6c8-79fe-4d5f-a6d8-b65a2fc4658b`。
  - 冷启动前 `kernelsu` 与 `su` 均不存在，SELinux 为 `Enforcing`。
  - UI 只读检查记录 `受支持=true`、`配置已就绪=true`，滚动后找到唯一“执行”按钮。
  - App 记录 daemon 为 `/data/app/~~LCfWW0Np7XeL9-XWE-B9lQ==/me.weishu.kernelsu-pIkX0nZDeuonsFpv8dQPHg==/lib/arm64/libksud.so`，loader 为 `kernelsu`。
  - root script 记录 `manager source=selected`，daemon 与 App 完全一致，`mod=kernelsu`。
  - root script 中没有 `manager source=discovered`。
  - W1/W2 两条 route 均为 `clean=1/1`，Zygote handoff 成功，root-owned KO 为 422208 字节。
  - `late-load --module` 退出码为 0，`kernelsu` 为 Live，`su` 返回 uid 0、`u:r:ksu:s0`。
  - SELinux 最终为 `Enforcing`，pstore 为空，无临时 KO，无 panic/Oops/BUG，boot ID 未变化。
  - 门禁文档：`docs/analysis/device-gates/PICO-I3-01-20261211-cn-ab176-pass.md`。
  - 证据目录：`$HOME/.codex/artifacts/lsprivilege-i3-root-manager-authority-20261211`。

- [x] **I4 Shizuku AIDL 兼容**
  - 保留 transaction 2 和 3，新增 transaction 4。
  - transaction 4 传递已解析 daemon path、loader、KO 摘要/大小和 `ParcelFileDescriptor`。
  - UserService 不再重新扫描 Manager，校验 PFD 后创建 shell-owned `0600` staging 文件。
  - native 继续通过既有 `--kernel-module` 参数消费该路径，W2 victim 再生成 root-owned 临时 KO。
  - 冷启动门禁：`docs/analysis/device-gates/PICO-I4-01-20261211-cn-ab176-pass.md`。
  - APK SHA-256：`6467e51865306125d57f97cae988176ec49a70de144ea23ec24a26a7c71d7017`。
  - 冷启动 boot ID：`502bec03-60c9-44f4-b236-a481958d8514`。
  - 第二次冷启动与负向门禁：`docs/analysis/device-gates/PICO-I4-02-20261211-cn-ab176-pass.md`。
  - 第二次冷启动 boot ID：`c4663c2b-9497-414b-b327-3df16471154f`。
  - 负向构建把 PFD 声明大小改为 422209，UserService 在 native 启动前以 `kernel module size mismatch` 拒绝。
  - 证据目录：`$HOME/.codex/artifacts/lsprivilege-i4-gate-20261211`、`$HOME/.codex/artifacts/lsprivilege-i4-gate2-20261211`、`$HOME/.codex/artifacts/lsprivilege-i4-negative-20261211`。

- [x] **I5 KO 使用 raw asset 读取**
  - 不能复用 `AssetConfigLoader.readText()`。必须使用 `assets.open()` 流式读取。
  - 明确 APK 是否 `noCompress`，APK 内容校验必须先解包再计算摘要。
  - `KernelModuleStager` 显式使用 `AssetManager.ACCESS_STREAMING`，以 64 KiB 缓冲区流式写入并同步计算 SHA-256。
  - `app/build.gradle.kts` 对 `.ko` 设置 `noCompress`。最终 APK 内 KO 为 `Stored`，压缩前后大小均为 422208 字节。
  - `KernelModuleStagerTest` 覆盖真实二进制 asset、声明大小超限、缺失 asset、摘要错误和 loader 不匹配，共 5 项通过。
  - APK 内解包 KO 与源 asset 摘要一致：`1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`。
  - 第一次冷启动运行复用了旧 staging 文件，因此不作为 I5 门禁。清空应用私有 `kernel_modules` 后再次冷启动。
  - 最终成功 boot ID：`169e78c3-87f5-496d-bdbb-dec191892ea7`。
  - 冷启动前 staging 目录为空，`kernelsu` 与 `su` 均不存在，SELinux 为 `Enforcing`。
  - App 日志记录 `kernel module asset verified and staged`，不是 `staging reused`。
  - App 创建 422208 字节、权限 `0600`、摘要正确的私有 staging 文件。
  - W1/W2 两条 route 均为 `clean=1/1`，Zygote handoff 和 root-owned KO 成功。
  - `late-load --module` 退出码为 0，`kernelsu` 为 Live，`su` 返回 uid 0、`u:r:ksu:s0`。
  - SELinux 最终为 `Enforcing`，pstore 为空，无临时 KO，无 panic/Oops/BUG，boot ID 未变化。
  - APK SHA-256：`5d3bdc0a0311775af1258dbf75bfcf80f1057a83a3ab631457eaeb85d3464664`。
  - 门禁文档：`docs/analysis/device-gates/PICO-I5-01-20261211-cn-ab176-pass.md`。
  - 证据目录：`$HOME/.codex/artifacts/lsprivilege-i5-raw-asset-20261211`。

- [x] **I6 GPL-2.0 分发材料**
  - LSPrivilege 根 `LICENSE` 是 Apache-2.0。KernelSU KO 是 GPL-2.0。
  - Notice 必须包含 KernelSU 源码 commit、SPDX、GPL-2.0 文本和源码获取方式。

- [x] **I7 测试接线**
  - `NATIVE_HOST_TESTS` 已包含 `kernel_module_transfer_test`、`root_script_policy_test` 和 `atomic_file_test`。逐项核对 `src/core/tests/*_test.cpp` 后没有漏接项。
  - CI 执行 `native-host-tests`、`host-attack-dataflow-test`、`:profile-core:test`、本轮内核模块链路的定向 `:app:testDebugUnitTest` 和 `lint-tidy`。
  - 全量 `:app:testDebugUnitTest` 暂不进 CI，因为 `ExporterAgreementTest` 和 `ProfileMigrationEquivalenceTest` 仍有既有 fixture 失败。
  - Android lint 暂不进 CI，因为当前基线仍有 6 个 error。`cmp_disasm` 依赖已确认的 baseline binary，继续作为本地攻击路径门禁。
  - 本地验证：30 个 native host target、攻击数据流测试、28 个 profile-core 测试、72 个定向 Android 测试和 native clang-tidy 全部通过；workflow 通过 YAML 解析和 `git diff --check`。

- [x] **I8 CPU 推荐改动拆分**
  - 决定依赖 PR #1065，head `35b6c6f2`。当前工作树已按该提交补齐导入 profile 优先、手动偏好优先和推荐不可用时保留原选择。
  - PICO profile 只保留数据输入 `recommended_cpus.main=0`、`consumer=1`。CPU 选择逻辑由 #1065 的 `resolveCpuPairSelection`、`BuiltinProfileCatalog.recommendedCpuPair` 和 `UserProfileStore.recommendedCpuPair` 提供。
  - CI 定向测试新增 `CpuPairSelectionTest` 和 `UserProfileStoreTest`。相关 CPU 测试 22 项、完整 CI 定向集 89 项全部通过。
  - PICO 5.15.8.U 真机验证：无保存偏好时选择推荐组 `0,1`；保存 `2,3` 后冷启动仍选择 `2,3 · 2.36 GHz`。原始偏好已恢复，SHA-256 为 `17612db120ee467f13305db8170e1cb019bd48ec1783799b4cb7b8c9c4817883`。

- [x] **I9 删除临时验证文档**
  - 快速验证阶段产生的 PICO 5.15.8 profile 计划、zygote 集成计划和 Shizuku-free 计划不是正式实现，均不保留。
  - 有效结论已经进入 `pico-bundled-kernel-module-plan`、`pico-kernel-modules-todo_ZH`、profile 和 device-gate 记录。

- [x] **I10 编辑隔离完成度**
  - 新增 `ControllerKernelModuleIsolationTest`，覆盖 PICO 合法候选的加载、渲染、文件导出、save-modified 和重新导入。
  - `kernel_modules`、`fallback_to_loader_default` 不会进入 roots、resolved render、导出文件或保存文件。保存文件重新导入后 profile 仍有效并生成 native document。
  - 导入文档主动注入内置专属字段时，controller fail closed：不发布 profile、不生成 native document，render、save-modified 和 export 均失败。
  - 新测试已经接入 CI。验证结果为 controller 隔离测试 2 项、完整 CI 定向集 91 项、profile-core 28 项全部通过。

## 需要决策

- [x] **D1** 候选数组支持多个 loader。`kernelsu` 候选必须声明 `uapi`，同一 `(loader, uapi)` 只能有一个候选；`apatch` 不使用 `uapi`，保持单候选。PICO profile 现同时发布 KernelSU UAPI 6、KernelSU UAPI 7 与 APatch 候选。
- [x] **D2** 不钉 KernelSU Manager APK 版本或 daemon 版本，按兼容契约阻断。`kernelsu` 候选使用 `ksud --version` 的 `(uapi: N)` 精确匹配；UAPI 缺失、不匹配、help 缺少 `--module`、probe 失败或超时均在 W1 前 fail closed。`apatch` 不使用 UAPI。
  - 2026-12-15 双 UAPI 冷启动门禁通过：UAPI 6 Manager `32750`（boot ID `98afd1cc-d1e3-4e23-a05c-a2be911acd3b`）加载 `1b6c1970…`，UAPI 7 Manager `32775`（boot ID `d57b2417-e9b7-41c3-ac15-4c60d2ef8576`）加载 `60b1d2f9…`。两次均为 `seccomp=0`、`late-load exit=0`、`su` uid 0、SELinux `Enforcing`、pstore 为空且无内核 fault。
- [x] **D3** Manager 身份校验失败时，只做事后诊断和 UI 提示，还是前置阻断。当前倾向不做 profile 运行时身份校验。
  - 决议为 profile 不保存也不预校验 Manager 证书或 daemon 摘要，证书身份只作为 KO 构建与门禁证据。
  - profile 驱动的 `kernelsu` loader 只映射官方发布包 `me.weishu.kernelsu`；KernelSU PR 构建和下游 fork 不匹配该候选，继续走允许的 loader 默认路径。
- [x] **D4** GPL-2.0 KO 随 fork APK 分发，还是独立下载。
  - 决议为随 fork APK 分发，保证开箱即用。APK asset 同时包含 KO、GPL-2.0 文本、NOTICE 和 SHA256SUMS。
  - 新增分发资产完整性测试，验证源码 commit、`MODULE_LICENSE("GPL")`、GPL 文本和 KO 摘要均随包存在。
  - 2026-12-15 增加 KernelPatch KO 后，同时打包 `LICENSE-KERNELPATCH-GPL-2.0.txt`，并在 NOTICE 记录 `0.14.0` 源码 commit、PICO headers/config 和工具链。
- [x] **D5** CPU 推荐改动是否完全移出 PICO 分支。
  - 依赖 #1065。PR 合入后 PICO 分支直接 rebase，并移除工作树中临时承载的同一补丁。

## 次要问题

- [x] **M1** `size` 整数校验改为显式类型检查。
  - 候选 `size` 现在只接受整数类型（Byte/Short/Int/Long），浮点值即使数值恰为整数也报 `not an integer`。
  - 新增 `422208.0` 回归测试，`ProfileResolverTest` 通过。
- [x] **M2** asset 文件名显式拒绝 `..`，staging 使用 `O_NOFOLLOW`。
  - `ProfileResolver` 在任何正则匹配前显式拒绝含 `..` 的 asset。direct staging 复用已有 KO 时要求普通文件且使用 `NOFOLLOW_LINKS` 读取摘要，符号链接目标会被原子替换而不会跟随。native 打开 staged 文件继续使用 `O_NOFOLLOW`。
  - 新增 dot-dot asset 和 staged path symlink 回归测试，`ProfileResolverTest` 与 `KernelModuleStagerTest` 通过。
- [x] **M3** 临时模块在异常退出时由 native 兜底清理。
  - `copy_fd_to_root_temp()` 在 `mkstemp` 后的复制、写入、`fsync` 或关闭失败时删除临时文件；victim worker 在元数据溢出和 `exec` 失败时删除路径；root script 的 EXIT trap 清理正常交接后的路径。
  - 新增用 `RLIMIT_FSIZE=0` 强制创建后写失败的 native 回归测试，确认返回 `EFBIG`、结果路径为空且目标目录无残留。`native-host-tests` 全部通过。
- [x] **M4** `PROFILE_SCHEMA`、README 和模板补充两个字段。
  - 中英文 profile schema 和适配指南新增 `kernel_modules`、`fallback_to_loader_default` 的语法、类型、loader/path/SHA-256/size 约束、fail-closed 语义和内置专属限制。
  - 8 份 app/doc 模板均加入面向固件专用 KO 的注释示例。全部内置 profile 继续通过 `BuiltinProfilesTest` 和 export。
- [x] **M5** 统一支持设备文档中“推荐 Shizuku/Zygote”的格式。
  - 中英文支持表统一使用 `·` 分隔，英文写 `Shizuku recommended` / `Zygote recommended`，中文写 `推荐 Shizuku` / `推荐 Zygote`。
  - 清除“推荐Shizuku”、英文标签混入中文表、`—` 和“建议使用”等变体，表格格式检查通过。
- [x] **M6** 门禁日志归档说明脱敏范围。
  - 中英文开发规范和门禁模板统一要求日志入库前脱敏，覆盖设备标识、账号与通知、网络与位置、认证材料等类别。
  - 规范要求保留设备型号、固件、kernel `uname -r`、route、UID、SELinux/seccomp、handoff、模块大小和公开 SHA-256 等验证证据，并记录脱敏类别。
  - 文档检查清单新增日志脱敏项，中英文内容与模板字段一致。
  - PICO 仓库副本已替换设备序列号、邮箱、网络地址和本机用户路径，并将
    完整系统 logcat/dmesg 收敛为定向证据；全部 `SHA256SUMS` 已按过滤后的文件重新生成。

### 2026-12-11 最终静态门禁

- `make -C src native-host-tests host-attack-dataflow-test` 通过。
- `./gradlew :profile-core:test --rerun-tasks --no-daemon` 通过。
- `.github/workflows/build.yml` 中的 App 定向测试集合通过。
- NDK `lsprivilege`、`zygote-exec` 构建和 `lint-tidy` 通过。
- `exportKernelProfiles --rerun-tasks` 导出 84 个 profile，`:app:assembleDebug` 构建成功。
- APK 内 `kernel_modules/kernelsu/android12-5.10-pico-ab176.ko` 与源 asset 的 SHA-256 均为 `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`。
- APK 内 PICO profile 与源 profile 的 SHA-256 一致，APK 中不存在临时 `libksud_module.so`。
- `git diff --check` 通过。

### 2026-12-11 最终冷启动门禁

- APK：`LSPrivilege-v1.2(616)-arm64-v8a-debug.apk`，SHA-256 `1d84326739d35173da5278d9f5fdc0f847ba0a0cf7f8d6dfc061b9bb46e488e1`。
- 设备内安装 APK 与构建产物摘要一致，boot ID 为 `d0a9e2c8-b8e4-4484-9b8c-e9914a6cd871`。
- 冷启动前 KernelSU 与 `su` 均不存在，SELinux 为 `Enforcing`，应用私有 staging 为空。
- App 显示“受支持”和“配置已就绪”，单击一次“执行”后完成 W1/W2、Zygote handoff 和 root-owned KO staging。
- root script 运行于 `Seccomp: 0`，使用 App 选中的 Manager daemon，`late-load --module` 退出码为 0。
- 完成后 `kernelsu` 为 Live，`su` 返回 uid 0，SELinux 恢复 `Enforcing`，boot ID 未变化。
- `/sys/fs/pstore` 为空，root 临时 KO 已删除，dmesg 无 panic、Oops、BUG、内部错误或非法内核访问。
- Manager 记录 `is_manager: 1`，UID 为 10137；`ksud` UAPI 为 6。
- 第一次使用旧双击 harness 的尝试被拒绝，原因是同一 UI 动作触发了两次启动。最终结果来自只点击一次的 `PicoTapExecute2` harness。
- 门禁记录：`docs/analysis/device-gates/PICO-FINAL-01-20261211-cn-ab176-pass.md`。

## CR 修复批次

以下项目来自 2026-12-12 MiniMax-M4 只读 CR。每项先补失败测试，再做最小修复并运行相关测试。

- [x] **R1 执行互斥与 staging 并发保护**
  - Repository 层增加 direct/Shizuku 共用的互斥入口，第二次并发运行必须在创建或清扫临时文件前失败。
  - `KernelModuleStager` 显式创建 `0700` 目录并只清理可确认过期的临时文件。
  - YAGNI：不会删除 ViewModel 现有的 UI 状态检查，Repository 作为最后的并发门闩。
  - 证据：`SingleRunGateTest`、`KernelModuleStagerTest`，CI 定向集接线通过；
    真机 staging 目录为 `0700`，只保留最终 KO 和 metadata，没有 `.tmp`。

- [x] **R2 root script 参数边界**
  - HOME、日志、daemon、debug 路径通过统一的 POSIX shell quoting 写入脚本。
  - Shizuku UserService 必须按 `managerPackage` 从 PackageManager 重新确认 `daemonPath` 属于该 Manager 的 native library 目录。
  - 增加 quote、路径伪装和 AIDL 调用边界测试。
  - 证据：`shell_quote_test`、`ManagerScannerScanTest` 和 Shizuku tests 通过；
    真机 root script 使用 Kotlin 选中的 Manager 路径，`manager source=selected`。

- [x] **R3 运行时模块计划 fail closed**
  - `BuiltinProfileCatalog` 必须复用 `ProfileResolver` 的 `kernel_modules` 完整校验。
  - 非法 loader、asset、摘要、size 或重复 loader 使对应内置 profile 不可用，不得退化为 loader default。
  - direct stager 与 Shizuku stager 使用同一个 8 MiB 上限。
  - 证据：`BuiltinProfilesTest`、`KernelModuleStagerTest`、
    `ShizukuKernelModuleStagerTest` 和定向 CI 集合通过。

- [x] **R4 root-owned 临时模块兜底清理**
  - root script 在创建当前模块前清理其他遗留 `.lsprivilege_module.*` 普通文件，并在正常路径继续由 EXIT trap 删除本次文件。
  - 增加生成脚本测试，确认清理发生在模块校验与加载前。
  - 证据：`root_script_policy_test` 通过；真机冷启动前创建的
    `.lsprivilege_module.stale-check` 在成功后不存在，当前临时 KO 也被 EXIT trap 删除。

- [x] **R5 root script 摘要兼容性**
  - 摘要输出取首个字段，不依赖 `sha256sum -b` 的平台输出格式。
  - 工具缺失与摘要不符分别报告，避免误导性 fail-closed。
  - 证据：生成的脚本执行
    `sha256sum "$MODULE_PATH" | cut -d' ' -f1`；`root_script_policy_test`
    和真机 KO 摘要校验通过。

- [x] **R6 门禁与 CI 收口**
  - 门禁记录补充第一次异常遗留文件的人工清理事实。
  - CI 保持当前定向集以避开两个既有 fixture 失败，但新增测试必须显式接入。
  - 记录全量测试恢复条件，不能宣称为全绿。
  - 证据：新增测试已接入 `.github/workflows/build.yml`；全量为
    `144 tests completed, 2 failed`，干净 `adfd2d84` 基线复跑同样
    `2 tests, 2 failed`，失败项仍为 `ExporterAgreementTest` 和
    `ProfileMigrationEquivalenceTest`。

- [x] **R7 builtin-only 字段恢复路径**
  - imported profile 或 override 含 `kernel_modules`、`fallback_to_loader_default` 时显示专用错误。
  - 提供不进入通用编辑器即可恢复的方案，避免必须清除全部应用数据。
  - 证据：“重置覆盖设置”已接入 ViewModel 和 Advanced UI，五种 locale
    字符串构建通过；`ControllerKernelModuleIsolationTest` 覆盖非法
    imported 字段和非法 debug override 的恢复。
  - 2026-12-14 真机负向门禁发现原入口藏在编辑会话之后，非法 override
    本身会阻止进入编辑会话。参数配置页现在在 profile 无效时直接显示
    “重置覆盖设置”。真机点击后从“需要加载配置”恢复到
    “内置配置：自动匹配（当前设备）”。

### 2026-12-12 CR 静态门禁

- `make -C src native-host-tests host-attack-dataflow-test` 通过。
- `./gradlew :profile-core:test --rerun-tasks --no-daemon` 通过。
- `.github/workflows/build.yml` 中 App 定向测试集合通过。
- `ANDROID_NDK_HOME=... make -C src lsprivilege zygote-exec lint-tidy` 通过。
- `tools/cmp_disasm.py` 的 6 个攻击函数指令数均未变化。除既有符号/常量池
  地址外，`run_main_route_threads` 新增两条页基址编码差异：
  `g_exploit_session+0x610` 的绝对目标未变，只是新增 8 字节静态 guard
  后目标不再 4 KiB 对齐。字段偏移和加载目标相同，记录为人工等价复核。
- `./gradlew exportKernelProfiles --rerun-tasks :app:assembleDebug --no-daemon`
  成功。导出目录包含 84 个 profile binary。
- 当前 APK 为 `LSPrivilege-v1.2(616)-arm64-v8a-debug.apk`，SHA-256
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`。
- APK 内 KO 仍为 Stored、422208 字节，摘要
  `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`；
  源 profile 与 APK 内 profile 的摘要均为
  `23352d037648da85c1d3797ec0c483e36398e2b4a2b1e37e8f86278592742463`。
- `git diff --check` 通过。

### 2026-12-12 CR 最终冷启动门禁

- boot ID：`5d3093ea-4b6b-44f3-8073-44f2d135e5b5`。
- 冷启动后 KernelSU 未加载，`su` 不存在，SELinux 为 `Enforcing`。
- 构建 APK 与设备内安装 base APK 的 SHA-256 均为
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`。
- App 显示“受支持”和“配置已就绪”；`PicoTapExecute2` 只触发一次执行。
- W1/W2 两次 `route_done status=0 clean=1/1`，`child is root!`，
  `zygote handoff selected`，`zygote child=12927 exec submitted`。
- root script 运行于 `Seccomp: 0 Seccomp_filters: 0`，root-owned KO 为
  `0600`、422208 字节，`late-load --module` 退出码 0。
- 冷启动前的 `.lsprivilege_module.stale-check` 和本次
  `.lsprivilege_module.0bvG5i` 均不存在。
- 最终 `kernelsu` 为 Live，`su` 返回 uid 0，SELinux 为 `Enforcing`，
  `/sys/fs/pstore` 为空，boot ID 未变化。
- Manager package UID 10137，dmesg 记录 `is_manager: 1` 和
  `Crowning manager: uid=10137`；`ksud` 为
  `3.3.1-70-g24d0b541 (uapi: 6)`，`late_load: true`。
- root script 为 7876 字节，低于 12288 字节缓冲区。
- 门禁记录：`docs/analysis/device-gates/PICO-CR-01-20261212-cn-ab176-pass.md`。
- 原始证据：
  `$HOME/.codex/artifacts/lsprivilege-cr-final-gate-20261212`。
- 2026-12-14 重复冷启动通过，boot ID 为
  `d5afc4f5-d269-4913-ad77-38ac6613b7eb`。同一 APK、同一直接 Zygote
  配置，W1/W2 均为 `clean=1/1`，root-owned KO 和
  `late-load --module` 成功；`su` 为 uid 0，SELinux 为 `Enforcing`，
  pstore 为空，`.lsprivilege_module.repeat-stale` 和本次临时 KO 均被删除。
- 重复门禁的第一次触发使用旧 `PicoTapExecute2`，其子串选择器误匹配
  “通过 Shizuku 执行”并切换了该开关，没有启动 native。该尝试已排除，
  重新冷启动后使用精确 `^执行$` harness 完成验收。
- 重复门禁证据：
  `$HOME/.codex/artifacts/lsprivilege-cr-repeat2-gate-20261214`。

### 2026-12-14 signed release 最终门禁

- 测试代码提交：`4d07d2fa7a74ed475df788eeca3fabdc88cd080b`（干净），包含
  `3da59d0c`（推荐值传播）和 `4d07d2f`（非法 override 重置入口）。
- APK：`LSPrivilege-v1.2(627)-arm64-v8a-release.apk`。
- APK SHA-256：
  `c29bf76aefec1ef5a10a7e79add7e2b30a3cfc384380cc1a9e4949f0235b08a6`。
- 设备安装 base APK 的 SHA-256 与构建 APK 相同。
- 签名证书：`CN=LSPrivilege PICO Local Release`，SHA-256
  `9bda5db9bd7a7353fb8bf8a1e0595e2a390ae6500d93b533f5be33d34108e7e8`。
- 冷启动 boot ID：`e34c620c-f99f-4b20-ae00-be919d942dba`。
- 冷启动前无 KernelSU、无 `/system/bin/su`，SELinux 为 `Enforcing`。
- 推荐 Zygote 已写入 native；W1 和 W2 均为 `clean=1/1`，W3 被跳过，日志包含
  `zygote handoff selected; skipping W3`、`zygote child=12696 exec submitted`
  和 `KernelSU ready`。
- profile 的推荐 CPU pin `main=0 consumer=1` 在当前 cpuset 下解析为 CPU 3
  和 CPU 4。
- root script 为 uid 0，记录 `Seccomp: 0 Seccomp_filters: 0`，
  `late-load --module` 退出码 0。
- 最终 `kernelsu` 为 Live，`su` 返回 uid 0，SELinux 为 `Enforcing`，
  pstore 为空，boot ID 未变化。
- 冷启动前的 `.lsprivilege_module.release627-stale` 和本次 root-owned 临时
  KO 均不存在。
- app 文件属主为 UID 10136；staging 目录为 `0700`，KO 与 metadata 均为
  `0600`，KO 为 422208 字节且摘要正确。
- Manager UID 10137；dmesg 记录 `is_manager: 1`、
  `Crowning manager: uid=10137`；`ksud` 为
  `3.3.1-70-g24d0b541 (uapi: 6)`。
- 非法 `kernel_modules` sparse override 负向门禁通过：主界面显示
  `需要加载配置`、`加载配置后可继续` 且没有“执行”；参数配置页直接显示
  `未加载配置` 和“重置覆盖设置”；重置后恢复
  `内置配置：自动匹配（当前设备）`，并移除无效偏好项；返回主界面恢复
  `受支持`、`配置已就绪` 和“执行”。测试后移除注入偏好并重新冷启动，
  `PicoVerify` 再次确认恢复状态。
- `git diff --check`、定向测试、`:profile-core:test --rerun-tasks`、干净
  627 release build 和 84 个 profile 导出通过。全量为
  `147 tests completed, 2 failed`，仍是既有的
  `ExporterAgreementTest` 与 `ProfileMigrationEquivalenceTest`。
- 门禁记录：
  `docs/analysis/device-gates/PICO-RELEASE-01-20261214-cn-ab176-pass.md`。
- 原始证据：
  `$HOME/.codex/artifacts/lsprivilege-release-final-627-20261214`。
- 提交两笔修复后 versionCode 由 625 增至 627，旧的 625 工作树候选已被
  627 构建取代。本次测试制品是从干净 `4d07d2fa` 构建的 versionCode 627
  APK；归档门禁的 docs-only 提交不包含代码改动，也不会重新构建或替换该
  APK。

### 2026-12-15 APatch 候选与 signed release 629 最终门禁

- PICO profile 现同时包含 `kernelsu` 与 `apatch` 两个候选，保持
  `fallback_to_loader_default = false`；自动选择仍按 `ManagerScanner`
  顺序优先 KernelSU 系，显式选择 APatch 时锁定 APatch。
- 新增 `kernel_modules/apatch/android12-5.10-pico-ab176.ko`，大小 178496
  字节，SHA-256
  `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`。
  源码为 KernelPatch `0.14.0`（commit
  `48c21d793958d9f026c85ef815283718fc5cacdd`），使用 PICO `5.15.8.U`
  内核头文件和配置、Ubuntu Clang 18.1.3 构建。
- 新增 `LICENSE-KERNELPATCH-GPL-2.0.txt`，并在 `NOTICE.md`、
  `SHA256SUMS` 中记录源码、构建输入、模块摘要和许可证；APK 中两个 `.ko`
  均为 `Stored` 条目。
- APatch 官方 Manager `11307` 的自带 KO 可按 `apd late-load --module` 加载，
  但其 `task_struct.cred` 偏移为 `0x780`，PICO 为 `0x880`，因此 supercall
  鉴权失败。替换为上述 PICO 专用 KO 后，验证了 KernelPatch 加载、syscall
  45/221 hook、Manager crown、`SUPERCALL_HELLO`、`/system/bin/kp` uid 0
  和 SELinux 恢复。
- AndroidPatch 通过官方 Manager 界面完成首次安装，生成 `/data/adb/apd`、
  `/data/adb/ap/bin/*`、`/data/adb/ap/version=11307` 和
  `su_path=/system/bin/su`。冷启动后这些文件仍保留，LSPrivilege 重新加载
  KernelPatch 后 `/system/bin/su` 返回 uid 0。
- 最终签名 APK：
  `LSPrivilege-v1.2(629)-arm64-v8a-release.apk`，SHA-256
  `8046113ded886267094d0d447f692420778d2fb2d7fb4b8dd36627f700da53a8`，
  签名证书 `CN=LSPrivilege PICO Local Release`，证书 SHA-256
  `9bda5db9bd7a7353fb8bf8a1e0595e2a390ae6500d93b533f5be33d34108e7e8`。
- 显式 APatch 干净冷启动门禁：boot ID
  `b5fb9cf6-822d-4790-a85c-f3068dffd322`。清除旧 staging 后重启，UI 显示
  “受支持 / 配置已就绪 / 执行”；native 选择 178496 字节 APatch KO，W1/W2
  为 `clean=1/1`，Zygote handoff 跳过 W3，root script `Seccomp: 0`，
  `late-load --module` 退出码 0，`kernelpatch` Live，`su` uid 0
  （`u:r:magisk:s0`），`apd 11307`，SELinux `Enforcing`，pstore 为空，
  boot ID 未变化。staging 目录 `0700`，仅保留 178496 字节 KO（`0600`）和
  metadata；遗留占位文件和临时 KO 均已删除。
- 自动模式干净冷启动门禁：删除临时 `manager_package` 偏好并清空 staging
  后重启，boot ID `9ac68023-369a-4779-8233-a950ef6f1392`。双 Manager
  均已安装，自动模式选择 422208 字节 KernelSU KO；W1/W2 为 `clean=1/1`，
  Zygote handoff 跳过 W3，root script `Seccomp: 0`，`late-load --module`
  退出码 0，`kernelsu` Live，`su` uid 0（`u:r:ksu:s0`），dmesg 记录
  `is_manager: 1` 和 `Crowning manager: uid=10137`，SELinux `Enforcing`，
  pstore 为空，boot ID 未变化，遗留与临时 KO 均已清理。
- 静态验证：`make -C src native-host-tests host-attack-dataflow-test`、
  `make -C src lsprivilege zygote-exec lint-tidy`、`:profile-core:test`、
  定向 App 测试（含 `BuiltinProfilesTest`、`KernelModuleStagerTest`、
  `RootLoadPlanResolverTest`）、84 个 profile 导出和 release APK 构建均通过。
  完整 App 测试 `149 tests completed, 2 failed`，失败仍为既有
  `ExporterAgreementTest` 与 `ProfileMigrationEquivalenceTest`。
- 门禁记录：
  `docs/analysis/device-gates/PICO-APATCH-01-20261215-cn-ab176-pass.md`。
- 原始证据：
  `$HOME/.codex/artifacts/lsprivilege-release-final-629-20261215`。

## 审查更正

- [x] **C1 `${KSUD%%/*}` 不是实际 bug**
  - `ops.cpp` 通过 `snprintf` 生成 shell 脚本，C 格式串中的 `%%` 会输出成单个 `%`。
  - 因此源码里的 `${KSUD%%/*}` 渲染后是 shell 的 `${KSUD%/*}`，能够得到 daemon 所在目录。
  - 不能把源码改成单个 `%`，否则会成为非法 printf 转换并触发编译警告。
  - 这条路径仍只是临时兼容实现，最终会由 `kernel_modules` asset 流程替换。

- [x] **C2 `${ACTUAL_SHA%% *}` 是实际 bug**
  - C 格式串里的 `%%` 只生成一个 `%`，所以源码写成 `${ACTUAL_SHA%% *}` 时，生成的脚本是 `${ACTUAL_SHA% *}`。
  - Toybox 不使用 `-b` 时输出 `hash  filename`；`${ACTUAL_SHA% *}` 会留下 `hash + 一个空格`，导致摘要误判。
  - 当前实现改为 `sha256sum "$MODULE_PATH" | cut -d' ' -f1`，
    只取第一个字段，不依赖平台是否支持 `-b`，也不依赖 shell 百分号展开。

## 静态门禁参考命令

以下是各批次按改动范围执行的命令，不作为尚未完成的状态项。

```sh
make -C src native-host-tests
make -C src host-attack-dataflow-test
./gradlew :profile-core:test
./gradlew :app:testDebugUnitTest --tests '*ControllerInternalsTest'
./gradlew :app:testDebugUnitTest --tests '*BuiltinProfilesTest'
ANDROID_NDK_HOME=... make -C src lsprivilege zygote-exec
NDK_ROOT=... make -C src lint-tidy
./gradlew :app:assembleDebug
git diff --check
```

## 验证差异记录

- `tools/cmp_disasm.py` 当前仍输出 `RESULT: FAIL`。6 个攻击函数指令数全部
  相同，`owner_thread`、`waiter_thread`、`consumer_thread`、
  `do_kernel5_fake_lock_route` 和 `do_one_write` 只有已复核的符号/常量池
  地址差异。
- `run_main_route_threads` 的两条 `ldr` 从页内偏移 0 变为
  `#0x8f8`。基线 `g_exploit_session=0x6b9f0`，目标 `+0x610=0x6c000`；
  当前 `g_exploit_session=0x6e2e8`，目标 `+0x610=0x6e8f8`。两条指令都
  加载同一个 `g_exploit_session+0x610` 指针字段，没有字段偏移变化。
- 该变化的来源是新增模块传输状态带出的 8 字节 guard，使
  `g_exploit_session` 从页边界移动。最终真机门禁再次证明 W1/W2 和
  Zygote 路径可用，没有 panic、Oops、BUG 或意外重启。
- 基线：`g_exploit_session = 0x6b9f0`，`adrp 0x6c000 + ldr [x8]` 访问 `+0x610`。
- 当前：`g_exploit_session = 0x6db28`，`adrp 0x6e000 + ldr [x8,#0x138]` 访问 `+0x610`。
- `g_exploit_session` 大小保持为 `0x678`。上述两条访问在 PICO 正式冷启动门禁中实际执行成功。
- 两条指令访问的是同一个 `g_exploit_session.race` 字段，属于等价重定位，不是攻击形状变化。
- 该差异需要最终门禁人工确认，暂不修改 `cmp_disasm.py` 的判定规则。

## 实施顺序

1. B1
2. B2
3. B5
4. B4
5. B3 设计修正和长度上限
6. 决策 D1-D4
7. 再进入 `kernel_modules` 运行时实现
