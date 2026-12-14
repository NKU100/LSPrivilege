#ifndef LSPRIVILEGE_SUPPORT_ATOMIC_FILE_HPP
#define LSPRIVILEGE_SUPPORT_ATOMIC_FILE_HPP

#include <string>
#include <string_view>
#include <sys/stat.h>

namespace lsprivilege::support {
    /** Replaces path with data through a same-directory temporary file. */
    [[nodiscard]] bool write_file_atomic(
        const std::string &path,
        std::string_view data,
        mode_t mode
    );
}

#endif
