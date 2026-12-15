#include "probe.h"

int Java_smoke_AndroidProbe_nativeBits(void *env, void *receiver) {
    (void)env;
    (void)receiver;

    if (probe_add(19, 23) != 42) {
        return -1;
    }

    return probe_pointer_bits();
}
