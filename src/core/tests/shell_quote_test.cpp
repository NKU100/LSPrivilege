#include "support/shell_quote.hpp"

#include <cassert>
#include <cstdio>
#include <string>

using namespace lsprivilege;

int32_t main(void) {
    assert(support::shell_single_quote("") == "''");
    assert(support::shell_single_quote("plain/path") == "'plain/path'");
    assert(support::shell_single_quote("a'b") == "'a'\\''b'");
    assert(support::shell_single_quote("$HOME `id`\nnext") == "'$HOME `id`\nnext'");
    puts("shell_quote_test: ok");
    return 0;
}
