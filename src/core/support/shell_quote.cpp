#include "support/shell_quote.hpp"

namespace lsprivilege::support {
    std::string shell_single_quote(std::string_view value) {
        std::string quoted;
        quoted.reserve(value.size() + 2);
        quoted.push_back('\'');
        for (char ch : value) {
            if (ch == '\'') {
                quoted.append("'\\''");
            } else {
                quoted.push_back(ch);
            }
        }
        quoted.push_back('\'');
        return quoted;
    }
} // namespace lsprivilege::support
