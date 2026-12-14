#include "session/root_script_policy.hpp"

namespace lsprivilege::session {
    std::string root_manager_resolution_script(bool daemon_selected) {
        if (daemon_selected) {
            return
                    "MANAGER_SOURCE=selected\n"
                    "if [ ! -x \"$KSUD\" ]; then\n"
                    "  echo \"[!] selected daemon is missing or not executable: $KSUD\" >>\"$LOG\"\n"
                    "  exit 1\n"
                    "fi\n"
                    "case \"$KSUD\" in\n"
                    "  *libapd.so|*/apd) MOD_NAME=kernelpatch; MGR_NAME=APatch; DAEMON_NAME=apd ;;\n"
                    "  *) MOD_NAME=kernelsu; MGR_NAME=KernelSU; DAEMON_NAME=ksud ;;\n"
                    "esac\n";
        }

        return
                "MANAGER_SOURCE=discovered\n"
                "for p in \\\n"
                "  '*/me.weishu.kernelsu.pr*/lib/arm64/libksud.so' \\\n"
                "  '*/me.weishu.kernelsu-*/lib/arm64/libksud.so' \\\n"
                "  '*/com.sukisu.ultra*/lib/arm64/libksud.so' \\\n"
                "  '*/com.sukisu.nova.pr-*/lib/arm64/libksud.so' \\\n"
                "  '*/com.sukisu.nova-*/lib/arm64/libksud.so' \\\n"
                "  '*/com.resukisu.resukisu*/lib/arm64/libksud.so' \\\n"
                "  '*/org.bakasu.bakasu-*/lib/arm64/libksud.so' \\\n"
                "  '*/com.kowx712.supermanager*/lib/arm64/libksud.so' \\\n"
                "  '*/me.bmax.apatch*/lib/arm64/libapd.so'; do\n"
                "  [ -x \"$KSUD\" ] && break\n"
                "  KSUD=$(find /data/app -path \"$p\" 2>/dev/null | head -1)\n"
                "done\n"
                "if [ ! -x \"$KSUD\" ]; then\n"
                "  KSUD=$(find /data/app -path '*/com.sukisu.nova-*/lib/arm64/lib*.so' -exec grep -l 'userspace/ksud/src' {} \\; 2>/dev/null | head -1)\n"
                "fi\n"
                "if [ ! -x \"$KSUD\" ]; then\n"
                "  KSUD=$(find /data/app -path '*/com.sukisu.nova.pr-*/lib/arm64/lib*.so' -exec grep -l 'userspace/ksud/src' {} \\; 2>/dev/null | head -1)\n"
                "fi\n"
                "for p in /data/local/tmp/ksud /data/adb/ksu/bin/ksud /data/adb/apd; do\n"
                "  [ -x \"$KSUD\" ] && break\n"
                "  [ -x \"$p\" ] && KSUD=\"$p\"\n"
                "done\n"
                "case \"$KSUD\" in\n"
                "  *libapd.so|*/apd) MOD_NAME=kernelpatch; MGR_NAME=APatch; DAEMON_NAME=apd ;;\n"
                "  *) MOD_NAME=kernelsu; MGR_NAME=KernelSU; DAEMON_NAME=ksud ;;\n"
                "esac\n";
    }

    std::string root_script_cleanup_stale_modules_script() {
        return
                "cleanup_stale_modules() {\n"
                "  for stale in /data/local/tmp/.lsprivilege_module.*; do\n"
                "    [ -f \"$stale\" ] || continue\n"
                "    [ \"$stale\" = \"$MODULE_PATH\" ] && continue\n"
                "    rm -f \"$stale\" 2>/dev/null\n"
                "  done\n"
                "}\n"
                "cleanup_stale_modules\n";
    }

    std::string root_script_module_digest_check_script() {
        return
                "  ACTUAL_SIZE=$(wc -c <\"$MODULE_PATH\" | tr -d ' ')\n"
                "  if [ \"$ACTUAL_SIZE\" != \"$MODULE_SIZE\" ]; then\n"
                "    echo \"[!] victim module size mismatch: $ACTUAL_SIZE != $MODULE_SIZE\" >>\"$LOG\"\n"
                "    exit 1\n"
                "  fi\n"
                "  ACTUAL_SHA=$(sha256sum \"$MODULE_PATH\" 2>/dev/null | cut -d' ' -f1)\n"
                "  if [ -z \"$ACTUAL_SHA\" ]; then\n"
                "    echo '[!] victim module digest tool unavailable' >>\"$LOG\"\n"
                "    exit 1\n"
                "  fi\n"
                "  if [ \"$ACTUAL_SHA\" != \"$MODULE_SHA256\" ]; then\n"
                "    echo \"[!] victim module digest mismatch: actual=$ACTUAL_SHA expected=$MODULE_SHA256\" >>\"$LOG\"\n"
                "    exit 1\n"
                "  fi\n";
    }
} // namespace lsprivilege::session
