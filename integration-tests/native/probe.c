#include "probe.h"

int probe_add(int left, int right) {
    return left + right;
}

int probe_pointer_bits(void) {
    return sizeof(void *) * 8;
}
