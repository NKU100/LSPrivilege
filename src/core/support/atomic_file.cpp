#include "support/atomic_file.hpp"

#include "support/native_resource.hpp"

#include <cerrno>
#include <cstdio>
#include <cstdlib>
#include <fcntl.h>
#include <string>
#include <unistd.h>

namespace lsprivilege::support {
    bool write_file_atomic(const std::string &path, std::string_view data, mode_t mode) {
        if (path.empty() || data.empty()) {
            errno = EINVAL;
            return false;
        }
        std::string temp = path + ".tmp.XXXXXX";
        UniqueFd fd(mkstemp(temp.data()));
        if (!fd.valid()) return false;
        size_t written = 0;
        while (written < data.size()) {
            const ssize_t chunk = write(fd.get(), data.data() + written, data.size() - written);
            if (chunk < 0) {
                if (errno == EINTR) continue;
                const int error = errno;
                unlink(temp.c_str());
                errno = error;
                return false;
            }
            if (chunk == 0) {
                unlink(temp.c_str());
                errno = EIO;
                return false;
            }
            written += static_cast<size_t>(chunk);
        }
        if (fsync(fd.get()) != 0) {
            const int error = errno;
            unlink(temp.c_str());
            errno = error;
            return false;
        }
        if (fchmod(fd.get(), mode) != 0) {
            const int error = errno;
            unlink(temp.c_str());
            errno = error;
            return false;
        }
        if (close(fd.release()) != 0) {
            const int error = errno;
            unlink(temp.c_str());
            errno = error;
            return false;
        }
        if (rename(temp.c_str(), path.c_str()) != 0) {
            const int error = errno;
            unlink(temp.c_str());
            errno = error;
            return false;
        }
        return true;
    }
} // namespace lsprivilege::support
