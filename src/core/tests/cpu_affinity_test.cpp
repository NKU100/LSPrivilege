#include "kernelsnitch/utils.h"

#include <cassert>
#include <cstdio>

int32_t main(void) {
    cpu_set_t allowed;
    CPU_ZERO(&allowed);
    assert(lsprivilege::kernel::cpu_for_ordinal(allowed, 0) == -1);

    CPU_SET(0, &allowed);
    CPU_SET(2, &allowed);
    CPU_SET(5, &allowed);
    assert(lsprivilege::kernel::cpu_for_ordinal(allowed, 0) == 0);
    assert(lsprivilege::kernel::cpu_for_ordinal(allowed, 1) == 2);
    assert(lsprivilege::kernel::cpu_for_ordinal(allowed, 2) == 5);
    assert(lsprivilege::kernel::cpu_for_ordinal(allowed, 3) == 0);
    assert(lsprivilege::kernel::cpu_for_ordinal(allowed, 4) == 2);

    puts("cpu_affinity_test: ok");
    return 0;
}
