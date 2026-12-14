#include "session/kernel_module_transfer.hpp"

#include <cassert>
#include <cerrno>
#include <cstdio>
#include <cstring>
#include <dirent.h>
#include <fcntl.h>
#include <limits.h>
#include <signal.h>
#include <string>
#include <sys/resource.h>
#include <sys/stat.h>
#include <unistd.h>

namespace {
    std::string read_file(const std::string &path) {
        const int fd = open(path.c_str(), O_RDONLY | O_CLOEXEC);
        assert(fd >= 0);
        std::string data;
        char buffer[128];
        for (;;) {
            const ssize_t count = read(fd, buffer, sizeof(buffer));
            assert(count >= 0);
            if (count == 0) break;
            data.append(buffer, static_cast<size_t>(count));
        }
        close(fd);
        return data;
    }

    void assert_directory_empty(const std::string &path) {
        DIR *directory = opendir(path.c_str());
        assert(directory != nullptr);
        while (const dirent *entry = readdir(directory)) {
            assert(strcmp(entry->d_name, ".") == 0 ||
                   strcmp(entry->d_name, "..") == 0);
        }
        closedir(directory);
    }
}

int main() {
    char directory[] = "/tmp/lsprivilege_module_transfer_XXXXXX";
    assert(mkdtemp(directory) != nullptr);
    const std::string destination_dir(directory);
    char source_path[] = "/tmp/lsprivilege_module_source_XXXXXX";
    const int source_fd = mkstemp(source_path);
    assert(source_fd >= 0);

    std::string expected;
    for (int i = 0; i < 4096; i++) expected.push_back(static_cast<char>('A' + i % 23));
    size_t written = 0;
    while (written < expected.size()) {
        const ssize_t count = write(source_fd, expected.data() + written, expected.size() - written);
        assert(count > 0);
        written += static_cast<size_t>(count);
    }
    assert(close(source_fd) == 0);

    const int verified_fd = lsprivilege::session::kernel_module::open_verified_fd(
        source_path, expected.size());
    assert(verified_fd >= 0);
    assert((fcntl(verified_fd, F_GETFD) & FD_CLOEXEC) != 0);
    struct stat verified_info{};
    assert(fstat(verified_fd, &verified_info) == 0);
    assert(verified_info.st_size == static_cast<off_t>(expected.size()));
    assert(close(verified_fd) == 0);

    errno = 0;
    assert(lsprivilege::session::kernel_module::open_verified_fd(
        source_path, expected.size() + 1) == -1);
    assert(errno == EINVAL);

    errno = 0;
    assert(lsprivilege::session::kernel_module::open_verified_fd(
        destination_dir, expected.size()) == -1);
    assert(errno == EINVAL);

    char missing_path[PATH_MAX];
    const int missing_length = snprintf(
        missing_path, sizeof(missing_path), "%s/missing.ko", destination_dir.c_str());
    assert(missing_length > 0 && static_cast<size_t>(missing_length) < sizeof(missing_path));
    errno = 0;
    assert(lsprivilege::session::kernel_module::open_verified_fd(
        missing_path, expected.size()) == -1);
    assert(errno == ENOENT);

    char symlink_path[PATH_MAX];
    const int symlink_length = snprintf(
        symlink_path, sizeof(symlink_path), "%s/source-link.ko", destination_dir.c_str());
    assert(symlink_length > 0 && static_cast<size_t>(symlink_length) < sizeof(symlink_path));
    assert(symlink(source_path, symlink_path) == 0);
    errno = 0;
    assert(lsprivilege::session::kernel_module::open_verified_fd(
        symlink_path, expected.size()) == -1);
    assert(errno == ELOOP);
    assert(unlink(symlink_path) == 0);

    const int reopened_fd = open(source_path, O_RDONLY | O_CLOEXEC);
    assert(reopened_fd >= 0);
    assert(lseek(reopened_fd, 17, SEEK_SET) == 17);

    std::string staged_path;
    assert(lsprivilege::session::kernel_module::copy_fd_to_root_temp(
        reopened_fd, expected.size(), staged_path, destination_dir));
    assert(lseek(reopened_fd, 0, SEEK_CUR) == 17);
    assert(read_file(staged_path) == expected);
    struct stat info{};
    assert(stat(staged_path.c_str(), &info) == 0);
    assert((info.st_mode & 0777) == 0600);
    assert(unlink(staged_path.c_str()) == 0);

    struct rlimit original_file_size{};
    assert(getrlimit(RLIMIT_FSIZE, &original_file_size) == 0);
    struct rlimit no_file_growth = original_file_size;
    no_file_growth.rlim_cur = 0;
    assert(setrlimit(RLIMIT_FSIZE, &no_file_growth) == 0);
    const auto previous_xfsz_action = signal(SIGXFSZ, SIG_IGN);
    assert(previous_xfsz_action != SIG_ERR);

    std::string write_failed_path;
    assert(!lsprivilege::session::kernel_module::copy_fd_to_root_temp(
        reopened_fd, expected.size(), write_failed_path, destination_dir));
    const int write_error = errno;

    assert(signal(SIGXFSZ, previous_xfsz_action) != SIG_ERR);
    assert(setrlimit(RLIMIT_FSIZE, &original_file_size) == 0);
    assert(write_failed_path.empty());
    assert(write_error == EFBIG);
    assert_directory_empty(destination_dir);

    std::string failed_path;
    assert(!lsprivilege::session::kernel_module::copy_fd_to_root_temp(
        reopened_fd, expected.size() + 1, failed_path, destination_dir));
    assert(failed_path.empty());
    assert(errno == EINVAL);

    close(reopened_fd);

    const std::string digest(64, '0');
    assert(lsprivilege::session::kernel_module::configure(
        source_path, digest, expected.size()) == 0);
    assert(lsprivilege::session::kernel_module::configured());
    assert(lsprivilege::session::kernel_module::prepare_staged() == 0);
    assert(lsprivilege::session::kernel_module::staged());
    assert(lsprivilege::session::kernel_module::expected_sha256() == digest);
    assert(lsprivilege::session::kernel_module::expected_size() == expected.size());

    std::string prepared_path;
    assert(lsprivilege::session::kernel_module::copy_staged_to_root_temp(
        prepared_path, destination_dir));
    assert(read_file(prepared_path) == expected);
    assert(unlink(prepared_path.c_str()) == 0);
    assert(lsprivilege::session::kernel_module::configure("", "", 0) == 0);
    assert(!lsprivilege::session::kernel_module::configured());
    assert(!lsprivilege::session::kernel_module::staged());

    assert(unlink(source_path) == 0);
    assert(rmdir(directory) == 0);

    puts("kernel_module_transfer_test: ok");
    return 0;
}
