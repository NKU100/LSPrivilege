#include "kernelsnitch/utils.h"

namespace {
    size_t allowed_cpu_count(const cpu_set_t &allowed) noexcept {
        size_t count = 0;
        for (int32_t cpu = 0; cpu < CPU_SETSIZE; cpu++) {
            if (CPU_ISSET(cpu, &allowed)) count++;
        }
        return count;
    }
}

extern "C" int __real_sched_setaffinity(
    pid_t pid, size_t cpusetsize, const cpu_set_t *requested);

int32_t lsprivilege::kernel::cpu_for_ordinal(
    const cpu_set_t &allowed, size_t ordinal) noexcept {
    const size_t count = allowed_cpu_count(allowed);
    if (count == 0) return -1;

    ordinal %= count;
    size_t current = 0;
    for (int32_t cpu = 0; cpu < CPU_SETSIZE; cpu++) {
        if (!CPU_ISSET(cpu, &allowed)) continue;
        if (current++ == ordinal) return cpu;
    }
    return -1;
}

#if defined(__clang__)
__attribute__((noinline, optnone))
#else
__attribute__((noinline))
#endif
extern "C" int __wrap_sched_setaffinity(
    pid_t pid, size_t cpusetsize, const cpu_set_t *requested) noexcept {
    if (__real_sched_setaffinity(pid, cpusetsize, requested) == 0) return 0;

    size_t preference = 0;
    bool found = false;
    for (int32_t cpu = 0; cpu < CPU_SETSIZE; cpu++) {
        if (!CPU_ISSET(cpu, requested)) continue;
        preference = static_cast<size_t>(cpu);
        found = true;
        break;
    }
    if (!found) {
        errno = EINVAL;
        return -1;
    }

    /* A process that was pinned into one cpuset member reports only that member
     * through sched_getaffinity(). Reset across online CPUs so the affinity mask
     * is intersected with the cgroup's current top-app/background cpuset again. */
    cpu_set_t broad;
    CPU_ZERO(&broad);
    const long online = sysconf(_SC_NPROCESSORS_ONLN);
    const size_t cpu_count = online > 0
                                 ? static_cast<size_t>(online)
                                 : static_cast<size_t>(CPU_SETSIZE);
    for (size_t cpu = 0; cpu < cpu_count && cpu < CPU_SETSIZE; cpu++) {
        CPU_SET(static_cast<int32_t>(cpu), &broad);
    }
    if (__real_sched_setaffinity(pid, sizeof(cpu_set_t), &broad) != 0) return -1;

    cpu_set_t allowed;
    CPU_ZERO(&allowed);
    if (sched_getaffinity(pid, sizeof(cpu_set_t), &allowed) != 0) return -1;

    const int32_t selected =
            lsprivilege::kernel::cpu_for_ordinal(allowed, preference);
    if (selected < 0) {
        errno = EINVAL;
        return -1;
    }

    cpu_set_t pinned;
    CPU_ZERO(&pinned);
    CPU_SET(selected, &pinned);
    return __real_sched_setaffinity(pid, sizeof(cpu_set_t), &pinned);
}
