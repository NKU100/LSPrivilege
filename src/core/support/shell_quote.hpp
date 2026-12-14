#ifndef LSPRIVILEGE_SHELL_QUOTE_HPP
#define LSPRIVILEGE_SHELL_QUOTE_HPP

#include <string>
#include <string_view>

namespace lsprivilege::support {
    /* Quote an arbitrary string as one POSIX shell word. */
    [[nodiscard]] std::string shell_single_quote(std::string_view value);
} // namespace lsprivilege::support

#endif
