#include "support/atomic_file.hpp"

#include <cassert>
#include <cerrno>
#include <cstdio>
#include <cstring>
#include <dirent.h>
#include <fcntl.h>
#include <string>
#include <sys/stat.h>
#include <unistd.h>

namespace {
    std::string read_file(const std::string &path) {
        int fd = open(path.c_str(), O_RDONLY | O_CLOEXEC);
        assert(fd >= 0);
        std::string data;
        char buffer[64];
        for (;;) {
            const ssize_t size = read(fd, buffer, sizeof(buffer));
            assert(size >= 0);
            if (size == 0) break;
            data.append(buffer, static_cast<size_t>(size));
        }
        close(fd);
        return data;
    }

    void assert_only_file(const std::string &directory, const std::string &name) {
        DIR *dir = opendir(directory.c_str());
        assert(dir != nullptr);
        while (dirent *entry = readdir(dir)) {
            if (strcmp(entry->d_name, ".") == 0 || strcmp(entry->d_name, "..") == 0) continue;
            assert(name == entry->d_name);
        }
        closedir(dir);
    }
} // namespace

int main() {
    char directory[] = "/tmp/lsprivilege_atomic_XXXXXX";
    assert(mkdtemp(directory) != nullptr);
    const std::string root(directory);
    const std::string path = root + "/script.sh";

    assert(lsprivilege::support::write_file_atomic(path, "first", 0700));
    assert(read_file(path) == "first");
    struct stat info{};
    assert(stat(path.c_str(), &info) == 0);
    assert((info.st_mode & 0777) == 0700);

    assert(lsprivilege::support::write_file_atomic(path, "second", 0755));
    assert(read_file(path) == "second");
    assert(stat(path.c_str(), &info) == 0);
    assert((info.st_mode & 0777) == 0755);
    assert_only_file(root, "script.sh");

    assert(!lsprivilege::support::write_file_atomic(root + "/missing/script", "x", 0600));
    assert(errno == ENOENT);
    assert(unlink(path.c_str()) == 0);
    assert(rmdir(directory) == 0);

    puts("atomic_file_test: ok");
    return 0;
}
