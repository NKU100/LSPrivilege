#ifndef LSPRIVILEGE_ROOT_SCRIPT_POLICY_HPP
#define LSPRIVILEGE_ROOT_SCRIPT_POLICY_HPP

#include <string>

namespace lsprivilege::session {
    /* Build the root script's Manager resolution block. An explicitly selected
     * daemon must remain authoritative, while the legacy no-selection path
     * keeps its existing discovery order. */
    [[nodiscard]] std::string root_manager_resolution_script(bool daemon_selected);

    /* Remove modules left by an interrupted earlier run. The current module is
     * passed in MODULE_PATH and must survive. */
    [[nodiscard]] std::string root_script_cleanup_stale_modules_script();

    /* Verify the current root-owned module without relying on the platform's
     * optional sha256sum -b output format. */
    [[nodiscard]] std::string root_script_module_digest_check_script();
} // namespace lsprivilege::session

#endif
