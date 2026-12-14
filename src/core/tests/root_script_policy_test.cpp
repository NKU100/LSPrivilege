#include "session/root_script_policy.hpp"

#include <cassert>
#include <cstdio>
#include <string>

using namespace lsprivilege;

int32_t main(void) {
    const std::string selected = session::root_manager_resolution_script(true);
    assert(selected.find("MANAGER_SOURCE=selected") != std::string::npos);
    assert(selected.find("[ ! -x \"$KSUD\" ]") != std::string::npos);
    assert(selected.find("selected daemon is missing or not executable") !=
           std::string::npos);
    assert(selected.find("find /data/app") == std::string::npos);
    assert(selected.find("/data/local/tmp/ksud") == std::string::npos);
    assert(selected.find("/data/adb/ksu/bin/ksud") == std::string::npos);
    assert(selected.find("/data/adb/apd") == std::string::npos);

    const std::string discovered = session::root_manager_resolution_script(false);
    assert(discovered.find("MANAGER_SOURCE=discovered") != std::string::npos);
    assert(discovered.find("find /data/app") != std::string::npos);
    assert(discovered.find("/data/local/tmp/ksud") != std::string::npos);
    assert(discovered.find("/data/adb/ksu/bin/ksud") != std::string::npos);
    assert(discovered.find("/data/adb/apd") != std::string::npos);

    const std::string cleanup = session::root_script_cleanup_stale_modules_script();
    assert(cleanup.find("cleanup_stale_modules()") != std::string::npos);
    assert(cleanup.find("/data/local/tmp/.lsprivilege_module.*") != std::string::npos);
    assert(cleanup.find("[ \"$stale\" = \"$MODULE_PATH\" ] && continue") !=
           std::string::npos);
    assert(cleanup.find("rm -f \"$stale\"") != std::string::npos);

    const std::string digest = session::root_script_module_digest_check_script();
    assert(digest.find("sha256sum \"$MODULE_PATH\"") != std::string::npos);
    assert(digest.find("cut -d' ' -f1") != std::string::npos);
    assert(digest.find("sha256sum -b") == std::string::npos);
    assert(digest.find("module digest tool unavailable") != std::string::npos);
    assert(digest.find("module digest mismatch") != std::string::npos);

    puts("root_script_policy_test: ok");
    return 0;
}
