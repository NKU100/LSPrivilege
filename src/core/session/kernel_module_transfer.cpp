#include "session/kernel_module_transfer.hpp"

#include "support/native_resource.hpp"

#include <array>
#include <cerrno>
#include <cstddef>
#include <cstdlib>
#include <fcntl.h>
#include <string>
#include <string_view>
#include <sys/stat.h>
#include <unistd.h>
#include <utility>

namespace lsprivilege::session::kernel_module {
    namespace {
        constexpr size_t kCopyBufferSize = size_t{64} * size_t{1024};

        struct TransferState {
            std::string path;
            std::string sha256;
            uint64_t size = 0;
            int32_t fd = -1;
        };

        TransferState &transfer_state() {
            static TransferState state;
            return state;
        }

        bool is_sha256(std::string_view value) {
            if (value.size() != 64) return false;
            for (const char ch : value) {
                if (!((ch >= '0' && ch <= '9') ||
                      (ch >= 'a' && ch <= 'f'))) {
                    return false;
                }
            }
            return true;
        }
    }

    int32_t configure(
        const std::string &path,
        const std::string &sha256,
        uint64_t size
    ) {
        TransferState &state = transfer_state();
        if (state.fd >= 0) {
            close(state.fd);
            state.fd = -1;
        }
        if (path.empty() && sha256.empty() && size == 0) {
            state.path.clear();
            state.sha256.clear();
            state.size = 0;
            return 0;
        }
        if (path.empty() || path.front() != '/' ||
            !is_sha256(sha256) || size == 0) {
            errno = EINVAL;
            return -1;
        }
        state.path = path;
        state.sha256 = sha256;
        state.size = size;
        return 0;
    }

    int32_t prepare_staged() {
        TransferState &state = transfer_state();
        if (state.path.empty()) {
            state.fd = -1;
            return 0;
        }
        if (!is_sha256(state.sha256) || state.size == 0) {
            errno = EINVAL;
            return -1;
        }
        if (state.fd >= 0) close(state.fd);
        state.fd = open_verified_fd(state.path, state.size);
        return state.fd >= 0 ? 0 : -1;
    }

    bool configured() noexcept {
        return !transfer_state().path.empty();
    }

    bool staged() noexcept {
        return transfer_state().fd >= 0;
    }

    const std::string &expected_sha256() {
        return transfer_state().sha256;
    }

    uint64_t expected_size() noexcept {
        return transfer_state().size;
    }

    int32_t open_verified_fd(const std::string &path, uint64_t expected_size) {
        if (path.empty() || path.front() != '/' || expected_size == 0) {
            errno = EINVAL;
            return -1;
        }
        const int32_t fd = open(path.c_str(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW);
        if (fd < 0) return -1;
        struct stat info{};
        if (fstat(fd, &info) != 0) {
            const int error = errno;
            close(fd);
            errno = error;
            return -1;
        }
        if (!S_ISREG(info.st_mode) || info.st_size < 0 ||
            static_cast<uint64_t>(info.st_size) != expected_size) {
            close(fd);
            errno = EINVAL;
            return -1;
        }
        return fd;
    }

    bool copy_fd_to_root_temp(
        int32_t fd,
        uint64_t expected_size,
        std::string &path,
        const std::string &directory
    ) {
        path.clear();
        if (fd < 0 || expected_size == 0 || directory.empty()) {
            errno = EINVAL;
            return false;
        }
        struct stat source_stat{};
        if (fstat(fd, &source_stat) != 0 || !S_ISREG(source_stat.st_mode) ||
            source_stat.st_size < 0 ||
            static_cast<uint64_t>(source_stat.st_size) != expected_size) {
            errno = EINVAL;
            return false;
        }

        std::string temp = directory + "/.lsprivilege_module.XXXXXX";
        support::UniqueFd output(mkstemp(temp.data()));
        if (!output.valid()) return false;
        if (fchmod(output.get(), 0600) != 0) {
            const int error = errno;
            unlink(temp.c_str());
            errno = error;
            return false;
        }

        std::array<uint8_t, kCopyBufferSize> buffer{};
        uint64_t offset = 0;
        while (offset < expected_size) {
            const size_t remaining = static_cast<size_t>(expected_size - offset);
            const size_t request = remaining < buffer.size() ? remaining : buffer.size();
            const ssize_t count = pread(fd, buffer.data(), request, static_cast<off_t>(offset));
            if (count < 0) {
                if (errno == EINTR) continue;
                const int error = errno;
                unlink(temp.c_str());
                errno = error;
                return false;
            }
            if (count == 0) {
                unlink(temp.c_str());
                errno = EIO;
                return false;
            }
            size_t written = 0;
            while (written < static_cast<size_t>(count)) {
                const ssize_t chunk = write(
                    output.get(),
                    buffer.data() + written,
                    static_cast<size_t>(count) - written
                );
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
            offset += static_cast<uint64_t>(count);
        }
        if (fsync(output.get()) != 0) {
            const int error = errno;
            unlink(temp.c_str());
            errno = error;
            return false;
        }
        if (close(output.release()) != 0) {
            const int error = errno;
            unlink(temp.c_str());
            errno = error;
            return false;
        }
        path = std::move(temp);
        return true;
    }

    bool copy_staged_to_root_temp(
        std::string &path,
        const std::string &directory
    ) {
        const TransferState &state = transfer_state();
        if (!staged() || !is_sha256(state.sha256)) {
            errno = EINVAL;
            return false;
        }
        return copy_fd_to_root_temp(state.fd, state.size, path, directory);
    }
} // namespace lsprivilege::session::kernel_module
